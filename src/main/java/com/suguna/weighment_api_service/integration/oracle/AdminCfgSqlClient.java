package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * One query for {@code SUG_MAI_ADMIN_CFG}: branch value when not null, otherwise region, otherwise
 * company. Tolerance type/limit stay on the same row. Scale connection type and protocol stay on
 * the same row. A missing table or row leaves the schedule response unchanged.
 */
@Component
public class AdminCfgSqlClient {

    private static final Logger log = LoggerFactory.getLogger(AdminCfgSqlClient.class);

    static final String EFFECTIVE_SQL = effectiveSql(false, false);
    static final String EFFECTIVE_SQL_WITH_SPLIT = effectiveSql(true, false);
    static final String EFFECTIVE_SQL_WITH_SPLIT_AND_VEH = effectiveSql(true, true);

    private final JdbcTemplate jdbcTemplate;

    public AdminCfgSqlClient(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<ScheduleAdminConfigDto> findEffective(String application, String branchId) {
        Long branch = parseBranchId(branchId);
        if (application == null || application.isBlank() || branch == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(
                    queryEffective(EFFECTIVE_SQL_WITH_SPLIT_AND_VEH, branch, branchId, application, true, true));
        } catch (DataAccessException vehEx) {
            log.warn(
                    "Vehicle photo admin config lookup failed for branch {}, falling back to split columns: {}",
                    branchId,
                    vehEx.getMessage());
            try {
                return Optional.ofNullable(
                        queryEffective(EFFECTIVE_SQL_WITH_SPLIT, branch, branchId, application, true, false));
            } catch (DataAccessException splitEx) {
                log.warn(
                        "Split admin config lookup failed for branch {}, falling back to legacy columns: {}",
                        branchId,
                        splitEx.getMessage());
                try {
                    return Optional.ofNullable(
                            queryEffective(EFFECTIVE_SQL, branch, branchId, application, false, false));
                } catch (DataAccessException ex) {
                    log.warn("Admin config lookup skipped for branch {}: {}", branchId, ex.getMessage());
                    return Optional.empty();
                }
            }
        }
    }

    private ScheduleAdminConfigDto queryEffective(
            String sql,
            Long branch,
            String branchId,
            String application,
            boolean splitColumns,
            boolean vehiclePhotoColumn) {
        return jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> map(rs, splitColumns, vehiclePhotoColumn),
                branch,
                branchId.trim(),
                application.trim());
    }

    private static ScheduleAdminConfigDto map(ResultSet rs, boolean splitColumns, boolean vehiclePhotoColumn)
            throws SQLException {
        if (rs.getInt("cfg_rows") == 0) {
            return null;
        }
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setGpsVarianceLimit(rs.getBigDecimal("gps_variance_limit"));
        config.setWeightToleranceType(rs.getString("weight_tolerance_type"));
        config.setWeightToleranceLimit(rs.getBigDecimal("weight_tolerance_limit"));
        config.setBirdCountTolerance(longOrNull(rs, "bird_count_tolerance"));
        config.setCrateTareTolerance(rs.getBigDecimal("crate_tare_tolerance"));
        config.setEnforceToleranceApproval(yn(rs.getString("enforce_tolerance_approval")));
        config.setGpsMandatory(yn(rs.getString("gps_mandatory")));
        config.setOtpEnabled(yn(rs.getString("otp_enabled")));
        config.setOperatingStyle(rs.getString("operating_style"));
        config.setDefaultUnit(rs.getString("default_unit"));
        config.setAllowLameBirds(yn(rs.getString("allow_lame_birds")));
        config.setAllowManualWeighment(yn(rs.getString("allow_manual_weighment")));
        config.setLockAvgWeight(yn(rs.getString("lock_avg_weight")));
        config.setScaleIntegrationEnabled(yn(rs.getString("scale_integration_enabled")));
        config.setScaleConnectionType(rs.getString("scale_connection_type"));
        config.setScaleProtocol(rs.getString("scale_protocol"));
        config.setAutoCaptureStableWeight(yn(rs.getString("auto_capture_stable_weight")));
        config.setMinWeightThreshold(rs.getBigDecimal("min_weight_threshold"));
        config.setDcSigningRequired(yn(rs.getString("dc_signing_required")));
        config.setDcPrintingStyle(rs.getString("dc_printing_style"));
        config.setManualScheduling(yn(rs.getString("manual_scheduling")));
        config.setScheduleLimitingHours(intOrNull(rs, "schedule_limiting_hours"));
        if (splitColumns) {
            config.setFarmerOtpEnabled(yn(rs.getString("farmer_otp")));
            config.setTraderOtpEnabled(yn(rs.getString("trader_otp")));
            config.setCustomerOtpEnabled(yn(rs.getString("cust_otp")));
            config.setGeolocationCaptureRequired(yn(rs.getString("geo_capture")));
            if (vehiclePhotoColumn) {
                config.setVehiclePhotoRequired(yn(rs.getString("veh_photo")));
            }
            config.setFarmPhotoRequired(yn(rs.getString("farm_photo")));
            config.setShopPhotoRequired(yn(rs.getString("shop_photo")));
            config.setFarmerSignatureRequired(yn(rs.getString("farmer_sign")));
            config.setLiftingSupervisorSignatureRequired(yn(rs.getString("lift_sup_sign")));
            config.setTraderSignatureRequired(yn(rs.getString("trader_sign")));
            config.setCustomerSignatureRequired(yn(rs.getString("cust_sign")));
            config.setDeliverySupervisorSignatureRequired(yn(rs.getString("dlv_sup_sign")));
            config.setFarmStockCaptureRequired(yn(rs.getString("farm_stock")));
            config.setShopStockCaptureRequired(yn(rs.getString("shop_stock")));
            config.setToleranceCaptureRequired(yn(rs.getString("tol_capture")));
        }
        return config;
    }

