package com.suguna.weighment_api_service.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.suguna.weighment_api_service.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

class WeighmentItemIdSupportTest {

    @Test
    void retailAndBroilerCopyLiftingItemIdThenDefault() {
        assertEquals(25986L, WeighmentItemIdSupport.resolveItemId("RETAIL", "BROILER", 25986L, 26001L));
        assertEquals(26001L, WeighmentItemIdSupport.resolveItemId("MOBILE", "BROILER", null, 26001L));
        assertEquals(26001L, WeighmentItemIdSupport.resolveItemId("WHOLESALE", "BROILER", 0L, 26001L));
        assertEquals("BROILER", WeighmentItemIdSupport.resolveBirdType("RETAIL", "PSCULLM", "BROILER"));
    }

    @Test
    void breederUsesOrderItemIdWhenPresent() {
        assertEquals(25986L, WeighmentItemIdSupport.resolveItemId("BREEDER", "PSCULLM", 25986L, 26001L));
        assertEquals(26075L, WeighmentItemIdSupport.resolveItemId("breeder", "PSCULLF", 26075L, 26001L));
        assertEquals("PSCULLM", WeighmentItemIdSupport.resolveBirdType("BREEDER", " PSCULLM ", "BROILER"));
    }

    @Test
    void breederFallsBackWhenItemIdEmpty() {
        assertEquals(25986L, WeighmentItemIdSupport.resolveItemId("BREEDER", "PSCULLM", null, 26001L));
        assertEquals(26075L, WeighmentItemIdSupport.resolveItemId("BREEDER", "pscullf", 0L, 26001L));
    }

    @Test
    void breederFailsWhenItemIdAndBirdTypeCannotResolve() {
        assertThrows(
                BusinessValidationException.class,
                () -> WeighmentItemIdSupport.resolveItemId("BREEDER", "BREEDER", null, 26001L));
        assertThrows(
                BusinessValidationException.class,
                () -> WeighmentItemIdSupport.resolveBirdType("BREEDER", "  ", "PSCULLM"));
    }
}
