package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.responses.NewPaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderDtl;
import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderHdr;
import com.suguna.weighment_api_service.offline.repository.OfflineBirdsLiftingOrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service("offlineNewScheduleService")
public class OfflineNewScheduleServiceImpl implements NewScheduleService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter INPUT_DATE_FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final OfflineBirdsLiftingOrderRepository repository;
    private final JdbcTemplate offlineJdbc;

    @PersistenceContext(unitName = "offline")
    private EntityManager offlineEntityManager;

    public OfflineNewScheduleServiceImpl(
            OfflineBirdsLiftingOrderRepository repository,
            @Qualifier("offlineDataSource") DataSource offlineDataSource) {
        this.repository = repository;
        this.offlineJdbc = new JdbcTemplate(offlineDataSource);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public NewScheduleListResponseDTO getSchedules(
            Integer page,
            Integer limit,
            String search,
            Long branchId,
            String supervisorId,
            String traderId,
            String depot,
            String vehicleId,
            String pickupDate,
            String status) {

        int currentPage = (page != null && page > 0) ? page : 1;
        int pageSize = (limit != null && limit > 0) ? limit : 10;

        Pageable pageable = PageRequest.of(
                currentPage - 1,
                pageSize,
                Sort.by(
                        Sort.Order.desc("orderRequestDate").nullsLast(),
                        Sort.Order.desc("orderNumber").nullsLast(),
                        Sort.Order.desc("tempId").nullsLast()
                )
        );

        Page<OfflineBirdsLiftingOrder> schedules = repository.findAll(
                buildSpecification(branchId, supervisorId, traderId, depot, vehicleId, pickupDate, status, search),
                pageable);

        List<OfflineBirdsLiftingOrder> content = schedules.getContent();

        // 1. Lookup Branch Names from tbl_organization
        Map<Long, String> branchNameMap = new HashMap<>();
        offlineJdbc.query(
                "SELECT branch_id, branch_name FROM tbl_organization",
                rs -> {
                    branchNameMap.put(rs.getLong("branch_id"), rs.getString("branch_name"));
                });

        // 2. Lookup Supervisor Names from tbl_device_data
        Map<String, String> supervisorNameMap = new HashMap<>();
        offlineJdbc.query(
                "SELECT TRIM(emp_code) AS emp_code, emp_name FROM tbl_device_data WHERE UPPER(application) = 'BRO-WEIGHMENT'",
                rs -> {
                    String code = rs.getString("emp_code");
                    if (code != null) {
                        supervisorNameMap.putIfAbsent(code, rs.getString("emp_name"));
                    }
                });

        // 3. Lookup Retail Headers & Details
        Set<Long> tempIds = content.stream()
                .map(OfflineBirdsLiftingOrder::getTempId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> branchCodes = content.stream()
                .map(OfflineBirdsLiftingOrder::getBranchCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<OfflineRetailOrderHdr> retailHeaders = fetchRetailHeaders(tempIds, branchCodes);

        Set<Long> headerIds = retailHeaders.stream()
                .map(OfflineRetailOrderHdr::getHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, List<OfflineRetailOrderDtl>> detailsByHeaderId = headerIds.isEmpty()
                ? Collections.emptyMap()
                : findByFieldIn(OfflineRetailOrderDtl.class, "headerId", headerIds).stream()
                .sorted(Comparator.comparing(OfflineRetailOrderDtl::getLineId, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.groupingBy(OfflineRetailOrderDtl::getHeaderId));

        // 4. Lookup External Customer Names from tbl_cust_parties
        Set<String> customerCodes = detailsByHeaderId.values().stream()
                .flatMap(List::stream)
                .map(OfflineRetailOrderDtl::getCustomerCode)
                .filter(Objects::nonNull)
                .map(String::trim)
                .collect(Collectors.toSet());

        Map<String, String> externalCustomerNameMap = resolveCustomerNames(customerCodes);

        // 5. Build Flat Response List
        Set<Long> usedHeaderIds = new HashSet<>();
        List<NewScheduleItemDTO> items = new ArrayList<>();

        for (OfflineBirdsLiftingOrder order : content) {
            List<MatchedHeaderDetails> matchedGroups = findMatchingRetailDetails(
                    order, retailHeaders, detailsByHeaderId, usedHeaderIds);

            if (!matchedGroups.isEmpty()) {
                for (MatchedHeaderDetails group : matchedGroups) {
                    for (OfflineRetailOrderDtl dtl : group.details()) {
                        items.add(mapRetailDetailToDTO(
                                order, group.header(), dtl, branchNameMap, supervisorNameMap, externalCustomerNameMap));
                    }
                }
            } else {
                items.add(mapOrderToDTO(order, branchNameMap, supervisorNameMap));
            }
        }

        NewPaginationDTO pagination = new NewPaginationDTO();
        pagination.setPage(currentPage);
        pagination.setLimit(pageSize);
        pagination.setTotal(schedules.getTotalElements());

        NewScheduleListResponseDTO response = new NewScheduleListResponseDTO();
        response.setItems(items);
        response.setPagination(pagination);

        return response;
    }

    private record MatchedHeaderDetails(OfflineRetailOrderHdr header, List<OfflineRetailOrderDtl> details) {
    }

    private List<OfflineRetailOrderHdr> fetchRetailHeaders(Set<Long> tempIds, Set<String> branchCodes) {
        if (tempIds.isEmpty() && branchCodes.isEmpty()) {
            return Collections.emptyList();
        }
        CriteriaBuilder cb = offlineEntityManager.getCriteriaBuilder();
        CriteriaQuery<OfflineRetailOrderHdr> cq = cb.createQuery(OfflineRetailOrderHdr.class);
        Root<OfflineRetailOrderHdr> root = cq.from(OfflineRetailOrderHdr.class);

        List<Predicate> orPredicates = new ArrayList<>();
        if (!tempIds.isEmpty()) {
            orPredicates.add(root.get("reqHeaderId").in(tempIds));
        }
        if (!branchCodes.isEmpty()) {
            orPredicates.add(root.get("brBranchCode").in(branchCodes));
        }
        cq.select(root).where(cb.or(orPredicates.toArray(new Predicate[0])));
        return offlineEntityManager.createQuery(cq).getResultList();
    }

    private List<MatchedHeaderDetails> findMatchingRetailDetails(
            OfflineBirdsLiftingOrder order,
            List<OfflineRetailOrderHdr> headers,
            Map<Long, List<OfflineRetailOrderDtl>> detailsByHeaderId,
            Set<Long> usedHeaderIds) {

        List<MatchedHeaderDetails> matches = new ArrayList<>();

        // 1. Direct match for offline-created schedules (req_header_id == temp_id)
        if (order.getTempId() != null) {
            for (OfflineRetailOrderHdr hdr : headers) {
                if (hdr.getHeaderId() == null || usedHeaderIds.contains(hdr.getHeaderId())) {
                    continue;
                }
                if (order.getTempId().equals(hdr.getReqHeaderId())) {
                    List<OfflineRetailOrderDtl> dtls = detailsByHeaderId.getOrDefault(hdr.getHeaderId(), Collections.emptyList());
                    if (!dtls.isEmpty()) {
                        usedHeaderIds.add(hdr.getHeaderId());
                        matches.add(new MatchedHeaderDetails(hdr, dtls));
                    }
                }
            }
            if (!matches.isEmpty()) {
                return matches;
            }
        }

        // 2. Fallback match for Oracle-synced orders (branchCode + vehicleNo + date + weight)
        if (order.getBranchCode() == null || order.getVehicleNo() == null || order.getOrderRequestDate() == null) {
            return Collections.emptyList();
        }

        for (OfflineRetailOrderHdr hdr : headers) {
            if (hdr.getHeaderId() == null || usedHeaderIds.contains(hdr.getHeaderId())) {
                continue;
            }
            if (!order.getBranchCode().equalsIgnoreCase(hdr.getBrBranchCode())) {
                continue;
            }
            if (!order.getVehicleNo().equalsIgnoreCase(hdr.getVehicleNo())) {
                continue;
            }
            if (hdr.getTransDate() == null
                    || !hdr.getTransDate().toLocalDate().equals(order.getOrderRequestDate().toLocalDate())) {
                continue;
            }
            if (hdr.getCreationDate() != null) {
                long diffSeconds = Math.abs(
                        Duration.between(hdr.getCreationDate(), order.getOrderRequestDate()).getSeconds());
                if (diffSeconds > 600) {
                    continue;
                }
            }

            List<OfflineRetailOrderDtl> dtls = detailsByHeaderId.getOrDefault(hdr.getHeaderId(), Collections.emptyList());
            if (dtls.isEmpty()) {
                continue;
            }

            if (order.getNoOfKgs() != null) {
                double totalDtlWeight = dtls.stream()
                        .map(OfflineRetailOrderDtl::getWeight)
                        .filter(Objects::nonNull)
                        .mapToDouble(BigDecimal::doubleValue)
                        .sum();
                if (Math.abs(totalDtlWeight - order.getNoOfKgs().doubleValue()) > 0.01) {
                    continue;
                }
            }

            usedHeaderIds.add(hdr.getHeaderId());
            matches.add(new MatchedHeaderDetails(hdr, dtls));
            return matches;
        }
        return Collections.emptyList();
    }

    private Map<String, String> resolveCustomerNames(Set<String> customerCodes) {
        if (customerCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new HashMap<>();
        offlineJdbc.query(
                "SELECT TRIM(account_number) AS account_number, party_name FROM tbl_cust_parties",
                rs -> {
                    String acct = rs.getString("account_number");
                    if (acct != null && customerCodes.contains(acct)) {
                        map.putIfAbsent(acct, rs.getString("party_name"));
                    }
                });
        return map;
    }

    private NewScheduleItemDTO mapRetailDetailToDTO(
            OfflineBirdsLiftingOrder order,
            OfflineRetailOrderHdr hdr,
            OfflineRetailOrderDtl dtl,
            Map<Long, String> branchNameMap,
            Map<String, String> supervisorNameMap,
            Map<String, String> externalCustomerNameMap) {

        NewScheduleItemDTO dto = new NewScheduleItemDTO();
        dto.setScheduleNo(resolveScheduleNo(order));

        Long bId = order.getBranchId();
        dto.setBranchName(bId != null ? branchNameMap.getOrDefault(bId, order.getBranchCode()) : order.getBranchCode());

        dto.setCustomerNameInternal(order.getCusName());
        String custCode = dtl.getCustomerCode() != null ? dtl.getCustomerCode().trim() : null;
        dto.setCustomerNameExternal(
                custCode != null ? externalCustomerNameMap.getOrDefault(custCode, custCode) : null);

        dto.setVehicleNo(StringUtils.hasText(hdr.getVehicleNo()) ? hdr.getVehicleNo() : order.getVehicleNo());
        dto.setDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null);
        dto.setLiftingStatus(order.getLiftingStatus());
        dto.setDeliveryStatus(dtl.getDelvStatus() != null ? dtl.getDelvStatus() : order.getDeliveryStatus());
        dto.setBreed(order.getBreed());

        dto.setQuantity(dtl.getQuantity() != null ? dtl.getQuantity().doubleValue() : null);
        dto.setWeight(dtl.getWeight() != null ? dtl.getWeight().doubleValue() : null);

        String empCode = order.getMobileUserEmpId() != null ? order.getMobileUserEmpId().trim() : null;
        dto.setSupervisorName(empCode != null ? supervisorNameMap.getOrDefault(empCode, empCode) : null);

        return dto;
    }

    private NewScheduleItemDTO mapOrderToDTO(
            OfflineBirdsLiftingOrder order,
            Map<Long, String> branchNameMap,
            Map<String, String> supervisorNameMap) {

        NewScheduleItemDTO dto = new NewScheduleItemDTO();
        dto.setScheduleNo(resolveScheduleNo(order));

        Long bId = order.getBranchId();
        dto.setBranchName(bId != null ? branchNameMap.getOrDefault(bId, order.getBranchCode()) : order.getBranchCode());

        dto.setCustomerNameInternal(order.getCusName());
        dto.setCustomerNameExternal(null);

        dto.setQuantity(null);
        dto.setWeight(null);

        dto.setVehicleNo(order.getVehicleNo());
        dto.setDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null);
        dto.setLiftingStatus(order.getLiftingStatus());
        dto.setDeliveryStatus(order.getDeliveryStatus());
        dto.setBreed(order.getBreed());

        String empCode = order.getMobileUserEmpId() != null ? order.getMobileUserEmpId().trim() : null;
        dto.setSupervisorName(empCode != null ? supervisorNameMap.getOrDefault(empCode, empCode) : null);

        return dto;
    }

    private String resolveScheduleNo(OfflineBirdsLiftingOrder order) {
        if (StringUtils.hasText(order.getErpIndentId())) {
            return order.getErpIndentId();
        }
        if (StringUtils.hasText(order.getOffIndentId())) {
            return order.getOffIndentId();
        }
        return order.getMobileOrderNo() != null ? String.valueOf(order.getMobileOrderNo()) : null;
    }

    private Specification<OfflineBirdsLiftingOrder> buildSpecification(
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

            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (StringUtils.hasText(supervisorId)) {
                predicates.add(cb.equal(cb.trim(root.get("mobileUserEmpId")), supervisorId.trim()));
            }
            if (StringUtils.hasText(traderId)) {
                predicates.add(cb.equal(cb.trim(root.get("customerCode")), traderId.trim()));
            }
            if (StringUtils.hasText(depot)) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("cusLocation"), "")), "%" + depot.trim().toLowerCase() + "%"));
            }
            if (StringUtils.hasText(vehicleId)) {
                predicates.add(cb.like(cb.upper(cb.coalesce(root.get("vehicleNo"), "")), "%" + vehicleId.trim().toUpperCase() + "%"));
            }
            if (StringUtils.hasText(pickupDate)) {
                LocalDate parsed = parseDate(pickupDate.trim());
                if (parsed != null) {
                    predicates.add(cb.between(
                            root.get("orderRequestDate"),
                            parsed.atStartOfDay(),
                            parsed.atTime(LocalTime.MAX)));
                }
            }
            if (StringUtils.hasText(status) && !"ALL".equalsIgnoreCase(status.trim())) {
                predicates.add(cb.equal(cb.upper(cb.coalesce(root.get("liftingStatus"), "")), status.trim().toUpperCase()));
            }
            if (StringUtils.hasText(search)) {
                String kw = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("erpIndentId"), "")), kw),
                        cb.like(cb.lower(cb.coalesce(root.get("offIndentId"), "")), kw),
                        cb.like(cb.lower(cb.coalesce(root.get("vehicleNo"), "")), kw),
                        cb.like(cb.lower(cb.coalesce(root.get("farmerName"), "")), kw),
                        cb.like(cb.lower(cb.coalesce(root.get("cusName"), "")), kw)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private LocalDate parseDate(String dateStr) {
        try {
            if (dateStr.contains("-") && dateStr.indexOf('-') == 2) {
                return LocalDate.parse(dateStr, INPUT_DATE_FMT);
            }
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            return null;
        }
    }

    private <T, K> List<T> findByFieldIn(Class<T> entityClass, String fieldName, Collection<K> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        CriteriaBuilder cb = offlineEntityManager.getCriteriaBuilder();
        CriteriaQuery<T> cq = cb.createQuery(entityClass);
        Root<T> root = cq.from(entityClass);
        cq.select(root).where(root.get(fieldName).in(keys));
        return offlineEntityManager.createQuery(cq).getResultList();
    }
}
