package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.domain.DeliveryCompletedWeighmentHeader;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.util.InternalBranchCodeSupport;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.WeighmentItemIdSupport;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ensures {@code SUG_MAI_BIRDS_WEIGHMENT} exists for a mobile schedule.
 * Header rows are often created by ERP with a different {@code wm_supervisor_code} than
 * {@code sug_mai_birds_lifting_order.mobileuserempid}; submit matches by {@code schedule_no} only
 * after lifting-order ownership is validated in {@link com.suguna.weighment_api_service.service.TransactionService}.
 */
@Component
public class WeighmentHeaderSqlClient {

    private static final String ORDER_SUPERVISOR_MATCH =
            """
             (TRIM(o.mobileuserempid) = TRIM(?)
              OR LTRIM(TRIM(o.mobileuserempid), '0') = LTRIM(TRIM(?), '0'))
            """;

    private static final String COUNT_HEADER_BY_SCHEDULE_SQL =
            """
            SELECT COUNT(*)
              FROM sug_mai_birds_weighment w
             WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + ScheduleIdSupport.WEIGHMENT_EXCLUDE_DELIVERY_SOURCE;

    static final String FIND_DELIVERY_HEADER_TRANS_ID_SQL =
            """
            SELECT w.trans_id
              FROM sug_mai_birds_weighment w
             WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + """
               AND TRIM(w.order_number) = TRIM(?)
               AND UPPER(TRIM(w.source)) = 'DELIVERY'
             ORDER BY w.trans_id DESC
             FETCH FIRST 1 ROW ONLY
            """;

    /**
     * Same HZ shop profile as schedule list: {@code hz_cust_accounts.account_number} → {@code hz_parties.party_name}
     * + SHIP_TO site (address / GPS). Bind: customer code.
     */
    static final String HZ_SHOP_CUSTOMER_SQL =
            """
            SELECT customer_name, address, retailer_latitude, retailer_longitude
              FROM (
                SELECT hp.party_name AS customer_name,
                       NVL(
                           NULLIF(TRIM(
                               NVL(TRIM(CAST(hl.address1 AS VARCHAR2(4000))), '')
                               || NVL2(TRIM(CAST(hl.address2 AS VARCHAR2(4000))),
                                       ', ' || TRIM(CAST(hl.address2 AS VARCHAR2(4000))), '')
                               || NVL2(TRIM(CAST(hl.city AS VARCHAR2(4000))),
                                       ', ' || TRIM(CAST(hl.city AS VARCHAR2(4000))), '')
                           ), ''),
                           NULLIF(TRIM(CAST(hcas.address_text AS VARCHAR2(4000))), '')
                       ) AS address,
                       CASE WHEN REGEXP_LIKE(TRIM(TO_CHAR(hcas.attribute11)), '^-?\\d+(\\.\\d+)?$')
                            THEN TO_NUMBER(TRIM(TO_CHAR(hcas.attribute11))) END AS retailer_latitude,
                       CASE WHEN REGEXP_LIKE(TRIM(TO_CHAR(hcas.attribute10)), '^-?\\d+(\\.\\d+)?$')
                            THEN TO_NUMBER(TRIM(TO_CHAR(hcas.attribute10))) END AS retailer_longitude,
                       ROW_NUMBER() OVER (
                           PARTITION BY TRIM(TO_CHAR(hca.account_number))
                           ORDER BY hca.cust_account_id, csu.site_use_id
                       ) AS rn
                  FROM apps.hz_cust_accounts hca
                  JOIN apps.hz_parties hp
                    ON hp.party_id = hca.party_id
                  LEFT JOIN apps.hz_cust_acct_sites_all hcas
                    ON hcas.cust_account_id = hca.cust_account_id
                  LEFT JOIN apps.hz_cust_site_uses_all csu
                    ON csu.cust_acct_site_id = hcas.cust_acct_site_id
                   AND csu.site_use_code = 'SHIP_TO'
                   AND csu.status = 'A'
                  LEFT JOIN apps.hz_party_sites hps
                    ON hps.party_site_id = hcas.party_site_id
                  LEFT JOIN apps.hz_locations hl
                    ON hl.location_id = hps.location_id
                 WHERE TRIM(TO_CHAR(hca.account_number)) = TRIM(?)
              )
             WHERE rn = 1
            """;

