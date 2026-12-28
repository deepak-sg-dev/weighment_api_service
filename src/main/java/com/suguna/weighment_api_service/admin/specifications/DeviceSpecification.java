package com.suguna.weighment_api_service.admin.specifications;

import com.suguna.weighment_api_service.admin.entities.Device;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class DeviceSpecification {

    private DeviceSpecification() {
    }

    public static Specification<Device> filter(
            String application,
            Long branchId,
            String search) {
        return filter(application, branchId, search, null, null);
    }

    public static Specification<Device> filter(
            String application,
            Long branchId,
            String search,
            Set<BigDecimal> matchingBranchIds,
            Set<String> matchingSupervisorCodes) {

        return Specification
                .where(applicationFilter(application))
                .and(branchFilter(branchId))
                .and(searchFilter(search, matchingBranchIds, matchingSupervisorCodes));
    }

    private static Specification<Device> applicationFilter(
            String application) {

        return (root, query, cb) ->
                cb.equal(
                        cb.upper(root.get("application")),
                        application.toUpperCase());
    }

    private static Specification<Device> branchFilter(
            Long branchId) {

        if (branchId == null) {
            return (root, query, cb) -> cb.conjunction();
        }

        return (root, query, cb) ->
                cb.equal(
                        root.get("organizationId"),
                        BigDecimal.valueOf(branchId));
    }

    private static Specification<Device> searchFilter(
            String search,
            Set<BigDecimal> matchingBranchIds,
            Set<String> matchingSupervisorCodes) {

        if (search == null || search.trim().isEmpty()) {
            return (root, query, cb) -> cb.conjunction();
        }

        String trimmed = search.trim().toLowerCase();
        String keyword = "%" + trimmed + "%";

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Device ID (Android ID)
            predicates.add(cb.like(cb.lower(root.get("androidId")), keyword));

            // 2. Numeric Device ID / IMEI
            predicates.add(cb.like(root.get("deviceId").as(String.class), keyword));

            // 3. Supervisor Code & Supervisor ID
            predicates.add(cb.like(cb.lower(root.get("empCode")), keyword));
            predicates.add(cb.like(root.get("empId").as(String.class), keyword));

            // 4. Supervisor Name stored directly on Device
            predicates.add(cb.like(cb.lower(root.get("empName")), keyword));

            // 5. Supervisor Name resolved from Supervisor table
            if (matchingSupervisorCodes != null && !matchingSupervisorCodes.isEmpty()) {
                predicates.add(root.get("empCode").in(matchingSupervisorCodes));
            }

            // 6. Branch ID & Branch Name resolved from OrganizationBranch table
            predicates.add(cb.like(root.get("organizationId").as(String.class), keyword));
            if (matchingBranchIds != null && !matchingBranchIds.isEmpty()) {
                predicates.add(root.get("organizationId").in(matchingBranchIds));
            }

            // 7. Status ("Active" -> "A", "Inactive" -> "I")
            if ("active".contains(trimmed) || "a".equals(trimmed)) {
                predicates.add(cb.equal(cb.upper(root.get("status")), "A"));
            }
            if ("inactive".contains(trimmed) || "i".equals(trimmed)) {
                predicates.add(cb.equal(cb.upper(root.get("status")), "I"));
            }

            return cb.or(predicates.toArray(new Predicate[0]));
        };
    }
}
