package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentResponse;
import com.suguna.weighment_api_service.dto.transaction.TransactionAcknowledgementResponse;
import com.suguna.weighment_api_service.dto.transaction.TransactionCorrectionRequest;
import com.suguna.weighment_api_service.dto.transaction.TransactionRetryRequest;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.WeighmentSubmitKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Component
public class TransactionSqlClient {

    private static final Logger log = LoggerFactory.getLogger(TransactionSqlClient.class);
    private static final DateTimeFormatter ISO_INSTANT = DateTimeFormatter.ISO_INSTANT;
    private static final String RECEIVED_STATUS = "RECEIVED";

    private static final String ACKNOWLEDGEMENT_SQL =
            """
            SELECT w.trans_id,
                   w.status,
                   w.remarks,
                   w.updated_date,
                   w.manual_dc_no
              FROM sug_mai_birds_weighment w
             WHERE TO_CHAR(w.trans_id) = TRIM(?)
                OR TRIM(w.manual_dc_no) = TRIM(?)
            """;

    private static final String FIND_BY_SCHEDULE_SQL =
            """
            SELECT w.trans_id,
                   w.status,
                   w.remarks,
                   w.updated_date,
                   w.manual_dc_no,
                   TO_CHAR(w.schedule_no) AS schedule_no
              FROM sug_mai_birds_weighment w
             WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + ScheduleIdSupport.WEIGHMENT_EXCLUDE_DELIVERY_SOURCE
            + """
             ORDER BY w.updated_date DESC NULLS LAST
             FETCH FIRST 1 ROW ONLY
            """;

    private static final String SUBMIT_UPDATE_SQL =
            """
            UPDATE sug_mai_birds_weighment w
               SET w.no_of_birds = ?,
                   w.no_of_cages = ?,
                   w.empty_wt = ?,
                   w.gross_wt = ?,
                   w.net_wt = ?,
                   w.avg_wt = ?,
                   w.latitude = ?,
                   w.longitude = ?,
                   w.vehicle_no = NVL(?, w.vehicle_no),
                   w.dirver_name = NVL(?, w.dirver_name),
                   w.scale_no = NVL(?, w.scale_no),
                   w.bird_type = NVL(?, w.bird_type),
                   w.ordered_qty = NVL(?, w.ordered_qty),
                   w.wm_start_time = NVL(?, w.wm_start_time),
                   w.wm_end_time = NVL(?, w.wm_end_time),
                   w.vehicle_outtime = NVL(?, w.vehicle_outtime),
                   w.wm_supervisor_code = ?,
                   w.status = 'Pending',
                   w.item_id = NVL(?, w.item_id),
                   w.customer_code = NVL(
                       NULLIF(TRIM(w.customer_code), ''),
                       (SELECT TO_CHAR(o.customercode)
                          FROM sug_mai_birds_lifting_order o
                         WHERE o.erpindentid = TO_CHAR(w.schedule_no)
                           AND ROWNUM = 1)),
                   w.customer_name = NVL(
                       NULLIF(TRIM(w.customer_name), ''),
                       (SELECT o.cus_name
                          FROM sug_mai_birds_lifting_order o
                         WHERE o.erpindentid = TO_CHAR(w.schedule_no)
                           AND ROWNUM = 1)),
                   w.customer_location = NVL(
                       NULLIF(TRIM(w.customer_location), ''),
                       (SELECT o.cus_location
                          FROM sug_mai_birds_lifting_order o
                         WHERE o.erpindentid = TO_CHAR(w.schedule_no)
                           AND ROWNUM = 1)),
                   w.branch_code = REGEXP_SUBSTR(
                       TRIM(NVL(
                           w.branch_code,
                           (SELECT o.branchcode
                              FROM sug_mai_birds_lifting_order o
                             WHERE o.erpindentid = TO_CHAR(w.schedule_no)
                               AND ROWNUM = 1))),
                       '^[^:]+'),
                   w.remarks = ?,
                   w.bird_stock_nos = NVL(?, w.bird_stock_nos),
                   w.feed_stock_bags = NVL(?, w.feed_stock_bags),
                   w.errorcount = 0,
                   w.abortcount = 0,
                   w.updated_date = SYSDATE
             WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + ScheduleIdSupport.WEIGHMENT_EXCLUDE_DELIVERY_SOURCE;

