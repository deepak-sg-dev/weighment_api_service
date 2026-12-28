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

            // 3. Index-friendly RETAIL subquery (no TRIM/UPPER functions blocking Oracle indexes)
            if (query != null) {
                Subquery<String> retailSubquery = query.subquery(String.class);
                Root<BirdsLiftingOrderEntity_1> bloRoot = retailSubquery.from(BirdsLiftingOrderEntity_1.class);
                retailSubquery.select(bloRoot.get("erpIndentId"))
                        .where(
                                cb.equal(bloRoot.get("erpIndentId"), root.get("scheduleNo")),
                                bloRoot.get("source").in("RETAIL", "retail")
                        );
                predicates.add(cb.exists(retailSubquery));
            }

            // 4. Branch Code Filter
            if (filter != null && StringUtils.hasText(filter.getBranchCode())) {
                String branch = filter.getBranchCode().trim();
                predicates.add(root.get("branchCode").in(branch, branch.toUpperCase(), branch.toLowerCase()));
            }

            // 5. Farm Code Filter
            if (filter != null && StringUtils.hasText(filter.getFarmCode())) {
                String farm = filter.getFarmCode().trim();
                predicates.add(root.get("farmCode").in(farm, farm.toUpperCase(), farm.toLowerCase()));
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
