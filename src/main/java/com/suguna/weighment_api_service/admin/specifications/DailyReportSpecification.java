package com.suguna.weighment_api_service.admin.specifications;

import com.suguna.weighment_api_service.admin.dtos.requests.DailyReportFilterRequest;
import com.suguna.weighment_api_service.admin.entities.BirdsLiftingOrderEntity_1;
import com.suguna.weighment_api_service.admin.entities.BirdsWeighmentEntity_1;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public final class DailyReportSpecification {

    private DailyReportSpecification() {
    }

    public static Specification<BirdsWeighmentEntity_1> withFilters(
            DailyReportFilterRequest filter,
            LocalDate effectiveFrom,
            LocalDate effectiveTo) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Index-friendly DC_DATE range
            predicates.add(cb.between(
                    root.get("dcDate"),
                    effectiveFrom.atStartOfDay(),
                    effectiveTo.atTime(LocalTime.MAX)
            ));

            // 2. Only weighments linked to a schedule
            predicates.add(cb.isNotNull(root.get("scheduleNo")));

            // 3. Only RETAIL lifting orders (filters before pagination so total = 19 and page 1 returns all 19 rows)
            if (query != null) {
                Subquery<String> retailSubquery = query.subquery(String.class);
                Root<BirdsLiftingOrderEntity_1> bloRoot = retailSubquery.from(BirdsLiftingOrderEntity_1.class);
                retailSubquery.select(bloRoot.get("erpIndentId"))
                        .where(
                                cb.equal(bloRoot.get("erpIndentId"), cb.trim(root.get("scheduleNo"))),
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
