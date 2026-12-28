package com.suguna.weighment_api_service.admin.services.impl;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewPaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.entities.BirdsWeighmentEntity_1;
import com.suguna.weighment_api_service.admin.entities.DeviceDataEntity_1;
import com.suguna.weighment_api_service.admin.entities.HzCustAccount;
import com.suguna.weighment_api_service.admin.entities.HzParty;
import com.suguna.weighment_api_service.admin.entities.OrganizationMV;
import com.suguna.weighment_api_service.admin.entities.SugMaiRetailOrderDtl;
import com.suguna.weighment_api_service.admin.entities.SugMaiRetailOrderHdr;
import com.suguna.weighment_api_service.admin.entities.Supervisor;
import com.suguna.weighment_api_service.admin.repositories.HzCustAccountRepository;
import com.suguna.weighment_api_service.admin.repositories.HzPartyRepository;
import com.suguna.weighment_api_service.admin.repositories.NewScheduleRepository;
import com.suguna.weighment_api_service.admin.repositories.OrganizationMVRepository;
import com.suguna.weighment_api_service.admin.repositories.SugMaiRetailOrderDtlRepository;
import com.suguna.weighment_api_service.admin.repositories.SugMaiRetailOrderHdrRepository;
import com.suguna.weighment_api_service.admin.repositories.SupervisorRepository;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import com.suguna.weighment_api_service.admin.specifications.NewScheduleSpecification;
import com.suguna.weighment_api_service.entity.SugMaiBirdsLiftingOrder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Primary
@Service("onlineNewScheduleService")
public class NewScheduleServiceImpl implements NewScheduleService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    @Autowired
    private NewScheduleRepository repository;

    @Autowired
    private OrganizationMVRepository organizationMVRepository;

    @Autowired
    private SupervisorRepository supervisorRepository;

    @Autowired
    private SugMaiRetailOrderHdrRepository retailHdrRepository;

    @Autowired
    private SugMaiRetailOrderDtlRepository retailDtlRepository;

    @Autowired
    private HzCustAccountRepository hzCustAccountRepository;

    @Autowired
    private HzPartyRepository hzPartyRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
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
            String status,
            String source) {

        int currentPage = (page != null && page > 0) ? page : 1;
        int pageSize = (limit != null && limit > 0) ? limit : 10;

        Pageable pageable = PageRequest.of(
                currentPage - 1,
                pageSize,
                Sort.by(
                        Sort.Order.desc("orderRequestDate").nullsLast(),
                        Sort.Order.desc("ordernumber").nullsLast()
                )
        );

        Page<SugMaiBirdsLiftingOrder> schedules = repository.findAll(
                NewScheduleSpecification.filter(
                        branchId,
                        supervisorId,
                        traderId,
                        depot,
                        vehicleId,
                        pickupDate,
                        status,
                        search,
                        source),
                pageable);

        List<SugMaiBirdsLiftingOrder> content = schedules.getContent();
        // 1. Lookup Branch Names
        Set<Long> branchIds = content.stream()
                .map(SugMaiBirdsLiftingOrder::getBranchid)
                .filter(Objects::nonNull)
                .map(Number::longValue)
                .collect(Collectors.toSet());

        Map<Long, String> branchNameMap = branchIds.isEmpty()
                ? Collections.emptyMap()
                : organizationMVRepository.findAllById(branchIds).stream()
                .collect(Collectors.toMap(
                        OrganizationMV::getBranchId,
                        OrganizationMV::getBranchName,
                        (existing, replacement) -> existing
                ));

        // 2. Lookup Wholesale Weighment records from SUG_MAI_BIRDS_WEIGHMENT using numeric index
        List<SugMaiBirdsLiftingOrder> wholesaleContent = content.stream()
                .filter(o -> !"RETAIL".equalsIgnoreCase(o.getSource()))
                .toList();

        List<Long> numericScheduleNos = wholesaleContent.stream()
                .map(this::resolveScheduleNo)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .filter(s -> s.matches("\\d+"))
                .map(Long::valueOf)
                .distinct()
                .toList();

        Map<String, List<BirdsWeighmentEntity_1>> weighmentsByScheduleNo =
                fetchWeighmentsByNumericScheduleNos(numericScheduleNos).stream()
                        .filter(w -> StringUtils.hasText(w.getScheduleNo()))
                        .collect(Collectors.groupingBy(w -> w.getScheduleNo().trim()));

        // 3. Lookup Supervisor Names (from SupervisorRepository + SUG_MAI_DEVICEDATA)
        Set<String> empCodes = new HashSet<>();
        for (SugMaiBirdsLiftingOrder o : content) {
            if (StringUtils.hasText(o.getMobileuserempid())) {
                empCodes.add(o.getMobileuserempid().trim());
            }
        }
        for (List<BirdsWeighmentEntity_1> wList : weighmentsByScheduleNo.values()) {
            for (BirdsWeighmentEntity_1 w : wList) {
                if (StringUtils.hasText(w.getWmSupervisorCode())) {
                    empCodes.add(w.getWmSupervisorCode().trim());
                }
            }
        }

        Map<String, String> supervisorNameMap = new HashMap<>();
        if (!empCodes.isEmpty()) {
            supervisorRepository.findAllById(empCodes).forEach(s -> {
                if (s.getEmpCode() != null && s.getEmpName() != null) {
                    supervisorNameMap.putIfAbsent(s.getEmpCode().trim(), s.getEmpName());
                }
            });
            findByFieldIn(DeviceDataEntity_1.class, "empCode", empCodes).forEach(d -> {
                if (d.getEmpCode() != null && d.getEmpName() != null) {
                    supervisorNameMap.putIfAbsent(d.getEmpCode().trim(), d.getEmpName());
                }
            });
        }

        // 4. Lookup Retail Headers & Details ONLY if page contains RETAIL orders
        List<SugMaiBirdsLiftingOrder> retailContent = content.stream()
                .filter(o -> "RETAIL".equalsIgnoreCase(o.getSource()))
                .toList();

        Set<String> branchCodes = retailContent.stream()
                .map(SugMaiBirdsLiftingOrder::getBranchcode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> vehicleNos = retailContent.stream()
                .map(SugMaiBirdsLiftingOrder::getVehicleno)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<SugMaiRetailOrderHdr> retailHeaders = (branchCodes.isEmpty() || vehicleNos.isEmpty())
                ? Collections.emptyList()
                : retailHdrRepository.findByBrBranchCodeInAndVehicleNoIn(branchCodes, vehicleNos);

        Set<BigDecimal> headerIds = retailHeaders.stream()
                .map(SugMaiRetailOrderHdr::getHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<BigDecimal, List<SugMaiRetailOrderDtl>> detailsByHeaderId = headerIds.isEmpty()
                ? Collections.emptyMap()
                : retailDtlRepository.findByHeaderIdInOrderByLineIdAsc(headerIds).stream()
                .collect(Collectors.groupingBy(SugMaiRetailOrderDtl::getHeaderId));

        // 5. Lookup External Customer Names from HZ_CUST_ACCOUNTS + HZ_PARTIES
        Set<String> customerCodes = detailsByHeaderId.values().stream()
                .flatMap(List::stream)
                .map(SugMaiRetailOrderDtl::getCustomerCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, String> externalCustomerNameMap = resolveCustomerNames(customerCodes);

        // 6. Build Flat Response List
        Set<BigDecimal> usedHeaderIds = new HashSet<>();
        List<NewScheduleItemDTO> items = new ArrayList<>();

        for (SugMaiBirdsLiftingOrder order : content) {
            if ("RETAIL".equalsIgnoreCase(order.getSource())) {
                List<SugMaiRetailOrderDtl> matchedDetails = findMatchingRetailDetails(
                        order, retailHeaders, detailsByHeaderId, usedHeaderIds);

                if (!matchedDetails.isEmpty()) {
                    for (SugMaiRetailOrderDtl dtl : matchedDetails) {
                        items.add(mapRetailDetailToDTO(
                                order, dtl, branchNameMap, supervisorNameMap, externalCustomerNameMap));
                    }
                    continue;
                }
            }
            String schNo = resolveScheduleNo(order);
            List<BirdsWeighmentEntity_1> weighments = schNo != null
                    ? weighmentsByScheduleNo.getOrDefault(schNo.trim(), Collections.emptyList())
                    : Collections.emptyList();
            items.add(mapOrderToDTO(order, weighments, branchNameMap, supervisorNameMap));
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
    @Override
    public AdminScheduleDetailResponseDTO getScheduleDetail(String scheduleNo) {
        if (scheduleNo == null || scheduleNo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Schedule number cannot be blank");
        }

        String trimmedScheduleNo = scheduleNo.trim();
        if (!trimmedScheduleNo.matches("^[0-9]+(/[0-9]+(\\.[0-9]+)?)?$")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid schedule number format: " + trimmedScheduleNo);
        }

        List<SugMaiBirdsLiftingOrder> orders = repository.findByErpindentid(trimmedScheduleNo);
        if (orders.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Schedule not found: " + trimmedScheduleNo);
        }

        SugMaiBirdsLiftingOrder order = orders.get(0);

        Long branchId = order.getBranchid() != null ? order.getBranchid().longValue() : null;
        String branchName = branchId != null
                ? organizationMVRepository.findAllById(Set.of(branchId)).stream()
                .map(OrganizationMV::getBranchName)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(order.getBranchcode())
                : order.getBranchcode();

        String empCode = order.getMobileuserempid();
        String supervisorName = empCode != null
                ? supervisorRepository.findAllById(Set.of(empCode)).stream()
                .map(Supervisor::getEmpName)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> findByFieldIn(DeviceDataEntity_1.class, "empCode", Set.of(empCode.trim())).stream()
                        .map(DeviceDataEntity_1::getEmpName)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(empCode))
                : null;

        List<SugMaiRetailOrderHdr> retailHeaders =
                ("RETAIL".equalsIgnoreCase(order.getSource()) && order.getBranchcode() != null && order.getVehicleno() != null)
                        ? retailHdrRepository.findByBrBranchCodeInAndVehicleNoIn(
                        Set.of(order.getBranchcode()), Set.of(order.getVehicleno()))
                        : Collections.emptyList();

        Set<BigDecimal> headerIds = retailHeaders.stream()
                .map(SugMaiRetailOrderHdr::getHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<BigDecimal, List<SugMaiRetailOrderDtl>> detailsByHeaderId = headerIds.isEmpty()
                ? Collections.emptyMap()
                : retailDtlRepository.findByHeaderIdInOrderByLineIdAsc(headerIds).stream()
                .collect(Collectors.groupingBy(SugMaiRetailOrderDtl::getHeaderId));

        List<SugMaiRetailOrderDtl> matchedDetails = findMatchingRetailDetails(
                order, retailHeaders, detailsByHeaderId, new HashSet<>());

        Set<String> customerCodes = matchedDetails.stream()
                .map(SugMaiRetailOrderDtl::getCustomerCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, String> customerNameMap = resolveCustomerNames(customerCodes);

        List<AdminScheduleDetailResponseDTO.RetailDeliveryOrderDTO> deliveryOrders = matchedDetails.stream()
                .map(dtl -> AdminScheduleDetailResponseDTO.RetailDeliveryOrderDTO.builder()
                        .lineId(dtl.getLineId() != null ? dtl.getLineId().longValue() : null)
                        .customerCode(dtl.getCustomerCode())
                        .customerName(dtl.getCustomerCode() != null
                                ? customerNameMap.getOrDefault(dtl.getCustomerCode(), dtl.getCustomerCode())
                                : null)
                        .quantity(dtl.getQuantity() != null ? dtl.getQuantity().doubleValue() : null)
                        .weight(dtl.getWeight() != null ? dtl.getWeight().doubleValue() : null)
                        .deliveryStatus(dtl.getDelvStatus() != null ? dtl.getDelvStatus() : order.getDeliveryStatus())
                        .build())
                .collect(Collectors.toList());

        return AdminScheduleDetailResponseDTO.builder()
                .scheduleNo(order.getErpindentid())
                .branchId(branchId)
                .branchCode(order.getBranchcode())
                .branchName(branchName)
                .supervisorId(empCode)
                .supervisorName(supervisorName)
                .traderId("RETAIL".equalsIgnoreCase(order.getSource()) ? null : order.getCustomercode())
                .traderName("RETAIL".equalsIgnoreCase(order.getSource()) ? null : order.getCusName())
                .depot(order.getCusLocation())
                .vehicleNo(order.getVehicleno())
                .pickupDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null)
                .liftingStatus(order.getLiftingStatus())
                .deliveryStatus(order.getDeliveryStatus())
                .breed(order.getBreed())
                .saleType(order.getOrdertype())
                .scaleType(order.getWeighmentType())
                .source(order.getSource())
                .plannedQuantity(order.getNoOfKgs() != null ? order.getNoOfKgs().doubleValue() : null)
                .farmerCode(order.getFarmercode())
                .farmerName(order.getFarmername())
                .startedAt(order.getStartedDate() != null ? order.getStartedDate().format(DATE_TIME_FORMATTER) : null)
                .deliveryOrders(deliveryOrders)
                .build();
    }
    @SuppressWarnings("unchecked")
    private List<BirdsWeighmentEntity_1> fetchWeighmentsByNumericScheduleNos(List<Long> scheduleNos) {
        if (scheduleNos == null || scheduleNos.isEmpty()) {
            return Collections.emptyList();
        }
        List<BirdsWeighmentEntity_1> results = new ArrayList<>();
        for (int i = 0; i < scheduleNos.size(); i += 999) {
            List<Long> batch = scheduleNos.subList(i, Math.min(i + 999, scheduleNos.size()));
            results.addAll(entityManager.createNativeQuery(
                            "SELECT * FROM SUG_MAI_BIRDS_WEIGHMENT WHERE SCHEDULE_NO IN (:nos)",
                            BirdsWeighmentEntity_1.class)
                    .setParameter("nos", batch)
                    .getResultList());
        }
        return results;
    }

    private String resolveScheduleNo(SugMaiBirdsLiftingOrder order) {
        if (StringUtils.hasText(order.getErpindentid())) {
            return order.getErpindentid().trim();
        }
        return order.getMobileOrderNo() != null ? String.valueOf(order.getMobileOrderNo()) : null;
    }

    private <T, K> List<T> findByFieldIn(Class<T> entityClass, String fieldName, Collection<K> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        List<K> keyList = new ArrayList<>(keys);
        List<T> results = new ArrayList<>();
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        for (int i = 0; i < keyList.size(); i += 999) {
            List<K> batch = keyList.subList(i, Math.min(i + 999, keyList.size()));
            CriteriaQuery<T> cq = cb.createQuery(entityClass);
            Root<T> root = cq.from(entityClass);
            cq.select(root).where(root.get(fieldName).in(batch));
            results.addAll(entityManager.createQuery(cq).getResultList());
        }
        return results;
    }

    private Map<String, String> resolveCustomerNames(Set<String> customerCodes) {
        if (customerCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        List<HzCustAccount> accounts = hzCustAccountRepository.findByAccountNumberIn(customerCodes);
        Set<BigDecimal> partyIds = accounts.stream()
                .map(HzCustAccount::getPartyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<BigDecimal, String> partyNameMap = partyIds.isEmpty()
                ? Collections.emptyMap()
                : hzPartyRepository.findAllById(partyIds).stream()
                .collect(Collectors.toMap(
                        HzParty::getPartyId,
                        HzParty::getPartyName,
                        (existing, replacement) -> existing
                ));

        return accounts.stream()
                .filter(acc -> acc.getAccountNumber() != null && acc.getPartyId() != null)
                .collect(Collectors.toMap(
                        HzCustAccount::getAccountNumber,
                        acc -> partyNameMap.getOrDefault(acc.getPartyId(), acc.getAccountNumber()),
                        (existing, replacement) -> existing
                ));
    }

    private List<SugMaiRetailOrderDtl> findMatchingRetailDetails(
            SugMaiBirdsLiftingOrder order,
            List<SugMaiRetailOrderHdr> headers,
            Map<BigDecimal, List<SugMaiRetailOrderDtl>> detailsByHeaderId,
            Set<BigDecimal> usedHeaderIds) {

        if (order.getBranchcode() == null || order.getVehicleno() == null || order.getOrderRequestDate() == null) {
            return Collections.emptyList();
        }

        for (SugMaiRetailOrderHdr hdr : headers) {
            if (hdr.getHeaderId() == null || usedHeaderIds.contains(hdr.getHeaderId())) {
                continue;
            }
            if (!order.getBranchcode().equalsIgnoreCase(hdr.getBrBranchCode())) {
                continue;
            }
            if (!order.getVehicleno().equalsIgnoreCase(hdr.getVehicleNo())) {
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

            List<SugMaiRetailOrderDtl> dtls = detailsByHeaderId.getOrDefault(hdr.getHeaderId(), Collections.emptyList());
            if (dtls.isEmpty()) {
                continue;
            }

            if (order.getNoOfKgs() != null) {
                double totalDtlWeight = dtls.stream()
                        .map(SugMaiRetailOrderDtl::getWeight)
                        .filter(Objects::nonNull)
                        .mapToDouble(BigDecimal::doubleValue)
                        .sum();
                if (Math.abs(totalDtlWeight - order.getNoOfKgs().doubleValue()) > 0.01) {
                    continue;
                }
            }

            usedHeaderIds.add(hdr.getHeaderId());
            return dtls;
        }
        return Collections.emptyList();
    }
    private NewScheduleItemDTO mapRetailDetailToDTO(
            SugMaiBirdsLiftingOrder order,
            SugMaiRetailOrderDtl dtl,
            Map<Long, String> branchNameMap,
            Map<String, String> supervisorNameMap,
            Map<String, String> externalCustomerNameMap) {

        NewScheduleItemDTO dto = new NewScheduleItemDTO();
        dto.setScheduleNo(order.getErpindentid());

        Long bId = order.getBranchid() != null ? order.getBranchid().longValue() : null;
        dto.setBranchName(bId != null ? branchNameMap.getOrDefault(bId, order.getBranchcode()) : order.getBranchcode());

        dto.setCustomerNameInternal(order.getCusName());
        String custCode = dtl.getCustomerCode();
        dto.setCustomerNameExternal(
                custCode != null ? externalCustomerNameMap.getOrDefault(custCode, custCode) : null);

        dto.setVehicleNo(order.getVehicleno());
        dto.setDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null);
        dto.setLiftingStatus(order.getLiftingStatus());
        dto.setDeliveryStatus(dtl.getDelvStatus() != null ? dtl.getDelvStatus() : order.getDeliveryStatus());
        dto.setBreed(order.getBreed());

        dto.setQuantity(dtl.getQuantity() != null ? dtl.getQuantity().doubleValue() : null);
        dto.setWeight(dtl.getWeight() != null ? dtl.getWeight().doubleValue() : null);

        String empCode = order.getMobileuserempid();
        dto.setSupervisorName(empCode != null ? supervisorNameMap.getOrDefault(empCode.trim(), empCode) : null);

        return dto;
    }

    private NewScheduleItemDTO mapOrderToDTO(
            SugMaiBirdsLiftingOrder order,
            List<BirdsWeighmentEntity_1> weighments,
            Map<Long, String> branchNameMap,
            Map<String, String> supervisorNameMap) {

        NewScheduleItemDTO dto = new NewScheduleItemDTO();
        dto.setScheduleNo(resolveScheduleNo(order));

        Long bId = order.getBranchid() != null ? order.getBranchid().longValue() : null;
        dto.setBranchName(bId != null ? branchNameMap.getOrDefault(bId, order.getBranchcode()) : order.getBranchcode());

        BirdsWeighmentEntity_1 firstWm = (weighments != null && !weighments.isEmpty()) ? weighments.get(0) : null;

        boolean isRetail = "RETAIL".equalsIgnoreCase(order.getSource());
        if (isRetail) {
            dto.setCustomerNameInternal(order.getCusName());
            dto.setDeliveryStatus(order.getDeliveryStatus());
        } else {
            String traderCode = (firstWm != null && StringUtils.hasText(firstWm.getCustomerCode()))
                    ? firstWm.getCustomerCode().trim()
                    : order.getCustomercode();
            String traderName = (firstWm != null && StringUtils.hasText(firstWm.getCustomerName()))
                    ? firstWm.getCustomerName().trim()
                    : order.getCusName();
            dto.setTraderCode(traderCode);
            dto.setTraderName(traderName);
        }

        if (weighments != null && !weighments.isEmpty()) {
            int totalBirds = weighments.stream()
                    .map(BirdsWeighmentEntity_1::getNoOfBirds)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .sum();
            BigDecimal totalNetWt = weighments.stream()
                    .map(BirdsWeighmentEntity_1::getNetWt)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            dto.setQuantity(totalBirds > 0
                    ? (double) totalBirds
                    : (order.getNoOfBirds() != null ? order.getNoOfBirds().doubleValue() : null));
            dto.setWeight(totalNetWt.compareTo(BigDecimal.ZERO) > 0
                    ? totalNetWt.doubleValue()
                    : (order.getNoOfKgs() != null ? order.getNoOfKgs().doubleValue() : null));
        } else {
            dto.setQuantity(order.getNoOfBirds() != null ? order.getNoOfBirds().doubleValue() : null);
            dto.setWeight(order.getNoOfKgs() != null ? order.getNoOfKgs().doubleValue() : null);
        }

        String vehicleNo = (firstWm != null && StringUtils.hasText(firstWm.getVehicleNo()))
                ? firstWm.getVehicleNo()
                : order.getVehicleno();
        dto.setVehicleNo(vehicleNo);

        dto.setDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null);
        dto.setLiftingStatus(order.getLiftingStatus());

        String breed = StringUtils.hasText(order.getBreed())
                ? order.getBreed()
                : (firstWm != null ? firstWm.getBirdType() : null);
        dto.setBreed(breed);

        String empCode = StringUtils.hasText(order.getMobileuserempid())
                ? order.getMobileuserempid().trim()
                : (firstWm != null && StringUtils.hasText(firstWm.getWmSupervisorCode())
                ? firstWm.getWmSupervisorCode().trim()
                : null);
        String supervisorName = (firstWm != null && StringUtils.hasText(firstWm.getWmSupervisorName()))
                ? firstWm.getWmSupervisorName()
                : (empCode != null ? supervisorNameMap.getOrDefault(empCode, empCode) : null);
        dto.setSupervisorName(supervisorName);

        return dto;
    }
}