    static Boolean yn(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return "Y".equalsIgnoreCase(value.trim());
    }

    private static Long longOrNull(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value == null ? null : value.longValue();
    }

    private static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value == null ? null : value.intValue();
    }

    private static Long parseBranchId(String branchId) {
        if (branchId == null || branchId.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(branchId.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String effectiveSql(boolean splitColumns, boolean vehiclePhotoColumn) {
        String splitSelect = splitColumns
                ? ",\n"
                        + nvlColumn("farmer_otp")
                        + ",\n"
                        + nvlColumn("trader_otp")
                        + ",\n"
                        + nvlColumn("cust_otp")
                        + ",\n"
                        + nvlColumn("geo_capture")
                        + ",\n"
                        + (vehiclePhotoColumn ? nvlColumn("veh_photo") + ",\n" : "")
                        + nvlColumn("farm_photo")
                        + ",\n"
                        + nvlColumn("shop_photo")
                        + ",\n"
                        + nvlColumn("farmer_sign")
                        + ",\n"
                        + nvlColumn("lift_sup_sign")
                        + ",\n"
                        + nvlColumn("trader_sign")
                        + ",\n"
                        + nvlColumn("cust_sign")
                        + ",\n"
                        + nvlColumn("dlv_sup_sign")
                        + ",\n"
                        + nvlColumn("farm_stock")
                        + ",\n"
                        + nvlColumn("shop_stock")
                        + ",\n"
                        + nvlColumn("tol_capture")
                : "";
        return """
            WITH scope AS (
              SELECT ? AS branch_id,
                     (SELECT region_id
                        FROM (
                          SELECT org.region_id
                            FROM sug_organization_mv org
                           WHERE TO_CHAR(org.branch_id) = TRIM(?)
                             AND org.region_id IS NOT NULL
                        )
                       WHERE ROWNUM = 1) AS region_id
                FROM dual
            )
            SELECT COUNT(c.id) AS cfg_rows,
            """
                + nvlColumn("gps_variance_limit")
                + ",\n"
                + pairColumn("c.weight_tolerance_limit", "c.weight_tolerance_type", "weight_tolerance_type")
                + ",\n"
                + pairColumn("c.weight_tolerance_limit", "c.weight_tolerance_limit", "weight_tolerance_limit")
                + ",\n"
                + nvlColumn("bird_count_tolerance")
                + ",\n"
                + nvlColumn("crate_tare_tolerance")
                + ",\n"
                + nvlColumn("enforce_tolerance_approval")
                + ",\n"
                + nvlColumn("gps_mandatory")
                + ",\n"
                + nvlColumn("otp_enabled")
                + ",\n"
                + nvlColumn("operating_style")
                + ",\n"
                + nvlColumn("default_unit")
                + ",\n"
                + nvlColumn("allow_lame_birds")
                + ",\n"
                + nvlColumn("allow_manual_weighment")
                + ",\n"
                + nvlColumn("lock_avg_weight")
                + ",\n"
                + nvlColumn("scale_integration_enabled")
                + ",\n"
                + pairColumn(
                        "NVL(c.scale_connection_type, c.scale_protocol)",
                        "c.scale_connection_type",
                        "scale_connection_type")
                + ",\n"
                + pairColumn(
                        "NVL(c.scale_connection_type, c.scale_protocol)",
                        "c.scale_protocol",
                        "scale_protocol")
                + ",\n"
                + nvlColumn("auto_capture_stable_weight")
                + ",\n"
                + nvlColumn("min_weight_threshold")
                + ",\n"
                + nvlColumn("dc_signing_required")
                + ",\n"
                + nvlColumn("dc_printing_style")
                + ",\n"
                + nvlColumn("manual_scheduling")
                + ",\n"
                + nvlColumn("schedule_limiting_hours")
                + splitSelect
                + """
              FROM scope s
              LEFT JOIN sug_mai_admin_cfg c
                ON c.application = ?
               AND TRIM(c.active) = 'Y'
               AND (
                    c.branch_id = s.branch_id
                 OR (s.region_id IS NOT NULL AND c.region_id = s.region_id AND c.branch_id IS NULL)
                 OR (c.region_id IS NULL AND c.branch_id IS NULL)
               )
             GROUP BY s.branch_id, s.region_id
            """;
    }

    private static String nvlColumn(String column) {
        return """
                   NVL(MAX(CASE WHEN c.branch_id = s.branch_id THEN c.%s END),
                       NVL(MAX(CASE WHEN c.branch_id IS NULL AND c.region_id = s.region_id THEN c.%s END),
                           MAX(CASE WHEN c.region_id IS NULL AND c.branch_id IS NULL THEN c.%s END))) AS %s"""
                .formatted(column, column, column, column);
    }

    /** First level whose {@code presentExpr} is not null supplies {@code valueExpr}. Expressions include the {@code c.} alias. */
    private static String pairColumn(String presentExpr, String valueExpr, String alias) {
        return """
                   CASE
                     WHEN MAX(CASE WHEN c.branch_id = s.branch_id THEN %s END) IS NOT NULL
                       THEN MAX(CASE WHEN c.branch_id = s.branch_id THEN %s END)
                     WHEN MAX(CASE WHEN c.branch_id IS NULL AND c.region_id = s.region_id THEN %s END) IS NOT NULL
                       THEN MAX(CASE WHEN c.branch_id IS NULL AND c.region_id = s.region_id THEN %s END)
                     ELSE MAX(CASE WHEN c.region_id IS NULL AND c.branch_id IS NULL THEN %s END)
                   END AS %s"""
                .formatted(presentExpr, valueExpr, presentExpr, valueExpr, valueExpr, alias);
    }
}
