package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import org.junit.jupiter.api.Test;

class ScheduleDetailSqlShapeTest {

    @Test
    void liftingIndentMatchDoesNotWrapTheColumn() {
        String sql = ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("O.ERPINDENTID = TRIM(?)"));
        assertFalse(sql.contains("TO_CHAR(O.ERPINDENTID)"));
    }

    @Test
    void itemLookupUsesSegmentEqualityAndOrgRange() {
        String byOrg = ItemGstSqlClient.RESOLVE_BY_ORGANIZATION_SQL.replaceAll("\\s+", " ").toUpperCase();
        String prefix = ItemGstSqlClient.RESOLVE_BR_PREFIX_BY_ORG_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(byOrg.contains("A.SEGMENT1 = ?"));
        assertTrue(byOrg.contains("A.ORGANIZATION_ID = ?"));
        assertFalse(byOrg.contains("TRIM(A.SEGMENT1)"));
        assertTrue(prefix.contains("A.ORGANIZATION_ID = ?"));
        assertTrue(prefix.contains("A.SEGMENT1 LIKE 'BR%'"));
        assertFalse(prefix.contains("TRIM("));
    }
}