    static final String INSERT_COMPLETED_DELIVERY_HEADER_SQL =
            """
            INSERT INTO sug_mai_birds_weighment (
                trans_id,
                schedule_no,
                ref_id,
                wm_supervisor_code,
                farm_code,
                farm_name,
                branch_code,
                bird_type,
                item_id,
                ordered_qty,
                order_number,
                customer_code,
                customer_name,
                customer_location,
                vehicle_no,
                dirver_name,
                no_of_birds,
                no_of_cages,
                empty_wt,
                gross_wt,
                net_wt,
                avg_wt,
                latitude,
                longitude,
                wm_start_time,
                wm_end_time,
                status,
                source,
                dc_date,
                creation_date,
                updated_date
            )
            SELECT sug_mai_birds_weighment_s.NEXTVAL,
                   o.erpindentid,
                   sug_mai_birds_weighment_ref_s.NEXTVAL,
                   o.mobileuserempid,
                   o.farmercode,
                   o.farmername,
                   REGEXP_SUBSTR(TRIM(NVL(?, o.cus_location)), '^[^:]+'),
                   NVL(NULLIF(TRIM(o.ordertype), ''), 'BROILER'),
                   ?,
                   ?,
                   ?,
                   ?,
                   NVL(?, hz.customer_name),
                   hz.address,
                   o.vehicleno,
                   o.driver,
                   ?,
                   ?,
                   ?,
                   ?,
                   ?,
                   ?,
                   NVL(?, NULLIF(hz.retailer_latitude, 0)),
                   NVL(?, NULLIF(hz.retailer_longitude, 0)),
                   ?,
                   ?,
                   'Pending',
                   'DELIVERY',
                   o.order_request_date,
                   SYSDATE,
                   SYSDATE
              FROM sug_mai_birds_lifting_order o
              LEFT JOIN (
                SELECT CAST(NULL AS VARCHAR2(400)) AS customer_name,
                       CAST(NULL AS VARCHAR2(4000)) AS address,
                       CAST(NULL AS NUMBER) AS retailer_latitude,
                       CAST(NULL AS NUMBER) AS retailer_longitude
                  FROM dual
              ) hz ON 1 = 1
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_EQ
            + """
               AND """
            + ORDER_SUPERVISOR_MATCH
            + """
               AND NOT EXISTS (
                    SELECT 1
                      FROM sug_mai_birds_weighment w
                     WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + """
                       AND TRIM(w.order_number) = TRIM(?)
                       AND UPPER(TRIM(w.source)) = 'DELIVERY'
               )
            """;

    static final String INSERT_HEADER_FROM_ORDER_SQL =
            """
            INSERT INTO sug_mai_birds_weighment (
                trans_id,
                schedule_no,
                ref_id,
                wm_supervisor_code,
                farm_code,
                farm_name,
                branch_code,
                bird_type,
                item_id,
                ordered_qty,
                order_number,
                customer_code,
                customer_name,
                customer_location,
                vehicle_no,
                dirver_name,
                status,
                npick_status,
                dc_date,
                creation_date,
                source
            )
            SELECT sug_mai_birds_weighment_s.NEXTVAL,
                   o.erpindentid,
                   sug_mai_birds_weighment_ref_s.NEXTVAL,
                   o.mobileuserempid,
                   o.farmercode,
                   NVL(f.farm_name_village, o.farmername),
                   REGEXP_SUBSTR(TRIM(o.branchcode), '^[^:]+'),
                   CASE
                     WHEN UPPER(TRIM(NVL(o.source, 'X'))) = 'BREEDER'
                     THEN NULLIF(TRIM(o.bird_type), '')
                     ELSE NVL(NULLIF(TRIM(o.ordertype), ''), 'BROILER')
                   END,
                   ?,
                   NVL(o.no_of_birds, 0),
                   TO_CHAR(o.ordernumber),
                   TO_CHAR(o.customercode),
                   o.cus_name,
                   o.cus_location,
                   o.vehicleno,
                   o.driver,
                   'Pending',
                   'Y',
                   o.order_request_date,
                   SYSDATE,
                   NVL(o.source, 'MOBILE')
              FROM sug_mai_birds_lifting_order o
              LEFT JOIN sug_farm_mst_header f
                ON TRIM(f.farm_code) = TRIM(o.farmercode)
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_EQ
            + """
               AND """
            + ORDER_SUPERVISOR_MATCH;

    /**
     * Match weighment by indent {@code schedule_no} or sales {@code order_number} (same schedule id binds x4).
     */
    private static final String WEIGHMENT_INDENT_OR_ORDER_MATCH =
            """
             (
              TO_CHAR(w.schedule_no) = TRIM(?)
              OR TO_CHAR(w.schedule_no) = REGEXP_SUBSTR(TRIM(?), '^[^/]+')
              OR TRIM(w.order_number) = TRIM(?)
              OR TRIM(w.order_number) = REGEXP_SUBSTR(TRIM(?), '^[^/]+')
             )
            """;

    private static final String FILL_DELIVERY_CUSTOMER_SQL =
            """
            MERGE INTO sug_mai_birds_weighment w
            USING (
            """
            + HZ_SHOP_CUSTOMER_SQL
            + """
            ) hz
            ON (w.trans_id = ?)
            WHEN MATCHED THEN UPDATE SET
                   w.customer_code = NVL(NULLIF(TRIM(w.customer_code), ''), ?),
                   w.customer_name = NVL(NULLIF(TRIM(w.customer_name), ''), NVL(?, hz.customer_name)),
                   w.customer_location = NVL(NULLIF(TRIM(w.customer_location), ''), hz.address),
                   w.latitude = NVL(w.latitude, NULLIF(hz.retailer_latitude, 0)),
                   w.longitude = NVL(w.longitude, NULLIF(hz.retailer_longitude, 0)),
                   w.updated_date = SYSDATE
            """;

    static final String FIND_ORDER_ITEM_SQL =
            """
            SELECT o.source,
                   o.bird_type,
                   o.item_id
              FROM sug_mai_birds_lifting_order o
             WHERE """
            + ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_EQ
            + """
               AND ROWNUM = 1
            """;

    private static final String UPDATE_VEHICLE_SQL =
            """
            UPDATE sug_mai_birds_weighment w
               SET w.vehicle_no = NVL(?, w.vehicle_no),
                   w.dirver_name = NVL(?, w.dirver_name),
                   w.vehicle_type = NVL(?, w.vehicle_type),
                   w.updated_date = SYSDATE
             WHERE """
                    + WEIGHMENT_INDENT_OR_ORDER_MATCH
                    + ScheduleIdSupport.WEIGHMENT_EXCLUDE_DELIVERY_SOURCE;

    private final JdbcTemplate jdbcTemplate;
    private final OracleErpProperties erpProperties;

    public WeighmentHeaderSqlClient(JdbcTemplate jdbcTemplate, OracleErpProperties erpProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.erpProperties = erpProperties;
    }

    /**
     * Fills {@code ref_id} from {@code sug_mai_birds_weighment_ref_s} when it is missing or still equal to
     * {@code schedule_no}. Does not call {@code sug_mai_birds_weighment_s}.
     */
    public void assignRefIdIfMissing(String scheduleId) {
        Long scheduleNo = ScheduleIdSupport.erpIndentBind(ScheduleIdSupport.normalize(scheduleId));
        if (scheduleNo == null) {
            return;
        }
        Integer pending = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                  FROM sug_mai_birds_weighment w
                 WHERE w.schedule_no = ?
                   AND NVL(UPPER(TRIM(w.source)), 'X') <> 'DELIVERY'
                   AND (w.ref_id IS NULL OR w.ref_id = w.schedule_no)
                """,
                Integer.class,
                scheduleNo);
        if (pending == null || pending == 0) {
            return;
        }
        jdbcTemplate.update(
                """
                UPDATE sug_mai_birds_weighment w
                   SET w.ref_id = ?
                 WHERE w.schedule_no = ?
                   AND NVL(UPPER(TRIM(w.source)), 'X') <> 'DELIVERY'
                   AND (w.ref_id IS NULL OR w.ref_id = w.schedule_no)
                """,
                nextWeighmentRefId(),
                scheduleNo);
    }

    /**
     * Next {@code ref_id} from {@code sug_mai_birds_weighment_ref_s}. Does not call
     * {@code sug_mai_birds_weighment_s}, so {@code trans_id} generation is unchanged.
     */
    private long nextWeighmentRefId() {
        Long refId = jdbcTemplate.queryForObject(
                "SELECT sug_mai_birds_weighment_ref_s.NEXTVAL FROM dual",
                Long.class);
        if (refId == null) {
            throw new IllegalStateException("Could not allocate weighment ref_id");
        }
        return refId;
    }

    public void ensureHeaderForSchedule(String scheduleId, String supervisorCode) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        Integer count = jdbcTemplate.queryForObject(
                COUNT_HEADER_BY_SCHEDULE_SQL,
                Integer.class,
                ScheduleIdSupport.erpIndentBind(normalizedScheduleId));
        if (count != null && count > 0) {
            return;
        }
        OrderItemContext orderItem = findOrderItemContext(normalizedScheduleId);
        int inserted = jdbcTemplate.update(
                INSERT_HEADER_FROM_ORDER_SQL,
                resolveHeaderItemId(orderItem),
                ScheduleIdSupport.erpIndentBind(normalizedScheduleId),
                supervisorCode,
                supervisorCode);
        if (inserted == 0) {
            throw new ResourceNotFoundException("Lifting order", scheduleId);
        }
    }

    /**
     * One header per completed shop. Copies farm/vehicle from the lifting indent; does not update the farm row.
     *
     * @return {@code trans_id} of the delivery header
     */
    public long ensureCompletedDeliveryHeader(DeliveryCompletedWeighmentHeader header) {
        String scheduleId = ScheduleIdSupport.normalize(header.getScheduleId());
        String orderNo = header.getRetailOrderNo() == null ? "" : header.getRetailOrderNo().trim();
        String supervisorCode = header.getSupervisorCode();
        String customerCode = blankToNull(header.getCustomerCode());
        String customerName = blankToNull(header.getCustomerName());
        Long scheduleNo = ScheduleIdSupport.erpIndentBind(scheduleId);
        Long itemId = resolveHeaderItemId(findOrderItemContext(scheduleId));
        int inserted = jdbcTemplate.update(
                INSERT_COMPLETED_DELIVERY_HEADER_SQL,
                InternalBranchCodeSupport.fromLabel(header.getBranchCode()),
                itemId,
                header.getOrderedQty(),
                orderNo,
                customerCode,
                customerName,
                header.getNoOfBirds(),
                header.getNoOfCages(),
                header.getEmptyWt(),
                header.getGrossWt(),
                header.getNetWt(),
                header.getAvgWt(),
                header.getLatitude(),
                header.getLongitude(),
                timestamp(header.getWmStartTime()),
                timestamp(header.getWmEndTime()),
                scheduleNo,
                supervisorCode,
                supervisorCode,
                scheduleNo,
                orderNo);
        Long transId = findDeliveryHeaderTransId(scheduleId, orderNo);
        if (transId != null) {
            if (inserted > 0 && customerName == null) {
                fillDeliveryCustomer(transId, customerCode, customerName);
            }
            return transId;
        }
        if (inserted == 0) {
            throw new ResourceNotFoundException(
                    "Lifting order for delivery weighment header, schedule " + scheduleId);
        }
        throw new ResourceNotFoundException(
                "Delivery weighment header for order " + orderNo + " schedule " + scheduleId);
    }

    private void fillDeliveryCustomer(long transId, String customerCode, String customerName) {
        jdbcTemplate.update(
                FILL_DELIVERY_CUSTOMER_SQL,
                customerCode,
                transId,
                customerCode,
                customerName);
    }

    public Long findDeliveryHeaderTransId(String scheduleId, String retailOrderNo) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        String orderNo = retailOrderNo == null ? "" : retailOrderNo.trim();
        List<Long> ids = jdbcTemplate.query(
                FIND_DELIVERY_HEADER_TRANS_ID_SQL,
                (rs, rowNum) -> rs.getLong("trans_id"),
                ScheduleIdSupport.erpIndentBind(normalized),
                orderNo);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    /**
     * Updates {@code VEHICLE_NO} / {@code DIRVER_NAME} on existing weighment headers. No-op when no header yet
     * (start/PATCH can run before first weighment insert).
     */
    public int updateVehicle(String scheduleId, String vehicleNo, String driverName) {
        return updateVehicle(scheduleId, vehicleNo, driverName, null);
    }

    public int updateVehicle(String scheduleId, String vehicleNo, String driverName, String vehicleType) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        String plate = blankToNull(vehicleNo);
        String driver = blankToNull(driverName);
        String type = blankToNull(vehicleType);
        if (plate == null && driver == null && type == null) {
            return 0;
        }
        return jdbcTemplate.update(
                UPDATE_VEHICLE_SQL,
                plate,
                driver,
                type,
                normalized,
                normalized,
                normalized,
                normalized);
    }

    public OrderItemContext findOrderItemContext(String scheduleId) {
        Long scheduleNo = ScheduleIdSupport.erpIndentBind(ScheduleIdSupport.normalize(scheduleId));
        if (scheduleNo == null) {
            return OrderItemContext.missing();
        }
        List<OrderItemContext> rows = jdbcTemplate.query(
                FIND_ORDER_ITEM_SQL,
                (rs, rowNum) -> new OrderItemContext(
                        rs.getString("source"),
                        rs.getString("bird_type"),
                        readItemId(rs.getBigDecimal("item_id"))),
                scheduleNo);
        return rows.isEmpty() ? OrderItemContext.missing() : rows.get(0);
    }

    public Long resolveHeaderItemId(OrderItemContext orderItem) {
        OrderItemContext context = orderItem == null ? OrderItemContext.missing() : orderItem;
        if (WeighmentItemIdSupport.isBreederSource(context.source())) {
            WeighmentItemIdSupport.resolveBirdType(context.source(), context.birdType(), null);
        }
        return WeighmentItemIdSupport.resolveItemId(
                context.source(), context.birdType(), context.itemId(), weighmentItemId());
    }

    public String resolveHeaderBirdType(OrderItemContext orderItem, String requestBirdType) {
        OrderItemContext context = orderItem == null ? OrderItemContext.missing() : orderItem;
        return WeighmentItemIdSupport.resolveBirdType(context.source(), context.birdType(), requestBirdType);
    }

    private Long weighmentItemId() {
        Long itemId = erpProperties.getWeighmentItemId();
        return itemId == null ? WeighmentItemIdSupport.DEFAULT_ITEM_ID : itemId;
    }

    private static Long readItemId(BigDecimal itemId) {
        return itemId == null ? null : itemId.longValue();
    }

    public record OrderItemContext(String source, String birdType, Long itemId) {
        public static OrderItemContext missing() {
            return new OrderItemContext(null, null, null);
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank() || "-".equals(value.trim())) {
            return null;
        }
        return value.trim();
    }
}
