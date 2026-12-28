package com.suguna.weighment_api_service.admin.specifications;

import com.suguna.weighment_api_service.admin.dtos.requests.RetailScheduleFilterRequest;
import com.suguna.weighment_api_service.admin.entities.BirdsLiftingOrderEntity_1;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public final class ReportScheduleSpecification_1 {

    private ReportScheduleSpecification_1() {
    }

    public static Specification<BirdsLiftingOrderEntity_1> withFilters(RetailScheduleFilterRequest filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 0. Filter strictly by SOURCE = 'RETAIL' at database level
            predicates.add(cb.equal(root.get("source"), "RETAIL"));

            // 1. Indexed DI_CREATION_DATE window + exact CREATION_DATE filter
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

            // 2. NPick Schedule No -> matches schedule code (ERPINDENTID) or MOBILE_ORDER_NO
            if (StringUtils.hasText(filter.getNpickScheduleNo())) {
                String npick = filter.getNpickScheduleNo().trim().toUpperCase();
                predicates.add(cb.or(
                        cb.like(cb.upper(cb.trim(root.get("erpIndentId").as(String.class))), "%" + npick + "%"),
                        cb.like(cb.upper(cb.trim(root.get("mobileOrderNo").as(String.class))), "%" + npick + "%")
                ));
            }

            // 3. ERP Schedule No -> matches schedule code (ERPINDENTID) or MOBILE_ORDER_NO
            if (StringUtils.hasText(filter.getErpScheduleNo())) {
                String erp = filter.getErpScheduleNo().trim().toUpperCase();
                predicates.add(cb.or(
                        cb.like(cb.upper(cb.trim(root.get("erpIndentId").as(String.class))), "%" + erp + "%"),
                        cb.like(cb.upper(cb.trim(root.get("mobileOrderNo").as(String.class))), "%" + erp + "%")
                ));
            }

            // 4. Status Filter
            if (StringUtils.hasText(filter.getStatus()) && !"All".equalsIgnoreCase(filter.getStatus().trim())) {
                String status = filter.getStatus().trim();
                if ("Not Downloaded".equalsIgnoreCase(status)) {
                    predicates.add(cb.equal(
                            cb.coalesce(root.get("downloadFlag"), "N"),
                            "N"
                    ));
                } else if ("Downloaded".equalsIgnoreCase(status)) {
                    predicates.add(cb.equal(
                            cb.upper(cb.coalesce(root.get("downloadFlag"), "N")),
                            "Y"
                    ));
                } else {
                    String upperStatus = status.toUpperCase();
                    predicates.add(cb.or(
                            cb.like(cb.upper(cb.coalesce(root.get("liftingStatus"), "")), "%" + upperStatus + "%"),
                            cb.like(cb.upper(cb.coalesce(root.get("deliveryStatus"), "")), "%" + upperStatus + "%")
                    ));
                }
            }

            // 5. Branch Filter (supports "M47" or "M47:INDAPUR BROILER BRANCH")
            if (StringUtils.hasText(filter.getBranchCode())) {
                String rawBranch = filter.getBranchCode().trim().toUpperCase();
                String branch = rawBranch.contains(":")
                        ? rawBranch.split(":")[0].trim()
                        : rawBranch;
                if (branch.length() == 3) {
                    predicates.add(cb.equal(cb.upper(cb.trim(root.get("branchCode"))), branch));
                } else {
                    predicates.add(cb.like(cb.upper(cb.trim(root.get("branchCode"))), branch + "%"));
                }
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
