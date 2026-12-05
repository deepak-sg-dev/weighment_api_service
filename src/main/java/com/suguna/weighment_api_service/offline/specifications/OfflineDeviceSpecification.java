package com.suguna.weighment_api_service.offline.specifications;

import com.suguna.weighment_api_service.offline.entity.OfflineDevice;
import org.springframework.data.jpa.domain.Specification;

public class OfflineDeviceSpecification {

    private OfflineDeviceSpecification() {
    }

    public static Specification<OfflineDevice> filter(
            String application,
            Long branchId,
            String search) {

        return Specification
                .where(applicationFilter(application))
                .and(branchFilter(branchId))
                .and(searchFilter(search));
    }

    private static Specification<OfflineDevice> applicationFilter(
            String application) {

        return (root, query, cb) ->
                cb.equal(
                        cb.upper(root.get("application")),
                        application.toUpperCase());
    }

    private static Specification<OfflineDevice> branchFilter(
            Long branchId) {

        if (branchId == null) {
            return (root, query, cb) -> cb.conjunction();
        }

        return (root, query, cb) ->
                cb.equal(
                        root.get("organizationId"),
                        branchId);
    }

    private static Specification<OfflineDevice> searchFilter(
            String search) {

        if (search == null || search.trim().isEmpty()) {
            return (root, query, cb) -> cb.conjunction();
        }

        String keyword = "%" + search.trim().toLowerCase() + "%";

        return (root, query, cb) ->
                cb.or(
                        cb.like(
                                cb.lower(root.get("androidId")),
                                keyword),
                        cb.like(
                                root.get("deviceId").as(String.class),
                                "%" + search.trim() + "%"),
                        cb.like(
                                cb.lower(root.get("empCode")),
                                keyword),
                        cb.like(
                                root.get("empId").as(String.class),
                                "%" + search.trim() + "%")
                );
    }
}
