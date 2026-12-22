package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import java.util.List;

/** Optional SQL fragments for schedule list filters. Empty when the corresponding param is omitted. */
final class ScheduleListFilterSql {

    /** Schedule day used by list lookback, date range, and {@code scheduledAt}. */
    static final String LIST_DATE_EXPR = "NVL(o.order_request_date, o.creation_date)";

    private ScheduleListFilterSql() {}

    static String extraPredicate(ScheduleListFilter filter, boolean breederBirdTypeColumn) {
        if (filter == null) {
            return "";
        }
        StringBuilder sql = new StringBuilder();
        if (filter.fromDate() != null) {
            sql.append(" AND TRUNC(").append(LIST_DATE_EXPR).append(") >= TO_DATE(?, 'YYYY-MM-DD') ");
        }
        if (filter.toDate() != null) {
            sql.append(" AND TRUNC(").append(LIST_DATE_EXPR).append(") <= TO_DATE(?, 'YYYY-MM-DD') ");
        }
        if (filter.farmCode() != null) {
            sql.append(" AND (TRIM(o.farmercode) = TRIM(?) OR TRIM(f.farm_code) = TRIM(?)) ");
        }
        if (filter.vehicleNo() != null) {
            sql.append(" AND REGEXP_REPLACE(UPPER(NVL(o.vehicleno, '')), '[^A-Z0-9]', '') = ? ");
        }
        if (filter.birdType() != null) {
            if (breederBirdTypeColumn) {
                sql.append(" AND UPPER(TRIM(o.bird_type)) = ? ");
            } else {
                sql.append(" AND UPPER(TRIM(NVL(NULLIF(TRIM(o.ordertype), ''), 'BROILER'))) = ? ");
            }
        }
        if (filter.query() != null) {
            sql.append(
                    """
                     AND (
                          UPPER(TO_CHAR(o.erpindentid)) LIKE ?
                          OR UPPER(NVL(f.farm_name_village, o.farmername)) LIKE ?
                          OR UPPER(NVL(o.cus_name, '')) LIKE ?
                          OR UPPER(NVL(o.farmername, '')) LIKE ?
                         )
                    """);
        }
        return sql.toString();
    }

    static void appendExtraBinds(List<Object> args, ScheduleListFilter filter) {
        if (filter == null) {
            return;
        }
        if (filter.fromDate() != null) {
            args.add(filter.fromDate().toString());
        }
        if (filter.toDate() != null) {
            args.add(filter.toDate().toString());
        }
        if (filter.farmCode() != null) {
            args.add(filter.farmCode());
            args.add(filter.farmCode());
        }
        if (filter.vehicleNo() != null) {
            args.add(filter.vehicleNo());
        }
        if (filter.birdType() != null) {
            args.add(filter.birdType());
        }
        if (filter.query() != null) {
            String like = "%" + filter.query().trim().toUpperCase() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    static String lookbackPredicate(int lookbackDays) {
        if (lookbackDays <= 0) {
            return "";
        }
        return " AND TRUNC(" + LIST_DATE_EXPR + ") >= TRUNC(SYSDATE) - ? ";
    }

    static String scheduleIdsPredicate(ScheduleListFilter filter) {
        if (filter == null || !filter.restrictsScheduleIds()) {
            return "";
        }
        StringBuilder clause = new StringBuilder(" AND (");
        int i = 0;
        for (String ignored : filter.scheduleIds()) {
            if (i++ > 0) {
                clause.append(" OR ");
            }
            clause.append("(").append(ScheduleIdSupport.LIFTING_ORDER_ERP_INDENT_MATCH).append(")");
        }
        clause.append(")");
        return clause.toString();
    }

    static void appendScheduleIdBinds(List<Object> args, ScheduleListFilter filter) {
        if (filter == null) {
            return;
        }
        for (String scheduleId : filter.scheduleIds()) {
            Object[] binds = ScheduleIdSupport.scheduleIdBinds(scheduleId);
            args.add(binds[0]);
            args.add(binds[1]);
        }
    }
}
