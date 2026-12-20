package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WeighmentHeaderSqlTest {

    @Test
    void liftingHeaderInsertUsesBreederBirdTypeAndKeepsOrdertypeOtherwise() {
        String sql = WeighmentHeaderSqlClient.INSERT_HEADER_FROM_ORDER_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("O.BIRD_TYPE"));
        assertTrue(sql.contains("UPPER(TRIM(NVL(O.SOURCE, 'X'))) = 'BREEDER'"));
        assertTrue(sql.contains("NVL(NULLIF(TRIM(O.ORDERTYPE), ''), 'BROILER')"));
        assertTrue(sql.contains("ITEM_ID"));
        assertFalse(sql.contains("26001"));
    }

    @Test
    void orderItemLookupReadsBirdTypeAndItemId() {
        String sql = WeighmentHeaderSqlClient.FIND_ORDER_ITEM_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("O.SOURCE"));
        assertTrue(sql.contains("O.BIRD_TYPE"));
        assertTrue(sql.contains("O.ITEM_ID"));
        assertTrue(sql.contains("SUG_MAI_BIRDS_LIFTING_ORDER"));
    }

    @Test
    void deliveryHeaderInsertStillBindsConfiguredItemId() {
        String sql = WeighmentHeaderSqlClient.INSERT_COMPLETED_DELIVERY_HEADER_SQL.replaceAll("\\s+", " ").toUpperCase();
        assertTrue(sql.contains("ITEM_ID"));
        assertTrue(sql.contains("NVL(NULLIF(TRIM(O.ORDERTYPE), ''), 'BROILER')"));
        assertFalse(sql.contains("O.BIRD_TYPE"));
    }
}