    private static final String SUBMISSION_HEADER_SQL =
            """
            SELECT w.trans_id,
                   w.status,
                   w.updated_date,
                   w.bird_type,
                   w.ordered_qty,
                   w.no_of_birds,
                   w.no_of_cages,
                   w.empty_wt,
                   w.gross_wt,
                   w.net_wt,
                   w.avg_wt,
                   w.latitude,
                   w.longitude,
                   w.vehicle_no,
                   w.scale_no,
                   w.wm_start_time,
                   w.wm_end_time,
                   w.vehicle_outtime,
                   w.bird_stock_nos,
                   w.feed_stock_bags,
                   w.ref_id,
                   w.remarks,
                   w.errorcount,
                   w.abortcount
              FROM sug_mai_birds_weighment w
             WHERE """
            + ScheduleIdSupport.WEIGHMENT_SCHEDULE_NO_EQ
            + ScheduleIdSupport.WEIGHMENT_EXCLUDE_DELIVERY_SOURCE
            + """
             ORDER BY w.updated_date DESC NULLS LAST
             FETCH FIRST 1 ROW ONLY
            """;

    private static final String DELIVERY_HEADER_SQL =
            """
            SELECT w.trans_id,
                   w.status,
                   w.updated_date,
                   w.bird_type,
                   w.ordered_qty,
                   w.no_of_birds,
                   w.no_of_cages,
                   w.empty_wt,
                   w.gross_wt,
                   w.net_wt,
                   w.avg_wt,
                   w.latitude,
                   w.longitude,
                   w.vehicle_no,
                   w.scale_no,
                   w.wm_start_time,
                   w.wm_end_time,
                   w.vehicle_outtime,
                   w.bird_stock_nos,
                   w.feed_stock_bags,
                   w.ref_id,
                   w.remarks,
                   w.errorcount,
                   w.abortcount
              FROM sug_mai_birds_weighment w
             WHERE (TO_CHAR(w.schedule_no) = TRIM(?)
                    OR TO_CHAR(w.schedule_no) = REGEXP_SUBSTR(TRIM(?), '^[^/]+'))
               AND TRIM(w.order_number) = TRIM(?)
               AND UPPER(TRIM(w.source)) = 'DELIVERY'
             ORDER BY w.trans_id DESC
             FETCH FIRST 1 ROW ONLY
            """;

    private static final String RETRY_SQL =
            """
            UPDATE sug_mai_birds_weighment w
               SET w.errorcount = 0,
                   w.abortcount = 0,
                   w.status = 'PENDING',
                   w.remarks = NVL(w.remarks, '') || ' RETRY:' || ?,
                   w.updated_date = SYSDATE
             WHERE TO_CHAR(w.trans_id) = TRIM(?)
                OR TRIM(w.manual_dc_no) = TRIM(?)
            """;

