package com.suguna.weighment_api_service.offline.controller;

import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.sync.GenericOracleToPostgresTransfer;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@ConditionalOnOfflineEnabled
@RequestMapping("/api/offline/transfer")
@RequiredArgsConstructor
@Tag(name = "Offline Data Transfer", description = "One-time Oracle to PostgreSQL table transfer APIs")
public class OfflineDataTransferController {

    private final GenericOracleToPostgresTransfer transferService;

    @PostMapping("/{tableKey}")
    public ResponseEntity<ApiResponse<Integer>> transferTable(@PathVariable String tableKey) {
        int count = switch (tableKey.toLowerCase()) {

            case "branches", "organization" -> transferService.transferTable(
                    """
                    SELECT BRANCH_ID, BRANCH_CODE, BRANCH_NAME, BRANCH_SHORT_NAME,
                           ZONE_NAME, REGION_ID, REGION_CODE, REGION, STATE_NAME,
                           LOCATION_NAME, DISABLE_DATE, PROCESS_ENABLED_FLAG, DIVISION_NAME
                    FROM SUG_ORGANIZATION_MV
                    """,
                    "tbl_organization",
                    List.of(
                            "branch_id", "branch_code", "branch_name", "branch_short_name",
                            "zone_name", "region_id", "region_code", "region", "state_name",
                            "location_name", "disable_date", "process_enabled_flag", "division_name"
                    ),
                    true
            );

            case "menus" -> transferService.transferTable(
                    "SELECT ID, APPLICATION, MENU_NAME, MENU_PATH, PARENT_ID, MENU_TYPE, MENU_FOR, SEQ, STATUS FROM SUG_MAI_MENU",
                    "tbl_menus",
                    List.of("id", "application", "menu_name", "menu_path", "parent_id", "menu_type", "menu_for", "seq", "status"),
                    true
            );

            case "supervisors" -> transferService.transferTable(
                    """
                    SELECT EMP_CODE, EMP_NAME, EMP_ID,
                           NVL(ORGANIZATION_ID, 0) AS ORGANIZATION_ID,
                           NVL(DEVICE_ID, 0) AS DEVICE_ID,
                           DEVICE_INFO, CONTACT_NUMBER, ANDROIDID, LINE_ID, STATUS, APPLICATION,
                           0 AS CREATED_BY,
                           SYSDATE AS CREATION_DATE,
                           NVL(LEDGER_ID, 0) AS LEDGER_ID
                    FROM SUG_MAI_DEVICEDATA
                    WHERE UPPER(APPLICATION) = 'BRO-WEIGHMENT'
                    """,
                    "tbl_device_data",
                    List.of(
                            "emp_code", "emp_name", "emp_id", "organization_id", "device_id",
                            "device_info", "contact_number", "androidid", "line_id", "status", "application",
                            "created_by", "creation_date", "ledger_id"
                    ),
                    true
            );

            case "config", "configuration" -> transferService.transferTable(
                    """
                    SELECT ID, APPLICATION, SOURCE, REGION_ID, BRANCH_ID, OPERATING_STYLE,
                           DEFAULT_UNIT, ALLOW_LAME_BIRDS, ALLOW_MANUAL_WEIGHMENT, LOCK_AVG_WEIGHT,
                           SCALE_INTEGRATION_ENABLED, SCALE_CONNECTION_TYPE, SCALE_PROTOCOL,
                           AUTO_CAPTURE_STABLE_WEIGHT, MIN_WEIGHT_THRESHOLD, WEIGHT_TOLERANCE_TYPE,
                           WEIGHT_TOLERANCE_LIMIT, BIRD_COUNT_TOLERANCE, CRATE_TARE_TOLERANCE,
                           ENFORCE_TOLERANCE_APPROVAL, DC_SIGNING_REQUIRED, OTP_ENABLED,
                           FARMER_OTP, TRADER_OTP, CUST_OTP, GEO_CAPTURE, VEH_PHOTO, FARM_PHOTO, SHOP_PHOTO,
                           FARMER_SIGN, LIFT_SUP_SIGN, TRADER_SIGN, CUST_SIGN, DLV_SUP_SIGN,
                           FARM_STOCK, SHOP_STOCK, TOL_CAPTURE,
                           DC_PRINTING_STYLE, NXINFO_PASSWORD_HASH, SALES_HEAD_PWD_HASH,
                           GPS_MANDATORY, GPS_VARIANCE_LIMIT, MANUAL_SCHEDULING,
                           SCHEDULE_LIMITING_HOURS, ACTIVE, REMARKS, CREATED_AT,
                           UPDATED_AT, CREATED_BY, UPDATED_BY
                    FROM SUG_MAI_ADMIN_CFG
                    """,
                    "tbl_admin_cfg",
                    List.of(
                            "id", "application", "source", "region_id", "branch_id", "operating_style",
                            "default_unit", "allow_lame_birds", "allow_manual_weighment", "lock_avg_weight",
                            "scale_integration_enabled", "scale_connection_type", "scale_protocol",
                            "auto_capture_stable_weight", "min_weight_threshold", "weight_tolerance_type",
                            "weight_tolerance_limit", "bird_count_tolerance", "crate_tare_tolerance",
                            "enforce_tolerance_approval", "dc_signing_required", "otp_enabled",
                            "farmer_otp", "trader_otp", "cust_otp", "geo_capture", "veh_photo", "farm_photo", "shop_photo",
                            "farmer_sign", "lift_sup_sign", "trader_sign", "cust_sign", "dlv_sup_sign",
                            "farm_stock", "shop_stock", "tol_capture",
                            "dc_printing_style", "nxinfo_password_hash", "sales_head_pwd_hash",
                            "gps_mandatory", "gps_variance_limit", "manual_scheduling",
                            "schedule_limiting_hours", "active", "remarks", "created_at",
                            "updated_at", "created_by", "updated_by"
                    ),
                    true
            );

            case "users" -> transferService.transferTable(
                    """
                    SELECT ID, USER_ID, USER_NAME, PASS_WORD, NAME, MOBILE, EMAIL,
                           ORG_ID, USER_TYPE, APPLICATION, STATUS,
                           LAST_LOGIN_AT, CREATED_AT, UPDATED_AT, CREATED_BY,
                           UPDATED_BY, PASSWORD_CHANGED_AT, PASSWORD_EXPIRY_DAYS, ROLE_ID
                    FROM SUG.SUG_MAI_USER
                    """,
                    "tbl_users",
                    List.of(
                            "id", "user_id", "user_name", "pass_word", "name", "mobile", "email",
                            "org_id", "user_type", "application", "status",
                            "last_login_at", "created_at", "updated_at", "created_by",
                            "updated_by", "password_changed_at", "password_expiry_days", "role_id"
                    ),
                    true
            );

            case "roles" -> transferService.transferTable(
                    """
                    SELECT ID, APPLICATION, ROLE_NAME, ROLE_DESC, CREATED_AT, UPDATED_AT,
                           CREATED_BY, UPDATED_BY, STATUS, ROLE_FOR
                    FROM SUG.SUG_MAI_ROLE
                    """,
                    "tbl_roles",
                    List.of(
                            "id", "application", "role_name", "role_desc", "created_at", "updated_at",
                            "created_by", "updated_by", "status", "role_for"
                    ),
                    true
            );

            case "role-menus" -> transferService.transferTable(
                    """
                    SELECT ID, ROLE_ID, MENU_ID, CAN_READ, CAN_WRITE, CAN_UPDATE,
                           CAN_DELETE, STATUS, CREATED_AT, UPDATED_AT
                    FROM SUG.SUG_MAI_ROLE_MENU_ACCESS
                    WHERE ID IS NOT NULL
                    """,
                    "tbl_role_menu_mapping",
                    List.of(
                            "id", "role_id", "menu_id", "can_read", "can_write", "can_update",
                            "can_delete", "status", "created_at", "updated_at"
                    ),
                    true
            );

            case "user-branches" -> transferService.transferTable(
                    """
                    SELECT ID, USER_ID, BRANCH_ID, STATUS, CREATED_AT, CREATED_BY,
                           UPDATED_AT, UPDATED_BY
                    FROM SUG.SUG_MAI_USER_BRANCH_MAP
                    WHERE ID IS NOT NULL AND USER_ID IS NOT NULL AND BRANCH_ID IS NOT NULL
                    """,
                    "tbl_user_branch_mapping",
                    List.of(
                            "id", "user_id", "branch_id", "status", "created_at", "created_by",
                            "updated_at", "updated_by"
                    ),
                    true
            );

            case "modules", "module-master" -> transferService.transferTable(
                    """
                    SELECT MODULE_ID, MODULE_CODE, MODULE_NAME, DISPLAY_ORDER, APP_CODE, ACTIVE_FLAG
                    FROM SUG_MAI_APP_MODULE_MASTER
                    """,
                    "tbl_app_module_master",
                    List.of("module_id", "module_code", "module_name", "display_order", "app_code", "active_flag"),
                    true
            );

            case "supervisor-modules" -> transferService.transferTable(
                    """
                    SELECT SUPERVISOR_CODE, MODULE_ID, LEDGER_ID, ACTIVE_FLAG,
                           CREATED_DATE, UPDATED_DATE, CREATED_BY, UPDATED_BY
                    FROM SUG_MAI_APP_SUPERVISOR_MODULE
                    """,
                    "tbl_app_supervisor_module",
                    List.of(
                            "supervisor_code", "module_id", "ledger_id", "active_flag",
                            "created_date", "updated_date", "created_by", "updated_by"
                    ),
                    true
            );

            default -> throw new IllegalArgumentException("Unknown table key: " + tableKey);
        };

        return Response.success("Transferred " + count + " records", count);
    }
}
