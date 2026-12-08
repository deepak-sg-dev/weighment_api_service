package com.suguna.weighment_api_service.admin.specifications;

import com.suguna.weighment_api_service.entity.SugMaiBirdsLiftingOrder;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class NewScheduleSpecification {

    public static Specification<SugMaiBirdsLiftingOrder> filter(
            Long branchId,
            String supervisorId,
            String traderId,
            String depot,
            String vehicleId,
            String pickupDate,
            String status,
            String search) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Main condition: strictly fetch SOURCE = 'RETAIL'
            predicates.add(cb.equal(cb.upper(root.get("source")), "RETAIL"));

            // Exclude Oracle negated/reversal adjustment rows (e.g., "-4911168")
            predicates.add(cb.or(
                    cb.isNull(root.get("erpindentid")),
                    cb.notLike(root.get("erpindentid"), "-%")
            ));

            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchid"), branchId));
            }

            if (supervisorId != null && !supervisorId.isBlank()) {
                predicates.add(cb.equal(root.get("mobileuserempid"), supervisorId.trim()));
            }

            if (traderId != null && !traderId.isBlank()) {
                predicates.add(cb.equal(root.get("customercode"), traderId.trim()));
            }

            if (depot != null && !depot.isBlank()) {
                predicates.add(cb.equal(
                        cb.upper(root.get("cusLocation")),
                        depot.trim().toUpperCase()));
            }

            if (vehicleId != null && !vehicleId.isBlank()) {
                predicates.add(cb.equal(
                        cb.upper(root.get("vehicleno")),
                        vehicleId.trim().toUpperCase()));
            }

            if (pickupDate != null && !pickupDate.isBlank()) {
                LocalDate date = LocalDate.parse(pickupDate.trim());
                LocalDateTime startOfDay = date.atStartOfDay();
                LocalDateTime endOfDay = date.atTime(LocalTime.MAX);
                predicates.add(cb.between(root.get("orderRequestDate"), startOfDay, endOfDay));
            }

            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(
                        cb.upper(root.get("liftingStatus")),
                        status.trim().toUpperCase()));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toUpperCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.upper(root.get("erpindentid")), pattern),
                        cb.like(cb.upper(root.get("farmername")), pattern),
                        cb.like(cb.upper(root.get("cusName")), pattern),
                        cb.like(cb.upper(root.get("customercode")), pattern),
                        cb.like(cb.upper(root.get("mobileuserempid")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
