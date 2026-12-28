package com.suguna.weighment_api_service.offline.specifications;

import com.suguna.weighment_api_service.admin.dtos.requests.RetailScheduleFilterRequest;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class OfflineReportScheduleSpecification {

    private OfflineReportScheduleSpecification() {
    }

    public static Specification<OfflineBirdsLiftingOrder> withFilters(RetailScheduleFilterRequest filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter.getFromDate() != null && filter.getToDate() != null) {
                predicates.add(cb.between(
                        root.get("diCreationDate"),
                        filter.getFromDate().minusDays(1).atStartOfDay(),
                        filter.getToDate().plusDays(1).atTime(LocalTime.MAX)
                ));
                predicates.add(cb.between(
                        root.get("creationDate"),
                        filter.getFromDate().atStartOfDay(),
                        filter.getToDate().atTime(LocalTime.MAX)
                ));
            } else if (filter.getFromDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("diCreationDate"),
                        filter.getFromDate().minusDays(1).atStartOfDay()
                ));
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("creationDate"),
                        filter.getFromDate().atStartOfDay()
                ));
            } else if (filter.getToDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("diCreationDate"),
                        filter.getToDate().plusDays(1).atTime(LocalTime.MAX)
                ));
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("creationDate"),
                        filter.getToDate().atTime(LocalTime.MAX)
                ));
            }

            if (StringUtils.hasText(filter.getNpickScheduleNo())) {
                predicates.add(cb.equal(
                        cb.function("text", String.class, root.get("mobileOrderNo")),
                        filter.getNpickScheduleNo().trim()
                ));
            }

            if (StringUtils.hasText(filter.getErpScheduleNo())) {
                predicates.add(cb.equal(
                        root.get("erpIndentId"),
                        filter.getErpScheduleNo().trim()
                ));
            }

            if (StringUtils.hasText(filter.getStatus()) && !"All".equalsIgnoreCase(filter.getStatus().trim())) {
                String status = filter.getStatus().trim();
                if ("Not Downloaded".equalsIgnoreCase(status)) {
                    predicates.add(cb.equal(
                            cb.coalesce(root.get("downloadFlag"), "N"),
                            "N"
                    ));
                } else {
                    predicates.add(cb.equal(
                            cb.upper(root.get("liftingStatus")),
                            status.toUpperCase()
                    ));
                }
            }

            if (StringUtils.hasText(filter.getBranchCode())) {
                predicates.add(cb.like(
                        cb.upper(root.get("branchCode")),
                        filter.getBranchCode().trim().toUpperCase() + "%"
                ));
            }

            if (query != null && Long.class != query.getResultType()) {
                query.orderBy(
                        cb.desc(root.get("creationDate")),
                        cb.asc(root.get("erpIndentId"))
                );
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
