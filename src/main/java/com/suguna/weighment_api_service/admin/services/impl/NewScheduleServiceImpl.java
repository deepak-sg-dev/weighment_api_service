package com.suguna.weighment_api_service.admin.services.impl;

import com.suguna.weighment_api_service.admin.dtos.responses.NewPaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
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
            String status) {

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
                        search),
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

        // 2. Lookup Supervisor Names
        Set<String> empCodes = content.stream()
                .map(SugMaiBirdsLiftingOrder::getMobileuserempid)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, String> supervisorNameMap = empCodes.isEmpty()
                ? Collections.emptyMap()
                : supervisorRepository.findAllById(empCodes).stream()
                .collect(Collectors.toMap(
                        Supervisor::getEmpCode,
                        Supervisor::getEmpName,
                        (existing, replacement) -> existing
                ));

        // 3. Lookup Retail Headers & Details
        Set<String> branchCodes = content.stream()
                .map(SugMaiBirdsLiftingOrder::getBranchcode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> vehicleNos = content.stream()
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

        // 4. Lookup External Customer Names from HZ_CUST_ACCOUNTS + HZ_PARTIES
        Set<String> customerCodes = detailsByHeaderId.values().stream()
                .flatMap(List::stream)
                .map(SugMaiRetailOrderDtl::getCustomerCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, String> externalCustomerNameMap = resolveCustomerNames(customerCodes);

        // 5. Build Flat Response List
        Set<BigDecimal> usedHeaderIds = new HashSet<>();
        List<NewScheduleItemDTO> items = new ArrayList<>();

        for (SugMaiBirdsLiftingOrder order : content) {
            List<SugMaiRetailOrderDtl> matchedDetails = findMatchingRetailDetails(
                    order, retailHeaders, detailsByHeaderId, usedHeaderIds);

            if (!matchedDetails.isEmpty()) {
                for (SugMaiRetailOrderDtl dtl : matchedDetails) {
                    items.add(mapRetailDetailToDTO(
                            order, dtl, branchNameMap, supervisorNameMap, externalCustomerNameMap));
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
        dto.setSupervisorName(empCode != null ? supervisorNameMap.getOrDefault(empCode, empCode) : null);

        return dto;
    }

    private NewScheduleItemDTO mapOrderToDTO(
            SugMaiBirdsLiftingOrder order,
            Map<Long, String> branchNameMap,
            Map<String, String> supervisorNameMap) {

        NewScheduleItemDTO dto = new NewScheduleItemDTO();
        dto.setScheduleNo(order.getErpindentid());

        Long bId = order.getBranchid() != null ? order.getBranchid().longValue() : null;
        dto.setBranchName(bId != null ? branchNameMap.getOrDefault(bId, order.getBranchcode()) : order.getBranchcode());

        dto.setCustomerNameInternal(order.getCusName());
        dto.setCustomerNameExternal(null);

        dto.setQuantity(null);
        dto.setWeight(null);

        dto.setVehicleNo(order.getVehicleno());
        dto.setDate(order.getOrderRequestDate() != null ? order.getOrderRequestDate().format(DATE_TIME_FORMATTER) : null);
        dto.setLiftingStatus(order.getLiftingStatus());
        dto.setDeliveryStatus(order.getDeliveryStatus());
        dto.setBreed(order.getBreed());

        String empCode = order.getMobileuserempid();
        dto.setSupervisorName(empCode != null ? supervisorNameMap.getOrDefault(empCode, empCode) : null);

        return dto;
    }
}
