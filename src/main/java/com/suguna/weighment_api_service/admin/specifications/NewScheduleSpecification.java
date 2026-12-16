package com.suguna.weighment_api_service.admin.specifications;

import com.suguna.weighment_api_service.entity.SugMaiBirdsLiftingOrder;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public class NewScheduleSpecification {

    private static final DateTimeFormatter DMY_DASH = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DMY_SLASH = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static Specification<SugMaiBirdsLiftingOrder> filter(
            Long branchId,
            String supervisorId,
            String traderId,
            String depot,
            String vehicleId,
            String pickupDate,
            String status,
            String search,
            String source) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Separate RETAIL vs WHOLESALE without wrapping SOURCE in UPPER(TRIM(...))
            String normalizedSource = (source != null && !source.isBlank())
                    ? source.trim().toUpperCase()
                    : "RETAIL";

            if ("RETAIL".equals(normalizedSource)) {
                predicates.add(cb.equal(root.get("source"), "RETAIL"));
            } else if ("WHOLESALE".equals(normalizedSource)) {
                predicates.add(cb.or(
                        cb.isNull(root.get("source")),
                        cb.notEqual(root.get("source"), "RETAIL")
                ));
            }

            // Exclude Oracle negated/reversal adjustment rows (e.g., "-4911168")
            predicates.add(cb.or(
                    cb.isNull(root.get("erpindentid")),
                    cb.notLike(root.get("erpindentid"), "-%")
            ));

            // 2. Branch filter
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchid"), branchId));
            }

            // 3. Supervisor filter
            if (supervisorId != null && !supervisorId.isBlank() && !"ALL".equalsIgnoreCase(supervisorId.trim())) {
                predicates.add(cb.equal(root.get("mobileuserempid"), supervisorId.trim()));
            }

            // 4. Trader / Customer filter
            if (traderId != null && !traderId.isBlank() && !"ALL".equalsIgnoreCase(traderId.trim())) {
                String t = traderId.trim().toUpperCase();
                predicates.add(cb.or(
                        cb.equal(cb.upper(root.get("customercode")), t),
                        cb.like(cb.upper(cb.coalesce(root.get("cusName"), "")), "%" + t + "%")
                ));
            }

            // 5. Depot filter
            if (depot != null && !depot.isBlank() && !"ALL".equalsIgnoreCase(depot.trim())) {
                predicates.add(cb.like(
                        cb.upper(cb.coalesce(root.get("cusLocation"), "")),
                        "%" + depot.trim().toUpperCase() + "%"));
            }

            // 6. Vehicle filter
            if (vehicleId != null && !vehicleId.isBlank() && !"ALL".equalsIgnoreCase(vehicleId.trim())) {
                predicates.add(cb.like(
                        cb.upper(cb.coalesce(root.get("vehicleno"), "")),
                        "%" + vehicleId.trim().toUpperCase() + "%"));
            }

            // 7. Pickup Date filter (or default last 60 days when browsing unfiltered to avoid full-history Oracle sort)
            if (pickupDate != null && !pickupDate.isBlank()) {
                LocalDate date = parseFlexibleDate(pickupDate.trim());
                if (date != null) {
                    predicates.add(cb.between(
                            root.get("orderRequestDate"),
                            date.atStartOfDay(),
                            date.atTime(LocalTime.MAX)));
                }
            } else if (search == null || search.isBlank()) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("orderRequestDate"),
                        LocalDate.now().minusDays(60).atStartOfDay()));
            }

            // 8. Lifting Status filter
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
                predicates.add(cb.equal(
                        cb.upper(root.get("liftingStatus")),
                        status.trim().toUpperCase()));
            }

            // 9. Global Search bar ("Search schedule number, trader or vehicle")
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toUpperCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.upper(cb.coalesce(root.get("erpindentid"), "")), pattern),
                        cb.like(cb.upper(cb.coalesce(root.get("vehicleno"), "")), pattern),
                        cb.like(cb.upper(cb.coalesce(root.get("cusName"), "")), pattern),
                        cb.like(cb.upper(cb.coalesce(root.get("customercode"), "")), pattern),
                        cb.like(cb.upper(cb.coalesce(root.get("farmername"), "")), pattern),
                        cb.like(cb.upper(cb.coalesce(root.get("mobileuserempid"), "")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static LocalDate parseFlexibleDate(String dateStr) {
        try {
            if (dateStr.contains("/")) {
                return LocalDate.parse(dateStr, DMY_SLASH);
            }
            if (dateStr.indexOf('-') == 2) {
                return LocalDate.parse(dateStr, DMY_DASH);
            }
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            return null;
        }
    }
}
