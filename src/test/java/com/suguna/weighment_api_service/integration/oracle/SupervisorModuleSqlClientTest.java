package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SupervisorModuleSqlClientTest {

    @Test
    void activeModuleLookupJoinsMasterAndFiltersAppLedgerAndFlags() {
        String sql = SupervisorModuleSqlClient.FIND_ACTIVE_MODULES_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("SUG_MAI_APP_SUPERVISOR_MODULE"));
        assertTrue(sql.contains("SUG_MAI_APP_MODULE_MASTER"));
        assertTrue(sql.contains("S.SUPERVISOR_CODE"));
        assertTrue(sql.contains("S.LEDGER_ID"));
        assertTrue(sql.contains("M.APP_CODE"));
        assertTrue(sql.contains("S.ACTIVE_FLAG"));
        assertTrue(sql.contains("M.ACTIVE_FLAG"));
        assertTrue(sql.contains("M.MODULE_CODE"));
        assertTrue(sql.contains("M.DISPLAY_ORDER"));
    }
}
