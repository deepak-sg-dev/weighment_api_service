package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AdminCfgSqlClientTest {

    @Test
    void effectiveSqlUsesBranchThenRegionThenCompany() {
        String sql = AdminCfgSqlClient.EFFECTIVE_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("NVL(MAX(CASE WHEN C.BRANCH_ID = S.BRANCH_ID THEN C.GPS_VARIANCE_LIMIT END)"));
        assertTrue(sql.contains("C.BRANCH_ID IS NULL AND C.REGION_ID = S.REGION_ID"));
        assertTrue(sql.contains("C.REGION_ID IS NULL AND C.BRANCH_ID IS NULL"));
        assertTrue(sql.contains("WEIGHT_TOLERANCE_LIMIT"));
        assertFalse(sql.contains("PASSWORD"));
        assertFalse(sql.contains("FARMER_OTP"));
    }

    @Test
    void splitSqlReadsNewWorkflowColumns() {
        String sql = AdminCfgSqlClient.EFFECTIVE_SQL_WITH_SPLIT.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("C.FARMER_OTP"));
        assertTrue(sql.contains("C.TRADER_OTP"));
        assertTrue(sql.contains("C.CUST_OTP"));
        assertTrue(sql.contains("C.GEO_CAPTURE"));
        assertTrue(sql.contains("C.FARM_PHOTO"));
        assertFalse(sql.contains("C.VEH_PHOTO"));
        assertTrue(sql.contains("C.SHOP_PHOTO"));
        assertTrue(sql.contains("C.FARMER_SIGN"));
        assertTrue(sql.contains("C.LIFT_SUP_SIGN"));
        assertTrue(sql.contains("C.TRADER_SIGN"));
        assertTrue(sql.contains("C.CUST_SIGN"));
        assertTrue(sql.contains("C.DLV_SUP_SIGN"));
        assertTrue(sql.contains("C.FARM_STOCK"));
        assertTrue(sql.contains("C.SHOP_STOCK"));
        assertTrue(sql.contains("C.TOL_CAPTURE"));
    }

    @Test
    void splitSqlWithVehiclePhotoReadsVehPhoto() {
        String sql = AdminCfgSqlClient.EFFECTIVE_SQL_WITH_SPLIT_AND_VEH.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("C.VEH_PHOTO"));
        assertTrue(sql.contains("C.FARM_PHOTO"));
    }

    @Test
    void ynTreatsOnlyYAsTrue() {
        assertEquals(Boolean.TRUE, AdminCfgSqlClient.yn("Y"));
        assertEquals(Boolean.FALSE, AdminCfgSqlClient.yn("N"));
        assertNull(AdminCfgSqlClient.yn(" "));
        assertNull(AdminCfgSqlClient.yn(null));
    }
}
