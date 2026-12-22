package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScheduleListFilterSqlTest {

    @Test
    void omittedFiltersAddNoSql() {
        assertTrue(ScheduleListFilterSql.extraPredicate(ScheduleListFilter.none(), false).isBlank());
    }

    @Test
    void dateFarmVehicleBirdAndSearchPredicatesAreOptional() {
        ScheduleListFilter filter = ScheduleListFilter.fromQuery(
                null,
                null,
                "ALL",
                "4747161",
                "2026-12-01",
                "2026-12-22",
                null,
                "F001",
                "TN34R4567",
                "BROILER",
                "suguna");
        String sql = ScheduleListFilterSql.extraPredicate(filter, false).toUpperCase();
        assertTrue(sql.contains("TRUNC(NVL(O.ORDER_REQUEST_DATE, O.CREATION_DATE)) >="));
        assertTrue(sql.contains("TO_DATE(?, 'YYYY-MM-DD')"));
        assertTrue(sql.contains("TRUNC(NVL(O.ORDER_REQUEST_DATE, O.CREATION_DATE)) <="));
        assertTrue(ScheduleListFilterSql.lookbackPredicate(7).toUpperCase().contains("TRUNC(SYSDATE) - ?"));
        assertTrue(sql.contains("FARMERCODE"));
        assertTrue(sql.contains("VEHICLENO"));
        assertTrue(sql.contains("ORDERTYPE"));
        assertTrue(sql.contains("LIKE"));
        assertFalse(sql.contains("BIRD_TYPE"));

        List<Object> args = new ArrayList<>();
        ScheduleListFilterSql.appendExtraBinds(args, filter);
        assertFalse(args.isEmpty());
    }
}