    private static final String CORRECTION_SQL =
            """
            UPDATE sug_mai_birds_weighment w
               SET w.remarks = ?,
                   w.updated_date = SYSDATE
             WHERE TO_CHAR(w.trans_id) = TRIM(?)
                OR TRIM(w.manual_dc_no) = TRIM(?)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final WeighmentDetailSqlClient weighmentDetailSqlClient;
    private final WeighmentHeaderSqlClient weighmentHeaderSqlClient;
    private final LiftingScheduleSqlClient liftingScheduleSqlClient;

    public TransactionSqlClient(
            JdbcTemplate jdbcTemplate,
            WeighmentDetailSqlClient weighmentDetailSqlClient,
            WeighmentHeaderSqlClient weighmentHeaderSqlClient,
            LiftingScheduleSqlClient liftingScheduleSqlClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.weighmentDetailSqlClient = weighmentDetailSqlClient;
        this.weighmentHeaderSqlClient = weighmentHeaderSqlClient;
        this.liftingScheduleSqlClient = liftingScheduleSqlClient;
    }

    public Optional<StoredTransaction> findByScheduleId(String scheduleId, String supervisorCode) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        List<StoredTransaction> rows = jdbcTemplate.query(
                FIND_BY_SCHEDULE_SQL,
                (rs, rowNum) ->
                        new StoredTransaction(
                                rs.getLong("trans_id"),
                                rs.getString("status"),
                                rs.getString("remarks"),
                                rs.getTimestamp("updated_date"),
                                rs.getString("manual_dc_no"),
                                rs.getString("schedule_no")),
                ScheduleIdSupport.erpIndentBind(normalizedScheduleId));
        return rows.stream().findFirst();
    }

    public boolean hasWeighmentDetailLines(String scheduleTransactionKey) {
        return weighmentDetailSqlClient.hasDetailLines(scheduleTransactionKey);
    }

    public Optional<SubmissionHeaderSnapshot> findSubmissionHeader(String scheduleId, String supervisorCode) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        List<SubmissionHeaderSnapshot> rows = jdbcTemplate.query(
                SUBMISSION_HEADER_SQL,
                (rs, rowNum) -> mapSubmissionHeader(rs),
                ScheduleIdSupport.erpIndentBind(normalizedScheduleId));
        return rows.stream().findFirst();
    }

    public Optional<SubmissionHeaderSnapshot> findDeliverySubmissionHeader(String scheduleId, String retailOrderNo) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        String orderNo = retailOrderNo == null ? "" : retailOrderNo.trim();
        List<SubmissionHeaderSnapshot> rows = jdbcTemplate.query(
                DELIVERY_HEADER_SQL,
                (rs, rowNum) -> mapSubmissionHeader(rs),
                normalizedScheduleId,
                normalizedScheduleId,
                orderNo);
        return rows.stream().findFirst();
    }

    private static SubmissionHeaderSnapshot mapSubmissionHeader(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SubmissionHeaderSnapshot(
                rs.getLong("trans_id"),
                rs.getString("status"),
                rs.getTimestamp("updated_date"),
                rs.getString("bird_type"),
                getDouble(rs, "ordered_qty"),
                getInteger(rs, "no_of_birds"),
                getInteger(rs, "no_of_cages"),
                getDouble(rs, "empty_wt"),
                getDouble(rs, "gross_wt"),
                getDouble(rs, "net_wt"),
                getDouble(rs, "avg_wt"),
                getDouble(rs, "latitude"),
                getDouble(rs, "longitude"),
                rs.getString("vehicle_no"),
                rs.getString("scale_no"),
                rs.getTimestamp("wm_start_time"),
                rs.getTimestamp("wm_end_time"),
                rs.getTimestamp("vehicle_outtime"),
                getInteger(rs, "bird_stock_nos"),
                getDouble(rs, "feed_stock_bags"),
                plainNumber(rs, "ref_id"),
                rs.getString("remarks"),
                getInteger(rs, "errorcount"),
                getInteger(rs, "abortcount"));
    }

    public static String formatInstantPublic(Timestamp timestamp) {
        return formatInstant(timestamp);
    }

    public static String normalizeStatusPublic(String status) {
        return normalizeStatus(status);
    }

    private static Double getDouble(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static String plainNumber(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        java.math.BigDecimal value = rs.getBigDecimal(column);
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private static Integer getInteger(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        java.math.BigDecimal bd = rs.getBigDecimal(column);
        if (bd == null || rs.wasNull()) {
            return null;
        }
        return bd.intValue();
    }

    public SubmitCompletedWeighmentResponse submitCompleted(
            String supervisorCode, SubmitCompletedWeighmentRequest request, String erpStatus) {

        SubmitCompletedWeighmentRequest.WeighmentTotals totals = request.getTotals();
        SubmitCompletedWeighmentRequest.FarmValidation farm = request.getFarmValidation();
        SubmitCompletedWeighmentRequest.CompletionInfo completion = request.getCompletion();
        SubmitCompletedWeighmentRequest.VehicleInfo vehicle = request.getVehicle();
        SubmitCompletedWeighmentRequest.ScaleInfo scale = request.getScale();

        Integer healthyBirdsCount = request.getHealthyBirdsCount();
        BigDecimal feedStockBags =
                request.getFeedStock() != null && request.getFeedStock().getAmount() != null
                        ? request.getFeedStock().getAmount()
                        : null;

        String normalizedScheduleId = ScheduleIdSupport.normalize(request.getScheduleId());
        Long scheduleNo = ScheduleIdSupport.erpIndentBind(normalizedScheduleId);
        String transactionKey = WeighmentSubmitKeys.transactionKey(normalizedScheduleId);
        String remarks = formatRemarks(normalizedScheduleId, request, completion);
        Timestamp wmStart = toTimestamp(completion == null ? null : completion.getWeighingStartTime());
        Timestamp wmEnd = toTimestamp(completion == null ? null : completion.getOutTime());
        Timestamp vehicleOut = wmEnd;
        long started = System.nanoTime();
        WeighmentHeaderSqlClient.OrderItemContext orderItem =
                weighmentHeaderSqlClient.findOrderItemContext(normalizedScheduleId);
        String birdType = weighmentHeaderSqlClient.resolveHeaderBirdType(orderItem, request.effectiveBirdType());
        Long itemId = weighmentHeaderSqlClient.resolveHeaderItemId(orderItem);

        int updated = jdbcTemplate.update(
                SUBMIT_UPDATE_SQL,
                totals.getTotalBirds(),
                totals.getTotalCagesOrBatches(),
                totals.getTotalTare(),
                totals.getTotalGross(),
                totals.getTotalNet(),
                totals.getOverallAverageBirdWeight(),
                farm.getCapturedLatitude(),
                farm.getCapturedLongitude(),
                vehicle == null ? null : vehicle.getRegistrationNumber(),
                vehicle == null ? null : vehicle.getDriverName(),
                scale == null ? null : scale.getDeviceId(),
                birdType,
                request.getPlannedQuantity(),
                wmStart,
                wmEnd,
                vehicleOut,
                supervisorCode,
                itemId,
                remarks,
                healthyBirdsCount,
                feedStockBags,
                scheduleNo);

        if (updated == 0) {
            weighmentHeaderSqlClient.ensureHeaderForSchedule(normalizedScheduleId, supervisorCode);
            updated = jdbcTemplate.update(
                    SUBMIT_UPDATE_SQL,
                    totals.getTotalBirds(),
                    totals.getTotalCagesOrBatches(),
                    totals.getTotalTare(),
                    totals.getTotalGross(),
                    totals.getTotalNet(),
                    totals.getOverallAverageBirdWeight(),
                    farm.getCapturedLatitude(),
                    farm.getCapturedLongitude(),
                    vehicle == null ? null : vehicle.getRegistrationNumber(),
                    vehicle == null ? null : vehicle.getDriverName(),
                    scale == null ? null : scale.getDeviceId(),
                    birdType,
                    request.getPlannedQuantity(),
                    wmStart,
                    wmEnd,
                    vehicleOut,
                    supervisorCode,
                    itemId,
                    remarks,
                    healthyBirdsCount,
                    feedStockBags,
                    scheduleNo);
        }

        if (updated == 0) {
            throw new ResourceNotFoundException(
                    "Weighment header not found for schedule "
                            + request.getScheduleId()
                            + ". Complete download/start flow before submitting.");
        }
        weighmentHeaderSqlClient.assignRefIdIfMissing(normalizedScheduleId);

        long transId = weighmentDetailSqlClient
                .resolveTransId(request.getScheduleId(), supervisorCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Weighment header trans_id not found for schedule " + request.getScheduleId()));

        String businessModule = weighmentDetailSqlClient.resolveBusinessModule(
                request.getScheduleId(), request.effectiveSaleType(), request.effectiveBirdType());
        weighmentDetailSqlClient.insertWeighmentDetails(
                supervisorCode,
                request.getScheduleId(),
                transId,
                businessModule,
                transactionKey,
                request);

        liftingScheduleSqlClient.markLiftingCompletedAfterWeighment(
                supervisorCode, normalizedScheduleId, businessModule);
        if (vehicle != null) {
            liftingScheduleSqlClient.applyLiftingVehicleNumber(
                    supervisorCode, normalizedScheduleId, vehicle.getRegistrationNumber());
        }

        StoredTransaction stored = findByScheduleId(normalizedScheduleId, supervisorCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Weighment transaction not found after submit for schedule " + normalizedScheduleId));
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
        if (elapsedMs > 1_000L) {
            log.warn("weighment complete submit schedule={} took {} ms", normalizedScheduleId, elapsedMs);
        } else {
            log.info("weighment complete submit schedule={} took {} ms", normalizedScheduleId, elapsedMs);
        }
        return toSubmitResponse(stored, normalizedScheduleId);
    }

    public TransactionAcknowledgementResponse getAcknowledgement(String transactionId) {
        try {
            return jdbcTemplate.queryForObject(
                    ACKNOWLEDGEMENT_SQL, (rs, rowNum) -> mapAcknowledgement(rs), transactionId, transactionId);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResourceNotFoundException("Transaction", transactionId);
        }
    }

    public void retryTransaction(String transactionId, TransactionRetryRequest request) {
        String reason = request.getRetryReason() == null ? "MANUAL_RETRY" : request.getRetryReason();
        int updated = jdbcTemplate.update(RETRY_SQL, reason, transactionId, transactionId);
        if (updated == 0) {
            throw new ResourceNotFoundException("Transaction", transactionId);
        }
    }

    public void submitCorrection(String transactionId, TransactionCorrectionRequest request) {
        String remarks = request.getCorrections() == null
                ? request.getReason()
                : request.getCorrections().getRemarks();
        int updated = jdbcTemplate.update(CORRECTION_SQL, remarks, transactionId, transactionId);
        if (updated == 0) {
            throw new ResourceNotFoundException("Transaction", transactionId);
        }
    }

    static String formatRemarks(
            String scheduleId, SubmitCompletedWeighmentRequest request, SubmitCompletedWeighmentRequest.CompletionInfo completion) {
        String userRemarks =
                completion == null || completion.getRemarks() == null ? "" : completion.getRemarks().trim();
        String saleType = request.effectiveSaleType() == null ? "" : request.effectiveSaleType();
        String birdType = request.effectiveBirdType() == null ? "" : request.effectiveBirdType();
        String prefix = "SUBMIT:" + scheduleId + "|saleType=" + saleType + "|birdType=" + birdType + "|";
        String combined = prefix + userRemarks;
        return combined.length() <= 4000 ? combined : combined.substring(0, 4000);
    }

    static String formatInstant(Timestamp timestamp) {
        if (timestamp == null) {
            return Instant.now().atOffset(ZoneOffset.UTC).format(ISO_INSTANT);
        }
        return timestamp.toInstant().atOffset(ZoneOffset.UTC).format(ISO_INSTANT);
    }

    private SubmitCompletedWeighmentResponse toSubmitResponse(StoredTransaction stored, String scheduleId) {
        return receivedWeighmentResponse(scheduleId, stored.updatedDate());
    }

    private TransactionAcknowledgementResponse mapAcknowledgement(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        long transId = rs.getLong("trans_id");
        String manualDcNo = rs.getString("manual_dc_no");
        return TransactionAcknowledgementResponse.builder()
                .success(true)
                .transactionId(String.valueOf(transId))
                .status(normalizeStatus(rs.getString("status")))
                .erpTransactionReference(manualDcNo != null ? manualDcNo : "ERP-LIFT-" + transId)
                .message(rs.getString("remarks"))
                .acknowledgedAt(formatInstant(rs.getTimestamp("updated_date")))
                .build();
    }

    private static SubmitCompletedWeighmentResponse receivedWeighmentResponse(
            String scheduleId, Timestamp updatedDate) {
        return SubmitCompletedWeighmentResponse.builder()
                .success(true)
                .message("Weighment received")
                .scheduleId(scheduleId)
                .status(RECEIVED_STATUS)
                .receivedAt(formatInstant(updatedDate))
                .build();
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return "PENDING";
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    public record StoredTransaction(
            long transId,
            String status,
            String remarks,
            Timestamp updatedDate,
            String manualDcNo,
            String scheduleNo) {

        public SubmitCompletedWeighmentResponse toResponse(String scheduleId) {
            return receivedWeighmentResponse(scheduleId, updatedDate);
        }
    }

    public record SubmissionHeaderSnapshot(
            long transId,
            String status,
            Timestamp updatedDate,
            String birdType,
            Double orderedQty,
            Integer noOfBirds,
            Integer noOfCages,
            Double emptyWt,
            Double grossWt,
            Double netWt,
            Double avgWt,
            Double latitude,
            Double longitude,
            String vehicleNo,
            String scaleNo,
            Timestamp wmStartTime,
            Timestamp wmEndTime,
            Timestamp vehicleOuttime,
            Integer birdStockNos,
            Double feedStockBags,
            String refId,
            String remarks,
            Integer errorCount,
            Integer abortCount) {}
}
