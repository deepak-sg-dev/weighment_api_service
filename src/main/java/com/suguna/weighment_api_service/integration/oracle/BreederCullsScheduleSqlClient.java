package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.otp.PartyType;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads and updates breeder culls rows on {@code SUG_MAI_BIRDS_LIFTING_ORDER}
 * ({@code SOURCE=BREEDER}, {@code APPLICATION=BRD-WEIGHMENT}).
 */
@Component
public class BreederCullsScheduleSqlClient {

    private static final String FARM_CODE_EXPR =
            "TRIM(NVL(NULLIF(TRIM(o.farmercode), ''), o.branchcode))";

    private static final String FARM_HEADER_JOIN =
            """
              LEFT JOIN sug_farm_mst_header f
                ON f.farm_code = """
                    + FARM_CODE_EXPR
                    + "\n";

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

    private static final String BREEDER_SCOPE =
            """
             AND UPPER(TRIM(NVL(o.source, 'X'))) = 'BREEDER'
             AND NVL(o.application, ?) = ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final OracleErpProperties erpProperties;

    public BreederCullsScheduleSqlClient(JdbcTemplate jdbcTemplate, OracleErpProperties erpProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.erpProperties = erpProperties;
    }

    public List<LiftingSchedule> listSchedules(
            String supervisorCode,
            Set<ScheduleStatus> statuses,
            ScheduleListFilter listFilter,
            boolean includeAllStatuses) {
        ScheduleListFilter filter = listFilter == null ? ScheduleListFilter.none() : listFilter;
        List<String> supervisorKeys = LiftingScheduleSqlClient.supervisorBindKeys(supervisorCode);
        int lookbackDays = filter.effectiveLookbackDays(erpProperties);
        String sql = listSelect()
                + " WHERE "
                + supervisorPredicate(supervisorKeys)
                + BREEDER_SCOPE
                + ScheduleListFilterSql.lookbackPredicate(lookbackDays)
                + scheduleIdsPredicate(filter)
                + ScheduleListFilterSql.extraPredicate(filter, true)
                + statusWhere(statuses, includeAllStatuses);

        List<Object> args = new ArrayList<>(supervisorKeys);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(BreederCullsConstants.APPLICATION);
        if (lookbackDays > 0) {
            args.add(lookbackDays);
        }
        appendScheduleIdBinds(args, filter);
        ScheduleListFilterSql.appendExtraBinds(args, filter);
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapSchedule(rs, false), args.toArray());
    }

    public Optional<LiftingSchedule> findDetail(String supervisorCode, String scheduleId) {
        return findOne(supervisorCode, scheduleId, true);
    }

    /** Public DC PDF lookup by schedule id only. No supervisor token is required. */
    public Optional<LiftingSchedule> findDetailPublic(String scheduleId) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        String sql = detailSelect()
                + " WHERE 1 = 1 "
                + BREEDER_SCOPE
                + " AND "
                + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<LiftingSchedule> rows = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> mapSchedule(rs, true),
                BreederCullsConstants.APPLICATION,
                BreederCullsConstants.APPLICATION,
                normalized,
                normalized);
        return rows.stream().findFirst();
    }

    public Optional<LiftingSchedule> findForAction(String supervisorCode, String scheduleId) {
        return findOne(supervisorCode, scheduleId, false);
    }

    public Optional<ScheduleOtpSqlClient.ScheduleOtpRow> findOtpContext(String supervisorCode, String scheduleId) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        List<String> supervisorKeys = LiftingScheduleSqlClient.supervisorBindKeys(supervisorCode);
        String sql =
                """
                SELECT o.farmer_otp,
                       o.trader_otp,
                       o.farmer_mobile_no,
                       o.customercode
                  FROM sug_mai_birds_lifting_order o
                 WHERE """
                        + supervisorPredicate(supervisorKeys)
                        + BREEDER_SCOPE
                        + " AND "
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<Object> args = new ArrayList<>(supervisorKeys);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(normalized);
        args.add(normalized);
        List<ScheduleOtpSqlClient.ScheduleOtpRow> rows = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ScheduleOtpSqlClient.ScheduleOtpRow(
                        rs.getObject("farmer_otp"),
                        rs.getObject("trader_otp"),
                        rs.getString("farmer_mobile_no"),
                        rs.getString("customercode")),
                args.toArray());
        return rows.stream().findFirst();
    }

    public void markDownloaded(String supervisorCode, String scheduleId, MarkScheduleDownloadedRequest request) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        int updated = jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.download_flag = 'Y',
                       o.downloaded_date = ?,
                       o.lifting_status = 'DOWNLOADED',
                       o.updated_at = SYSDATE,
                       o.updated_by = ?
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + BREEDER_SCOPE
                        + " AND "
                        + supervisorMatch(),
                Timestamp.from(request.getDownloadedAt()),
                trimUpdatedBy(supervisorCode),
                normalized,
                normalized,
                BreederCullsConstants.APPLICATION,
                BreederCullsConstants.APPLICATION,
                supervisorCode,
                supervisorCode);
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
    }

    public void start(String supervisorCode, String scheduleId, StartScheduleRequest request) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        int updated = jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.started_date = ?,
                       o.lifting_status = 'IN_PROGRESS',
                       o.updated_at = SYSDATE,
                       o.updated_by = ?
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + BREEDER_SCOPE
                        + " AND "
                        + supervisorMatch(),
                Timestamp.from(request.getStartedAt()),
                trimUpdatedBy(supervisorCode),
                normalized,
                normalized,
                BreederCullsConstants.APPLICATION,
                BreederCullsConstants.APPLICATION,
                supervisorCode,
                supervisorCode);
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
    }

    public void updateVehicle(
            String supervisorCode,
            String scheduleId,
            String vehicleNumber,
            String driverName,
            String driverMobile,
            String updatedBy) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        String safeVehicle = truncate(
                VehicleRegistrationSupport.normalizeOrNull(vehicleNumber),
                VehicleRegistrationSupport.ORACLE_VEHICLENO_MAX);
        int updated = jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.vehicleno = ?,
                       o.driver = ?,
                       o.driver_mobile = ?,
                       o.updated_at = SYSDATE,
                       o.updated_by = ?
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH
                        + BREEDER_SCOPE
                        + " AND "
                        + supervisorMatch(),
                safeVehicle,
                truncate(driverName, 240),
                driverMobile == null ? null : driverMobile.trim(),
                trimUpdatedBy(updatedBy),
                normalized,
                normalized,
                BreederCullsConstants.APPLICATION,
                BreederCullsConstants.APPLICATION,
                supervisorCode,
                supervisorCode);
        if (updated == 0) {
            throw new ResourceNotFoundException("Schedule", scheduleId);
        }
    }

    public void replacePartyOtp(String supervisorCode, String scheduleId, PartyType partyType, String newOtp) {
        String column =
                switch (partyType) {
                    case FARMER -> "farmer_otp";
                    case TRADER -> "trader_otp";
                    case CUSTOMER -> throw new IllegalArgumentException("CUSTOMER OTP is not used for breeder culls");
                };
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        List<String> supervisorKeys = LiftingScheduleSqlClient.supervisorBindKeys(supervisorCode);
        String sql =
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o."""
                        + column
                        + """
                 = ?,
                       o.updated_at = SYSDATE,
                       o.updated_by = ?
                 WHERE """
                        + supervisorPredicate(supervisorKeys)
                        + BREEDER_SCOPE
                        + " AND "
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<Object> args = new ArrayList<>();
        args.add(newOtp);
        args.add(trimUpdatedBy(supervisorCode));
        args.addAll(supervisorKeys);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(normalized);
        args.add(normalized);
        jdbcTemplate.update(sql, args.toArray());
    }

    public void markLiftingCompleted(String supervisorCode, String scheduleId) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_lifting_order o
                   SET o.lifting_status = 'COMPLETED',
                       o.updated_at = SYSDATE,
                       o.updated_by = ?
                 WHERE """
                        + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_EQ
                        + BREEDER_SCOPE
                        + " AND "
                        + supervisorMatch(),
                trimUpdatedBy(supervisorCode),
                ScheduleIdSupport.erpIndentBind(normalized),
                BreederCullsConstants.APPLICATION,
                BreederCullsConstants.APPLICATION,
                supervisorCode,
                supervisorCode);
    }

    private Optional<LiftingSchedule> findOne(String supervisorCode, String scheduleId, boolean detail) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        List<String> supervisorKeys = LiftingScheduleSqlClient.supervisorBindKeys(supervisorCode);
        String sql = (detail ? detailSelect() : listSelect())
                + " WHERE "
                + supervisorPredicate(supervisorKeys)
                + BREEDER_SCOPE
                + " AND "
                + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH;
        List<Object> args = new ArrayList<>(supervisorKeys);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(BreederCullsConstants.APPLICATION);
        args.add(normalized);
        args.add(normalized);
        List<LiftingSchedule> rows =
                jdbcTemplate.query(sql, (rs, rowNum) -> mapSchedule(rs, detail), args.toArray());
        return rows.stream().findFirst();
    }

    private String listSelect() {
        return """
            SELECT TO_CHAR(o.erpindentid) AS schedule_id,
                   o.mobileuserempid AS supervisor_code,
                   f.farm_code AS farm_id,
                   f.farm_name_village AS farm_name,
                   o.bird_type AS bird_type,
                   o.weighment_type AS scale_type,
                   NVL(o.no_of_birds, 0) AS planned_quantity,
                   NVL(o.no_of_kgs, 0) AS planned_quantity_kg,
                   NVL(o.order_request_date, o.creation_date) AS order_request_date,
                   o.branchcode AS branch_code,
                   TO_CHAR(o.branchid) AS branch_id,
                   TRIM(org.branch_name) AS branch_name,
                   o.ordernumber AS sales_order_no,
                   NVL(o.body_wt, 0) AS body_wt,
                   o.vehicleno AS vehicle_no,
                   o.driver AS driver_name,
                   o.driver_mobile AS driver_mobile_column,
                   NVL(f.farm_name_village, o.farmername) AS farm_location,
                   o.source AS order_source,
                   o.customercode AS customer_code,
                   o.cus_name AS customer_name,
                   o.cus_location AS customer_location,
                   NVL(o.download_flag, 'N') AS download_flag,
                   o.downloaded_date,
                   o.started_date,
                   o.lifting_status,
                   o.delivery_status,
                   f.latitude AS farm_latitude,
                   f.longitude AS farm_longitude
              FROM sug_mai_birds_lifting_order o
            """
                + FARM_HEADER_JOIN
                + BRANCH_ORG_JOIN;
    }

    private String detailSelect() {
        return """
            SELECT TO_CHAR(o.erpindentid) AS schedule_id,
                   o.mobileuserempid AS supervisor_code,
                   f.farm_code AS farm_id,
                   f.farm_name_village AS farm_name,
                   o.bird_type AS bird_type,
                   o.weighment_type AS scale_type,
                   NVL(o.no_of_birds, 0) AS planned_quantity,
                   NVL(o.no_of_kgs, 0) AS planned_quantity_kg,
                   o.order_request_date,
                   o.branchcode AS branch_code,
                   TO_CHAR(o.branchid) AS branch_id,
                   (SELECT MAX(TRIM(org.branch_name))
                      FROM sug_organization_mv org
                     WHERE org.branch_id = o.branchid) AS branch_name,
                   o.ordernumber AS sales_order_no,
                   NVL(o.body_wt, 0) AS body_wt,
                   o.vehicleno AS vehicle_no,
                   o.driver AS driver_name,
                   o.driver_mobile AS driver_mobile_column,
                   NVL(f.farm_name_village, o.farmername) AS farm_location,
                   o.source AS order_source,
                   NVL(o.download_flag, 'N') AS download_flag,
                   o.downloaded_date,
                   o.started_date,
                   o.lifting_status,
                   o.delivery_status,
                   f.latitude AS farm_latitude,
                   f.longitude AS farm_longitude,
                   NVL(o.avg_wt_low, 0) AS tolerance_min,
                   NVL(o.avg_wt_high, 0) AS tolerance_max,
            """
                + FARM_CODE_EXPR
                + """
                    AS farmer_id,
                   NVL(f.farmer_name, o.farmername) AS farmer_name,
                   o.farmer_mobile_no AS farmer_mobile,
                   o.customercode AS customer_code,
                   o.cus_name AS customer_name,
                   o.cus_location AS customer_location,
                   o.bird_type AS product_id,
                   o.bird_type AS product_name
              FROM sug_mai_birds_lifting_order o
            """
                + FARM_HEADER_JOIN;
    }

    private LiftingSchedule mapSchedule(java.sql.ResultSet rs, boolean detail) throws java.sql.SQLException {
        String downloadFlag = rs.getString("download_flag");
        String liftingStatusRaw = rs.getString("lifting_status");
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
        schedule.setSalesOrderNo(readLong(rs, "sales_order_no"));
        schedule.setVehicleNumber(VehicleRegistrationSupport.displayOrNull(rs.getString("vehicle_no")));
        schedule.setDriverName(blankDashToNull(rs.getString("driver_name")));
        schedule.setDriverMobile(blankDashToNull(rs.getString("driver_mobile_column")));
        schedule.setFarmLocation(rs.getString("farm_location"));
        schedule.setFarmId(rs.getString("farm_id"));
        schedule.setFarmName(rs.getString("farm_name"));
        schedule.setPlannedQuantity(rs.getInt("planned_quantity"));
        schedule.setOperationType(blankToNull(rs.getString("bird_type")));
        schedule.setScaleType(blankToNull(rs.getString("scale_type")));
        schedule.setStatus(LiftingScheduleSqlClient.mapScheduleStatus(liftingStatusRaw, downloadFlag));
        schedule.setDownloaded("Y".equalsIgnoreCase(downloadFlag));
        schedule.setLiftingStatus(normalize(liftingStatusRaw));
        schedule.setDeliveryStatus(null);
        schedule.setStandardBirdsPerCage(erpProperties.getStandardBirdsPerCage());
        schedule.setStableDurationMs(erpProperties.getStableDurationMs());
        schedule.setCaptureMode("AUTO");
        schedule.setCompletionPhotoRequired(false);
        schedule.setGeofenceRadiusMeters(erpProperties.getDefaultGeofenceRadiusMeters());
        schedule.setFarmLatitude(rs.getDouble("farm_latitude"));
        schedule.setFarmLongitude(rs.getDouble("farm_longitude"));
        schedule.setTraderId(rs.getString("customer_code"));
        schedule.setTraderName(rs.getString("customer_name"));
        schedule.setCustomerLocation(rs.getString("customer_location"));
        if (detail) {
            schedule.setFarmerId(firstNonBlank(rs.getString("farmer_id"), rs.getString("branch_code")));
            schedule.setFarmerName(rs.getString("farmer_name"));
            schedule.setFarmerMobile(rs.getString("farmer_mobile"));
            schedule.setProductId(rs.getString("product_id"));
            schedule.setProductName(rs.getString("product_name"));
            schedule.setToleranceMin(rs.getDouble("tolerance_min"));
            schedule.setToleranceMax(rs.getDouble("tolerance_max"));
        }
        return schedule;
    }

    private static String supervisorPredicate(List<String> keys) {
        if (keys.size() == 1) {
            return "o.mobileuserempid = ?";
        }
        return "(o.mobileuserempid = ? OR o.mobileuserempid = ?)";
    }

    private static String supervisorMatch() {
        return """
             (TRIM(o.mobileuserempid) = TRIM(?)
              OR LTRIM(TRIM(o.mobileuserempid), '0') = LTRIM(TRIM(?), '0'))
            """;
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

    private static String statusWhere(Set<ScheduleStatus> statuses, boolean includeAllStatuses) {
        if (includeAllStatuses) {
            return "";
        }
        if (statuses == null || statuses.isEmpty()) {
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

    private static Instant readInstant(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static Long readLong(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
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

    private static String blankToNull(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }

    private static String firstNonBlank(String first, String second) {
        String value = blankToNull(first);
        return value != null ? value : blankToNull(second);
    }

    private static String trimUpdatedBy(String supervisorCode) {
        if (supervisorCode == null) {
            return null;
        }
        String trimmed = supervisorCode.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
