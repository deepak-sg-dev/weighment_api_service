package com.suguna.weighment_api_service.dto.weighment.schedule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.modules.AppModuleCodes;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ScheduleListFilterTest {

    @Test
    void omittedNewParamsKeepsLegacyFilter() {
        ScheduleListFilter filter = ScheduleListFilter.fromQuery(2, "4747161");
        assertTrue(filter.restrictsScheduleIds());
        assertEquals("4747161", filter.scheduleIds().iterator().next());
        assertFalse(filter.hasDateRange());
        assertEquals(null, filter.scheduleType());
    }

    @Test
    void scheduleNoOverridesScheduleIds() {
        ScheduleListFilter filter = ScheduleListFilter.fromQuery(
                null, "111,222", null, "4747161", null, null, null, null, null, null, null);
        assertEquals(1, filter.scheduleIds().size());
        assertTrue(filter.scheduleIds().contains("4747161"));
    }

    @Test
    void parsesScheduleTypeAliasesAndDateRange() {
        ScheduleListFilter filter = ScheduleListFilter.fromQuery(
                7,
                null,
                "retail",
                null,
                "2026-12-01",
                "2026-12-22",
                "pending",
                "F001",
                "TN-34-R-4567",
                "pscullm",
                "farm");
        assertEquals(AppModuleCodes.RETAIL_BROILER, filter.scheduleType());
        assertEquals(LocalDate.of(2026, 12, 1), filter.fromDate());
        assertEquals(LocalDate.of(2026, 12, 22), filter.toDate());
        assertTrue(filter.hasDateRange());
        assertEquals("PENDING", filter.deliveryStatus());
        assertEquals("F001", filter.farmCode());
        assertEquals("PSCULLM", filter.birdType());
        assertEquals("farm", filter.query());
        assertTrue(filter.vehicleNo() != null && filter.vehicleNo().contains("TN34"));
    }

    @Test
    void parsesDayMonthYearDates() {
        ScheduleListFilter filter = ScheduleListFilter.fromQuery(
                null, null, null, null, "01-12-2026", "22-12-2026", null, null, null, null, null);
        assertEquals(LocalDate.of(2026, 12, 1), filter.fromDate());
        assertEquals(LocalDate.of(2026, 12, 22), filter.toDate());
        assertTrue(filter.hasDateRange());
    }

    @Test
    void lookbackOverrideWinsOverDefaultAndDateRangeClearsLookback() {
        com.suguna.weighment_api_service.config.OracleErpProperties props =
                new com.suguna.weighment_api_service.config.OracleErpProperties();
        props.setScheduleListLookbackDays(2);
        assertEquals(7, ScheduleListFilter.fromQuery(7, null).effectiveLookbackDays(props));
        assertEquals(2, ScheduleListFilter.none().effectiveLookbackDays(props));
        ScheduleListFilter ranged = ScheduleListFilter.fromQuery(
                7, null, null, null, "2026-12-01", "2026-12-22", null, null, null, null, null);
        assertEquals(0, ranged.effectiveLookbackDays(props));
    }

    @Test
    void rejectsInvalidDateAndType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ScheduleListFilter.fromQuery(
                        null, null, "LAYER", null, null, null, null, null, null, null, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> ScheduleListFilter.fromQuery(
                        null, null, null, null, "2026/12/22", null, null, null, null, null, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> ScheduleListFilter.fromQuery(
                        null, null, null, null, "2026-12-22", "2026-12-01", null, null, null, null, null));
    }
}
