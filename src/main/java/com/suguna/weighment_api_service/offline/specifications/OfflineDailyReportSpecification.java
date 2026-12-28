package com.suguna.weighment_api_service.offline.specifications;

import com.suguna.weighment_api_service.admin.dtos.requests.DailyReportFilterRequest;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsWeighment;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class OfflineDailyReportSpecification {

    private OfflineDailyReportSpecification() {
    }

    public static Specification<OfflineBirdsWeighment> withFilters(
            DailyReportFilterRequest filter,
            LocalDate effectiveFrom,
            LocalDate effectiveTo) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Index-friendly dc_date range
            predicates.add(cb.between(
                    root.get("dcDate"),
                    effectiveFrom.atStartOfDay(),
                    effectiveTo.atTime(LocalTime.MAX)
            ));

            // 2. Only weighments linked to a schedule
            predicates.add(cb.isNotNull(root.get("scheduleNo")));

            // 3. Only RETAIL lifting orders (explicit PostgreSQL text cast on numeric schedule_no)
            if (query != null) {
                Subquery<String> retailSubquery = query.subquery(String.class);
                Root<OfflineBirdsLiftingOrder> bloRoot = retailSubquery.from(OfflineBirdsLiftingOrder.class);
                Expression<String> scheduleNoAsText = cb.function("text", String.class, root.get("scheduleNo"));

                retailSubquery.select(bloRoot.get("erpIndentId"))
                        .where(
                                cb.equal(cb.trim(bloRoot.get("erpIndentId")), scheduleNoAsText),
                                cb.equal(cb.upper(bloRoot.get("source")), "RETAIL")
                        );
                predicates.add(cb.exists(retailSubquery));
            }

            // 4. Branch Code Filter
            if (filter != null && StringUtils.hasText(filter.getBranchCode())) {
                predicates.add(cb.equal(
                        cb.upper(root.get("branchCode")),
                        filter.getBranchCode().trim().toUpperCase()
                ));
            }

            // 5. Farm Code Filter
            if (filter != null && StringUtils.hasText(filter.getFarmCode())) {
                predicates.add(cb.equal(
                        cb.upper(root.get("farmCode")),
                        filter.getFarmCode().trim().toUpperCase()
                ));
            }

            if (query != null && Long.class != query.getResultType()) {
                query.orderBy(
                        cb.asc(root.get("dcDate")),
                        cb.asc(root.get("refId"))
                );
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
