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
    }

    @Test
    void ynTreatsOnlyYAsTrue() {
        assertEquals(Boolean.TRUE, AdminCfgSqlClient.yn("Y"));
        assertEquals(Boolean.FALSE, AdminCfgSqlClient.yn("N"));
        assertNull(AdminCfgSqlClient.yn(" "));
        assertNull(AdminCfgSqlClient.yn(null));
    }
}
