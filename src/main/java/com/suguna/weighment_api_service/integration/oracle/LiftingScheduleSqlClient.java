package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.config.OracleLiftingProperties;
import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class LiftingScheduleSqlClient {

    private static final Logger log = LoggerFactory.getLogger(LiftingScheduleSqlClient.class);

    private static final String MOBILE_STATUS_COLUMNS =
            """
                   NVL(o.download_flag, 'N') AS download_flag,
                   o.downloaded_date,
                   o.started_date,
                   o.lifting_status,
                   o.delivery_status
            """;

    private static final String LIFTING_MESSAGE_SELECT =
            "SUBSTR(o.message, 1, " + LiftingDriverMessageSupport.MAX_MESSAGE_CHARS + ") AS lifting_message";

    /**
     * List / action: lifting columns only (no weighment subqueries, no CLOB {@code message}).
     */
    private static final String LIST_VEHICLE_SELECT =
            """
                   o.vehicleno AS vehicle_no,
                   o.driver AS driver_name,
                   CAST(NULL AS VARCHAR2(15)) AS driver_mobile_column,
                   CAST(NULL AS VARCHAR2(1)) AS lifting_message,
            """;

    /** {@code SUG_MAI_BIRDS_LIFTING_ORDER.DRIVER_MOBILE} — schedule vehicle API read/write. */
    private static final String LIFTING_DRIVER_MOBILE_SELECT =
            """
                   o.driver_mobile AS driver_mobile_column,
            """;

    private final String listSchedulesSelect;
    private final String detailSchedulesSelect;

    private static final String ORDER_SUPERVISOR_MATCH =
            """
             (TRIM(o.mobileuserempid) = TRIM(?)
              OR LTRIM(TRIM(o.mobileuserempid), '0') = LTRIM(TRIM(?), '0'))
            """;

    /**
     * List API: retail lifting orders ({@code source} = configured retail source) and wholesale
     * ({@code source} MOBILE / MOBILE_DOWNLOADED).
     */
    /** Driver list/detail: lifting {@code VEHICLENO} compact-equals login plate. */
    private static final String VEHICLE_COMPACT_MATCH =
            "REGEXP_REPLACE(UPPER(NVL(o.vehicleno, '')), '[^A-Z0-9]', '') = ?";

    private static final String LIST_ORDER_SOURCE_PREDICATE =
            """
             AND (
                  UPPER(TRIM(NVL(o.source, 'X'))) LIKE 'MOBILE%'
                  OR UPPER(TRIM(NVL(o.source, 'X'))) = UPPER(?)
                 )
            """;

    private static final String MARK_DOWNLOADED_SQL =
            """
            UPDATE sug_mai_birds_lifting_order o
               SET o.download_flag = 'Y',
                   o.downloaded_date = ?,
                   o.lifting_status = 'DOWNLOADED',
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
            + """
               AND """
            + ORDER_SUPERVISOR_MATCH;

    /**
     * Driver offline download: flag only. Do not overwrite {@code lifting_status = COMPLETED}.
     */
    private static final String MARK_DOWNLOADED_BY_VEHICLE_SQL =
            """
            UPDATE sug_mai_birds_lifting_order o
               SET o.download_flag = 'Y',
                   o.downloaded_date = ?,
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
            + """
               AND """
            + VEHICLE_COMPACT_MATCH
            + """
               AND NVL(o.application, ?) = ?
            """;

    private static final String START_SCHEDULE_SQL =
            """
            UPDATE sug_mai_birds_lifting_order o
               SET o.started_date = ?,
                   o.lifting_status = 'IN_PROGRESS',
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
            + """
               AND """
            + ORDER_SUPERVISOR_MATCH;

    /**
     * After weighment submit: close lifting. Retail schedules get {@code delivery_status = PENDING}
     * when unset; wholesale leaves {@code delivery_status} unchanged.
     */
    private static final String COMPLETE_LIFTING_AFTER_WEIGHMENT_SQL =
            """
            UPDATE sug_mai_birds_lifting_order o
               SET o.lifting_status = 'COMPLETED',
                   o.delivery_status = CASE
                       WHEN UPPER(TRIM(?)) = 'RETAIL'
                            AND (o.delivery_status IS NULL OR TRIM(o.delivery_status) = '')
                       THEN 'PENDING'
                       ELSE o.delivery_status
                   END,
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_EQ
            + """
               AND """
            + ORDER_SUPERVISOR_MATCH;

    private static final String SYNC_RETAIL_DELIVERY_STATUS_SQL =
            """
            UPDATE sug_mai_birds_lifting_order o
               SET o.delivery_status = ?,
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
            + """
               AND UPPER(TRIM(NVL(o.source, 'X'))) = UPPER(?)
               AND NVL(o.application, ?) = ?
               AND """
            + ORDER_SUPERVISOR_MATCH;

    private final JdbcTemplate jdbcTemplate;
    private final OracleErpProperties erpProperties;
    private final OracleLiftingProperties liftingProperties;
    private final WeighmentHeaderSqlClient weighmentHeaderSqlClient;

    private volatile SimpleJdbcCall cachedOrderStatusCall;

    public LiftingScheduleSqlClient(
            JdbcTemplate jdbcTemplate,
            OracleErpProperties erpProperties,
            OracleLiftingProperties liftingProperties,
            WeighmentHeaderSqlClient weighmentHeaderSqlClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.erpProperties = erpProperties;
        this.liftingProperties = liftingProperties;
        this.weighmentHeaderSqlClient = weighmentHeaderSqlClient;
        this.listSchedulesSelect = buildListSchedulesSelect();
        this.detailSchedulesSelect = buildDetailSchedulesSelect();
    }

    /** Farm master only — TRIM on lifting side so {@code farm_code} can still use an index. */
    private static final String FARM_HEADER_JOIN =
            """
              LEFT JOIN sug_farm_mst_header f
                ON f.farm_code = TRIM(o.farmercode)
            """;

    /**
     * One indexed lookup for the single detail row. The list query keeps {@link #BRANCH_ORG_JOIN}
     * so a page of schedules does not repeat this lookup.
     */
    private static final String DETAIL_BRANCH_NAME_SELECT =
            """
                   (SELECT MAX(TRIM(org.branch_name))
                      FROM sug_organization_mv org
                     WHERE org.branch_id = o.branchid) AS branch_name,
            """;

    /**
     * One org row per {@code branch_id} (avoids a correlated {@code branch_name} subquery per schedule).
     */
    private static final String BRANCH_ORG_JOIN =
            """
              LEFT JOIN (
                SELECT branch_id, TRIM(branch_name) AS branch_name
                  FROM (
                    SELECT org.branch_id,
                           org.branch_name,
                           ROW_NUMBER() OVER (PARTITION BY org.branch_id ORDER BY org.branch_id) AS rn
                      FROM sug_organization_mv org
                     WHERE org.branch_id IS NOT NULL
                  )
                 WHERE rn = 1
              ) org ON TO_CHAR(org.branch_id) = TRIM(TO_CHAR(o.branchid))
            """;

    private String buildListSchedulesSelect() {
        return """
            SELECT TO_CHAR(o.erpindentid) AS schedule_id,
                   o.mobileuserempid AS supervisor_code,
                   f.farm_code AS farm_id,
                   f.farm_name_village AS farm_name,
                   NVL(NULLIF(TRIM(o.ordertype), ''), 'BROILER') AS operation_type,
                   o.breed AS breed,
                   NVL(o.weighment_type, 'HANGING') AS scale_type,
                   NVL(o.no_of_birds, 0) AS planned_quantity,
                   NVL(o.no_of_kgs, 0) AS planned_quantity_kg,
                   NVL(o.order_request_date, o.creation_date) AS order_request_date,
                   o.branchcode AS branch_code,
                   TO_CHAR(o.branchid) AS branch_id,
                   TRIM(org.branch_name) AS branch_name,
                   o.ordernumber AS sales_order_no,
                   NVL(o.body_wt, 0) AS body_wt,
            """
                + LIST_VEHICLE_SELECT
                + """
                   NVL(f.farm_name_village, o.farmername) AS farm_location,
                   o.source AS order_source,
                   o.customercode AS customer_code,
                   o.cus_name AS customer_name,
                   o.cus_location AS customer_location,
            """
                + MOBILE_STATUS_COLUMNS
                + """
                   ,
                   f.latitude AS farm_latitude,
                   f.longitude AS farm_longitude
              FROM sug_mai_birds_lifting_order o
            """
                + FARM_HEADER_JOIN
                + BRANCH_ORG_JOIN;
    }

    private String buildDetailSchedulesSelect() {
        return """
            SELECT TO_CHAR(o.erpindentid) AS schedule_id,
                   o.mobileuserempid AS supervisor_code,
                   f.farm_code AS farm_id,
                   f.farm_name_village AS farm_name,
                   NVL(NULLIF(TRIM(o.ordertype), ''), 'BROILER') AS operation_type,
                   o.breed AS breed,
                   NVL(o.weighment_type, 'HANGING') AS scale_type,
                   NVL(o.no_of_birds, 0) AS planned_quantity,
                   NVL(o.no_of_kgs, 0) AS planned_quantity_kg,
                   o.order_request_date,
                   o.branchcode AS branch_code,
                   TO_CHAR(o.branchid) AS branch_id,
            """
                + DETAIL_BRANCH_NAME_SELECT
                + """
                   o.ordernumber AS sales_order_no,
                   NVL(o.body_wt, 0) AS body_wt,
                   o.vehicleno AS vehicle_no,
                   o.driver AS driver_name,
            """
                + LIFTING_DRIVER_MOBILE_SELECT
                + """
                   CAST(NULL AS VARCHAR2(1)) AS lifting_message,
                   NVL(f.farm_name_village, o.farmername) AS farm_location,
                   o.source AS order_source,
            """
                + MOBILE_STATUS_COLUMNS
                + """
                   ,
                   f.latitude AS farm_latitude,
                   f.longitude AS farm_longitude,
                   NVL(o.tolerancepercent, 0) AS tolerance_percent,
                   NVL(o.avg_wt_low, 0) AS tolerance_min,
                   NVL(o.avg_wt_high, 0) AS tolerance_max,
                   o.farmercode AS farmer_id,
                   f.farmer_name AS farmer_name,
                   o.farmer_mobile_no AS farmer_mobile,
                   o.customercode AS customer_code,
                   o.cus_name AS customer_name,
                   o.cus_location AS customer_location,
                   NVL(o.breed, 'BROILER') AS product_id,
                   NVL(o.breed, 'Broiler') AS product_name
              FROM sug_mai_birds_lifting_order o
            """
                + FARM_HEADER_JOIN;
    }

    public List<LiftingSchedule> listSchedules(
            String supervisorCode,
            Set<ScheduleStatus> statuses,
            ScheduleListFilter listFilter,
            boolean includeAllStatuses) {
        ScheduleListFilter filter = listFilter == null ? ScheduleListFilter.none() : listFilter;
        List<String> supervisorKeys = supervisorBindKeys(supervisorCode);
        int lookbackDays = filter.effectiveLookbackDays(erpProperties);
        String sql = listSchedulesSelect
                + " WHERE "
                + supervisorEqualityPredicate(supervisorKeys)
                + " AND NVL(o.application, ?) = ?"
                + LIST_ORDER_SOURCE_PREDICATE
                + ScheduleListFilterSql.lookbackPredicate(lookbackDays)
                + scheduleIdsPredicate(filter)
                + ScheduleListFilterSql.extraPredicate(filter, false)
                + buildStatusWhereClause(statuses, includeAllStatuses);

        List<Object> args = new ArrayList<>();
        args.addAll(supervisorKeys);
        args.add(erpProperties.getApplicationCode());
        args.add(erpProperties.getApplicationCode());
        args.add(erpProperties.getRetailLiftingSource());
        if (lookbackDays > 0) {
            args.add(lookbackDays);
        }
        appendScheduleIdBinds(args, filter);
        ScheduleListFilterSql.appendExtraBinds(args, filter);

        return jdbcTemplate.query(sql, (rs, rowNum) -> mapListSchedule(rs), args.toArray());
    }

    /**
     * Driver app: schedules for this plate (any lifting status, including PENDING / IN_PROGRESS).
     * Delivery start is still gated on lifting COMPLETED in the delivery APIs.
     */
    public List<LiftingSchedule> listSchedulesByVehicle(
            String compactVehicleNo,
            ScheduleListFilter listFilter) {
        ScheduleListFilter filter = listFilter == null ? ScheduleListFilter.none() : listFilter;
        int lookbackDays = filter.effectiveLookbackDays(erpProperties);
        String sql = listSchedulesSelect
                + " WHERE "
                + VEHICLE_COMPACT_MATCH
                + """
                 AND NVL(o.application, ?) = ?
                """
                + LIST_ORDER_SOURCE_PREDICATE
                + ScheduleListFilterSql.lookbackPredicate(lookbackDays)
                + scheduleIdsPredicate(filter)
                + ScheduleListFilterSql.extraPredicate(filter, false);

        List<Object> args = new ArrayList<>();
        args.add(compactVehicleNo);
        args.add(erpProperties.getApplicationCode());
        args.add(erpProperties.getApplicationCode());
        args.add(erpProperties.getRetailLiftingSource());
        if (lookbackDays > 0) {
            args.add(lookbackDays);
        }
        appendScheduleIdBinds(args, filter);
        ScheduleListFilterSql.appendExtraBinds(args, filter);
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapListSchedule(rs), args.toArray());
    }

    public LiftingSchedule getScheduleDetailsForVehicle(String compactVehicleNo, String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        return queryOneDetail(
                detailSchedulesSelect
                        + " WHERE "
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + " AND NVL(o.application, ?) = ? AND "
                        + VEHICLE_COMPACT_MATCH,
                normalizedScheduleId,
                normalizedScheduleId,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode(),
                compactVehicleNo);
    }

    public LiftingSchedule getScheduleForDc(String supervisorCode, String scheduleId) {
        return getScheduleDetails(supervisorCode, scheduleId);
    }

    /** Public DC PDF lookup by schedule id only. No supervisor token is required. */
    public LiftingSchedule getScheduleForPublicDc(String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        return queryOneDetail(
                detailSchedulesSelect
                        + " WHERE "
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + " AND NVL(o.application, ?) = ?",
                normalizedScheduleId,
                normalizedScheduleId,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode());
    }

    public LiftingSchedule getScheduleForDcByVehicle(String compactVehicleNo, String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        return queryOneDetail(
                detailSchedulesSelect
                        + " WHERE "
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + " AND NVL(o.application, ?) = ? AND "
                        + VEHICLE_COMPACT_MATCH,
                normalizedScheduleId,
                normalizedScheduleId,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode(),
                compactVehicleNo);
    }

    private LiftingSchedule queryOneDetail(String sql, Object... args) {
        List<LiftingSchedule> schedules = jdbcTemplate.query(sql, (rs, rowNum) -> mapDetailSchedule(rs), args);
        if (schedules.isEmpty()) {
            return null;
        }
        return schedules.get(0);
    }

    public LiftingSchedule getScheduleDetails(String supervisorCode, String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        List<String> supervisorKeys = supervisorBindKeys(supervisorCode);
        String sql = detailSchedulesSelect
                + " WHERE "
                + supervisorEqualityPredicate(supervisorKeys)
                + """
                 AND NVL(o.application, ?) = ?
                 AND """
                + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<Object> args = new ArrayList<>(supervisorKeys);
        args.add(erpProperties.getApplicationCode());
        args.add(erpProperties.getApplicationCode());
        args.add(normalizedScheduleId);
        args.add(normalizedScheduleId);
        List<LiftingSchedule> schedules =
                jdbcTemplate.query(sql, (rs, rowNum) -> mapDetailSchedule(rs), args.toArray());
        if (schedules.isEmpty()) {
            return null;
        }
        return schedules.get(0);
    }

    /**
     * Lightweight row for start/download mutations (no GPS view join). Same visibility rules as
     * {@link #getScheduleDetails(String, String)}.
     */
    public LiftingSchedule getScheduleForAction(String supervisorCode, String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String sql = listSchedulesSelect
                + " WHERE "
                + ORDER_SUPERVISOR_MATCH
                + """
                 AND NVL(o.application, ?) = ?
                 AND """
                + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<LiftingSchedule> schedules = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> mapListSchedule(rs),
                supervisorCode,
                supervisorCode,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode(),
                normalizedScheduleId,
                normalizedScheduleId);
        if (schedules.isEmpty()) {
            return null;
        }
        return schedules.get(0);
    }

    /**
     * Driver start/download: list SQL only (no GPS view, no weighment scalar subqueries).
     * Indent match first so {@code REGEXP_REPLACE} runs on one row.
     */
    public LiftingSchedule getScheduleForActionByVehicle(String compactVehicleNo, String scheduleId) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String sql = listSchedulesSelect
                + " WHERE "
                + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                + " AND NVL(o.application, ?) = ? AND "
                + VEHICLE_COMPACT_MATCH;
        List<LiftingSchedule> schedules = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> mapListSchedule(rs),
                normalizedScheduleId,
                normalizedScheduleId,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode(),
                compactVehicleNo);
        if (schedules.isEmpty()) {
            return null;
        }
        return schedules.get(0);
    }

    public void markScheduleDownloaded(String supervisorCode, String scheduleId, MarkScheduleDownloadedRequest request) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        int updated = jdbcTemplate.update(
                MARK_DOWNLOADED_SQL,
                Timestamp.from(request.getDownloadedAt()),
                trimUpdatedBy(supervisorCode),
                normalizedScheduleId,
                normalizedScheduleId,
                supervisorCode,
                supervisorCode);
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
    }

    public void markScheduleDownloadedByVehicle(
            String compactVehicleNo, String updatedBy, String scheduleId, MarkScheduleDownloadedRequest request) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        int updated = jdbcTemplate.update(
                MARK_DOWNLOADED_BY_VEHICLE_SQL,
                Timestamp.from(request.getDownloadedAt()),
                trimUpdatedBy(updatedBy),
                normalizedScheduleId,
                normalizedScheduleId,
                compactVehicleNo,
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode());
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
    }

    public void updateVehicleDetails(
            String supervisorCode,
            String scheduleId,
            String vehicleNumber,
            String driverName,
            String driverMobile,
            String vehicleType,
            String updatedBy) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String appCode = erpProperties.getApplicationCode();
        List<String> existingMessages =
                jdbcTemplate.query(
                                """
                                SELECT SUBSTR(o.message, 1, """
                                        + LiftingDriverMessageSupport.MAX_MESSAGE_CHARS
                                        + """
                                        ) AS lifting_message
                                  FROM sug_mai_birds_lifting_order o
                                 WHERE """
                                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                                        + """
                                   AND NVL(o.application, ?) = ?
                                   AND """
                                        + ORDER_SUPERVISOR_MATCH,
                                (rs, rowNum) -> rs.getString("lifting_message"),
                                normalizedScheduleId,
                                normalizedScheduleId,
                                appCode,
                                appCode,
                                supervisorCode,
                                supervisorCode);
        // findFirst() NPEs when SQL NULL message maps to null (Optional.of(null))
        String existingMessage = existingMessages.isEmpty() ? null : existingMessages.get(0);
        String safeMobile = driverMobile == null ? null : driverMobile.trim();
        String message = LiftingDriverMessageSupport.upsertDriverMobile(existingMessage, safeMobile);
        String safeVehicle = truncateForOracle(
                VehicleRegistrationSupport.normalizeOrNull(vehicleNumber),
                VehicleRegistrationSupport.ORACLE_VEHICLENO_MAX);
        String safeDriver = truncateForOracle(driverName, 240);
        String updateSql =
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.vehicleno = ?,
                       o.driver = ?,
                       o.driver_mobile = ?,
                       o.message = ?
                """
                        + liftingOrderAuditSetClause()
                        + """
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + """
                   AND NVL(o.application, ?) = ?
                   AND """
                        + ORDER_SUPERVISOR_MATCH;
        List<Object> updateArgs = new ArrayList<>();
        updateArgs.add(safeVehicle);
        updateArgs.add(safeDriver);
        updateArgs.add(safeMobile);
        updateArgs.add(message);
        appendLiftingOrderAuditBind(updateArgs, trimUpdatedBy(updatedBy));
        updateArgs.add(normalizedScheduleId);
        updateArgs.add(normalizedScheduleId);
        updateArgs.add(appCode);
        updateArgs.add(appCode);
        updateArgs.add(supervisorCode);
        updateArgs.add(supervisorCode);
        int updated = jdbcTemplate.update(updateSql, updateArgs.toArray());
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
        weighmentHeaderSqlClient.updateVehicle(normalizedScheduleId, safeVehicle, safeDriver, vehicleType);
    }

    private String liftingOrderAuditSetClause() {
        return """
               ,
                   o.updated_at = SYSDATE,
                   o.updated_by = ?
            """;
    }

    private void appendLiftingOrderAuditBind(List<Object> args, String updatedBy) {
        args.add(updatedBy);
    }

    private static String truncateForOracle(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, maxLen);
    }

    public void startSchedule(String supervisorCode, String scheduleId, StartScheduleRequest request) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        int updated = jdbcTemplate.update(
                START_SCHEDULE_SQL,
                Timestamp.from(request.getStartedAt()),
                trimUpdatedBy(supervisorCode),
                normalizedScheduleId,
                normalizedScheduleId,
                supervisorCode,
                supervisorCode);
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
        if (liftingProperties.isInvokeOrderStatusOnStart()) {
            invokeOrderStatusValidation(scheduleId);
        }
    }

    /** Copies a real plate onto the lifting order when weighment submit has one and lifting {@code VEHICLENO} is empty. */
    public void applyLiftingVehicleNumber(String supervisorCode, String scheduleId, String vehicleNumber) {
        String plate = VehicleRegistrationSupport.normalizeOrNull(vehicleNumber);
        if (plate == null) {
            return;
        }
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.vehicleno = NVL(NULLIF(TRIM(o.vehicleno), '-'), ?)
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + """
                   AND """
                        + ORDER_SUPERVISOR_MATCH,
                plate,
                normalizedScheduleId,
                normalizedScheduleId,
                supervisorCode,
                supervisorCode);
    }

    /**
     * @param saleTypeOrModule normalized sale type or business module (e.g. RETAIL, WHOLESALE)
     */
    public void markLiftingCompletedAfterWeighment(
            String supervisorCode, String scheduleId, String saleTypeOrModule) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String saleToken = normalizeSaleTypeForDelivery(saleTypeOrModule);
        jdbcTemplate.update(
                COMPLETE_LIFTING_AFTER_WEIGHMENT_SQL,
                saleToken,
                trimUpdatedBy(supervisorCode),
                ScheduleIdSupport.erpIndentBind(normalizedScheduleId),
                supervisorCode,
                supervisorCode);
    }

    private String normalizeSaleTypeForDelivery(String saleTypeOrModule) {
        if (saleTypeOrModule == null || saleTypeOrModule.isBlank()) {
            return "WHOLESALE";
        }
        String normalized = saleTypeOrModule.trim().toUpperCase(Locale.ROOT);
        if ("RETAIL".equals(normalized)) {
            return "RETAIL";
        }
        if (erpProperties.getRetailLiftingSource().equalsIgnoreCase(normalized)) {
            return "RETAIL";
        }
        return normalized;
    }

    /** Updates {@code delivery_status} on the retail lifting order row (PENDING / IN_PROGRESS / COMPLETED). */
    public void syncRetailDeliveryStatus(String supervisorCode, String scheduleId, String deliveryStatus) {
        if (deliveryStatus == null || deliveryStatus.isBlank()) {
            return;
        }
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String token = deliveryStatus.trim().toUpperCase(Locale.ROOT);
        jdbcTemplate.update(
                SYNC_RETAIL_DELIVERY_STATUS_SQL,
                token,
                trimUpdatedBy(supervisorCode),
                normalizedScheduleId,
                normalizedScheduleId,
                erpProperties.getRetailLiftingSource(),
                erpProperties.getApplicationCode(),
                erpProperties.getApplicationCode(),
                supervisorCode,
                supervisorCode);
    }

    /** Optional ERP function from {@code sug_mai_birds_lifting_pkg.get_order_status}. */
    public void invokeOrderStatusValidation(String scheduleId) {
        long startedNanos = System.nanoTime();
        try {
            Map<String, Object> in = new HashMap<>();
            in.put("p_line_id", ScheduleIdSupport.parseErpIndentAsLong(scheduleId));
            orderStatusCall().execute(in);
        } catch (RuntimeException ex) {
            log.debug("get_order_status skipped or failed for schedule {}: {}", scheduleId, ex.getMessage());
        } finally {
            long elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000L;
            if (elapsedMs > 2_000L) {
                log.warn("get_order_status for schedule {} took {} ms", scheduleId, elapsedMs);
            }
        }
    }

    private SimpleJdbcCall orderStatusCall() {
        SimpleJdbcCall call = cachedOrderStatusCall;
        if (call == null) {
            synchronized (this) {
                call = cachedOrderStatusCall;
                if (call == null) {
                    call = new SimpleJdbcCall(jdbcTemplate)
                            .withSchemaName(liftingProperties.getSchemaName())
                            .withCatalogName(liftingProperties.getPackageName())
                            .withFunctionName("get_order_status");
                    cachedOrderStatusCall = call;
                }
            }
        }
        return call;
    }

    static List<String> supervisorBindKeys(String supervisorCode) {
        String trimmed = supervisorCode == null ? "" : supervisorCode.trim();
        if (trimmed.isEmpty()) {
            return List.of("");
        }
        String withoutLeadingZeros = trimmed.replaceFirst("^0+(?!$)", "");
        if (withoutLeadingZeros.equals(trimmed)) {
            return List.of(trimmed);
        }
        return List.of(trimmed, withoutLeadingZeros);
    }

    private static String supervisorEqualityPredicate(List<String> keys) {
        if (keys.size() == 1) {
            return "o.mobileuserempid = ?";
        }
        return "(o.mobileuserempid = ? OR o.mobileuserempid = ?)";
    }

    private static String trimUpdatedBy(String supervisorCode) {
        if (supervisorCode == null) {
            return null;
        }
        String trimmed = supervisorCode.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }

    private static String scheduleIdsPredicate(ScheduleListFilter filter) {
        if (!filter.restrictsScheduleIds()) {
            return "";
        }
        StringBuilder clause = new StringBuilder(" AND (");
        int i = 0;
        for (String ignored : filter.scheduleIds()) {
            if (i++ > 0) {
                clause.append(" OR ");
            }
            clause.append("(").append(ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH).append(")");
        }
        clause.append(")");
        return clause.toString();
    }

    private static void appendScheduleIdBinds(List<Object> args, ScheduleListFilter filter) {
        for (String scheduleId : filter.scheduleIds()) {
            Object[] binds = ScheduleIdSupport.scheduleIdBinds(scheduleId);
            args.add(binds[0]);
            args.add(binds[1]);
        }
    }

    private static String buildStatusWhereClause(Set<ScheduleStatus> statuses, boolean includeAllStatuses) {
        if (includeAllStatuses) {
            return "";
        }
        if (statuses.isEmpty()) {
            return " AND NVL(o.lifting_status, 'PENDING') <> 'COMPLETED'";
        }
        if (statuses.size() == 1 && statuses.contains(ScheduleStatus.COMPLETED)) {
            return " AND NVL(o.lifting_status, 'PENDING') = 'COMPLETED'";
        }

        List<String> parts = new ArrayList<>();
        for (ScheduleStatus status : statuses) {
            parts.add(statusPredicate(status));
        }

        StringBuilder clause = new StringBuilder(" AND (");
        if (!statuses.contains(ScheduleStatus.COMPLETED)) {
            clause.append("NVL(o.lifting_status, 'PENDING') <> 'COMPLETED' AND (");
        }
        clause.append(String.join(" OR ", parts));
        clause.append(statuses.contains(ScheduleStatus.COMPLETED) ? ")" : "))");
        return clause.toString();
    }

    private static String statusPredicate(ScheduleStatus status) {
        return switch (status) {
            case ASSIGNED ->
                    """
                    (NVL(o.download_flag, 'N') <> 'Y'
                     AND NVL(o.lifting_status, 'PENDING') NOT IN ('IN_PROGRESS', 'COMPLETED'))
                    """;
            case DOWNLOADED ->
                    """
                    (NVL(o.download_flag, 'N') = 'Y'
                     AND NVL(o.lifting_status, 'PENDING') NOT IN ('IN_PROGRESS', 'COMPLETED'))
                    """;
            case IN_PROGRESS -> "NVL(o.lifting_status, 'PENDING') = 'IN_PROGRESS'";
            case COMPLETED -> "NVL(o.lifting_status, 'PENDING') = 'COMPLETED'";
            case CLOSED -> "1 = 0";
        };
    }

    private LiftingSchedule mapListSchedule(java.sql.ResultSet rs) throws java.sql.SQLException {
        return mapSchedule(rs, false);
    }

    private LiftingSchedule mapDetailSchedule(java.sql.ResultSet rs) throws java.sql.SQLException {
        return mapSchedule(rs, true);
    }

    private LiftingSchedule mapSchedule(java.sql.ResultSet rs, boolean detail) throws java.sql.SQLException {
        String downloadFlag = rs.getString("download_flag");
        String liftingStatusRaw = rs.getString("lifting_status");
        String deliveryStatusRaw = rs.getString("delivery_status");
        ScheduleStatus status = mapScheduleStatus(liftingStatusRaw, downloadFlag);
        boolean downloaded = "Y".equalsIgnoreCase(downloadFlag);

        LiftingSchedule schedule = new LiftingSchedule();
        schedule.setScheduleId(rs.getString("schedule_id"));
        schedule.setSupervisorId(rs.getString("supervisor_code"));
        schedule.setOrderSource(rs.getString("order_source"));
        schedule.setScheduledAt(readInstant(rs, "order_request_date"));
        schedule.setStartedAt(readInstant(rs, "started_date"));
        schedule.setPlannedQuantityKg(rs.getDouble("planned_quantity_kg"));
        schedule.setDeclaredBodyWeightKg(rs.getDouble("body_wt"));
        schedule.setBranchCode(rs.getString("branch_code"));
        schedule.setBranchId(rs.getString("branch_id"));
        schedule.setBranchName(rs.getString("branch_name"));
        schedule.setSalesOrderNo(readLongObject(rs, "sales_order_no"));
        String vehicleNo = rs.getString("vehicle_no");
        String driverName = rs.getString("driver_name");
        String driverMobileColumn = rs.getString("driver_mobile_column");
        String liftingMessage = rs.getString("lifting_message");
        schedule.setVehicleNumber(VehicleRegistrationSupport.displayOrNull(vehicleNo));
        schedule.setDriverName(blankDashToNull(driverName));
        schedule.setDriverMobile(
                LiftingDriverMessageSupport.resolveDriverMobile(driverMobileColumn, liftingMessage));
        schedule.setFarmLocation(rs.getString("farm_location"));
        schedule.setFarmId(rs.getString("farm_id"));
        schedule.setFarmName(rs.getString("farm_name"));
        schedule.setPlannedQuantity(rs.getInt("planned_quantity"));
        schedule.setOperationType(rs.getString("operation_type"));
        schedule.setProductName(rs.getString("breed"));
        schedule.setScaleType(rs.getString("scale_type"));
        schedule.setStatus(status);
        schedule.setDownloaded(downloaded);
        schedule.setLiftingStatus(normalizeStatusToken(liftingStatusRaw));
        schedule.setDeliveryStatus(normalizeStatusToken(deliveryStatusRaw));
        schedule.setStandardBirdsPerCage(erpProperties.getStandardBirdsPerCage());
        schedule.setStableDurationMs(erpProperties.getStableDurationMs());
        schedule.setCaptureMode("AUTO");
        schedule.setCompletionPhotoRequired(true);
        schedule.setGeofenceRadiusMeters(erpProperties.getDefaultGeofenceRadiusMeters());
        schedule.setFarmLatitude(rs.getDouble("farm_latitude"));
        schedule.setFarmLongitude(rs.getDouble("farm_longitude"));
        schedule.setTraderId(rs.getString("customer_code"));
        schedule.setTraderName(rs.getString("customer_name"));
        schedule.setCustomerLocation(rs.getString("customer_location"));

        if (detail) {
            schedule.setFarmerId(rs.getString("farmer_id"));
            schedule.setFarmerName(rs.getString("farmer_name"));
            schedule.setFarmerMobile(rs.getString("farmer_mobile"));
            schedule.setTraderMobile(null);
            schedule.setProductId(rs.getString("product_id"));
            schedule.setProductName(rs.getString("product_name"));
            schedule.setToleranceMin(rs.getDouble("tolerance_min"));
            schedule.setToleranceMax(rs.getDouble("tolerance_max"));
        } else {
            schedule.setToleranceMin(0);
            schedule.setToleranceMax(0);
        }
        return schedule;
    }

    private static String blankDashToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || "-".equals(trimmed) || "NA".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed;
    }

    private static Instant readInstant(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static Long readLongObject(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    static ScheduleStatus mapScheduleStatus(String liftingStatus, String downloadFlag) {
        String normalized = normalizeStatusToken(liftingStatus);
        if (normalized != null) {
            return switch (normalized) {
                case "COMPLETED", "CANCELLED" -> ScheduleStatus.COMPLETED;
                case "IN_PROGRESS" -> ScheduleStatus.IN_PROGRESS;
                case "DOWNLOADED" -> ScheduleStatus.DOWNLOADED;
                case "PENDING" -> ScheduleStatus.ASSIGNED;
                default -> ScheduleStatus.ASSIGNED;
            };
        }
        if ("Y".equalsIgnoreCase(downloadFlag)) {
            return ScheduleStatus.DOWNLOADED;
        }
        return ScheduleStatus.ASSIGNED;
    }

    private static String normalizeStatusToken(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

}
