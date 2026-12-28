package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.dtos.CreateOfflineScheduleRequestDTO;
import com.suguna.weighment_api_service.offline.dtos.CreateOfflineScheduleResponseDTO;
import com.suguna.weighment_api_service.offline.dtos.OfflineDropdownItemDTO;
import com.suguna.weighment_api_service.offline.dtos.OfflineScheduleCustomerLineDTO;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsWeighment;
import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderDtl;
import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderHdr;
import com.suguna.weighment_api_service.offline.repository.OfflineBirdsLiftingOrderRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineBirdsWeighmentRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRetailOrderDtlRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRetailOrderHdrRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@ConditionalOnOfflineEnabled
public class OfflineScheduleCreationServiceImpl {

    private static final Set<String> ALLOWED_CATEGORIES = Set.of("RETAIL", "WHOLESALE", "BREEDER");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final OfflineBirdsLiftingOrderRepository liftingOrderRepo;
    private final OfflineBirdsWeighmentRepository weighmentRepo;
    private final OfflineRetailOrderHdrRepository retailHdrRepo;
    private final OfflineRetailOrderDtlRepository retailDtlRepo;
    private final JdbcTemplate offlineJdbc;

    public OfflineScheduleCreationServiceImpl(
            OfflineBirdsLiftingOrderRepository liftingOrderRepo,
            OfflineBirdsWeighmentRepository weighmentRepo,
            OfflineRetailOrderHdrRepository retailHdrRepo,
            OfflineRetailOrderDtlRepository retailDtlRepo,
            @Qualifier("offlineDataSource") DataSource offlineDataSource) {
        this.liftingOrderRepo = liftingOrderRepo;
        this.weighmentRepo = weighmentRepo;
        this.retailHdrRepo = retailHdrRepo;
        this.retailDtlRepo = retailDtlRepo;
        this.offlineJdbc = new JdbcTemplate(offlineDataSource);
    }

    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<OfflineDropdownItemDTO> getBranches() {
        String sql = """
                SELECT branch_id, branch_code, branch_name
                FROM tbl_organization
                WHERE disable_date IS NULL
                ORDER BY branch_name ASC
                """;
        return offlineJdbc.query(sql, (rs, rowNum) -> OfflineDropdownItemDTO.builder()
                .id(rs.getLong("branch_id"))
                .code(rs.getString("branch_code"))
                .name(rs.getString("branch_name"))
                .build());
    }

    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<OfflineDropdownItemDTO> getSupervisorsByBranch(Long branchId) {
        if (branchId == null) {
            throw new IllegalArgumentException("branchId is required");
        }
        String sql = """
                SELECT emp_code, emp_name, line_id
                FROM tbl_device_data
                WHERE organization_id = ?
                  AND UPPER(application) = 'BRO-WEIGHMENT'
                  AND UPPER(status) = 'A'
                ORDER BY emp_name ASC
                """;
        return offlineJdbc.query(sql, (rs, rowNum) -> OfflineDropdownItemDTO.builder()
                .code(rs.getString("emp_code"))
                .name(rs.getString("emp_name"))
                .extra(rs.getString("line_id"))
                .build(), branchId);
    }

    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<OfflineDropdownItemDTO> getCustomers(String search) {
        if (StringUtils.hasText(search)) {
            String keyword = "%" + search.trim().toLowerCase() + "%";
            String sql = """
                    SELECT cust_account_id, account_number, party_name
                    FROM tbl_cust_parties
                    WHERE LOWER(account_number) LIKE ?
                       OR LOWER(party_name) LIKE ?
                    ORDER BY party_name ASC
                    LIMIT 100
                    """;
            return offlineJdbc.query(sql, (rs, rowNum) -> OfflineDropdownItemDTO.builder()
                    .id(rs.getLong("cust_account_id"))
                    .code(rs.getString("account_number"))
                    .name(rs.getString("party_name"))
                    .build(), keyword, keyword);
        }

        String sql = """
                SELECT cust_account_id, account_number, party_name
                FROM tbl_cust_parties
                ORDER BY party_name ASC
                LIMIT 200
                """;
        return offlineJdbc.query(sql, (rs, rowNum) -> OfflineDropdownItemDTO.builder()
                .id(rs.getLong("cust_account_id"))
                .code(rs.getString("account_number"))
                .name(rs.getString("party_name"))
                .build());
    }

    @Transactional("offlineTransactionManager")
    public CreateOfflineScheduleResponseDTO createOfflineSchedule(CreateOfflineScheduleRequestDTO request) {
        validateRequest(request);

        String category = request.getOrderCategory().trim().toUpperCase();
        String branchCode = request.getBranchCode().trim().toUpperCase();
        String supervisorCode = request.getSupervisorEmpCode().trim();

        String branchName = lookupBranchName(branchCode);
        String supervisorName = lookupSupervisorName(supervisorCode);

        LocalDate schedDate = request.getScheduleDate() != null ? request.getScheduleDate() : LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime scheduleDateTime = LocalDateTime.of(
                schedDate, LocalTime.of(now.getHour(), now.getMinute(), now.getSecond()));

        if ("WHOLESALE".equals(category)) {
            return createWholesaleSchedule(
                    request, category, branchCode, branchName, supervisorCode, supervisorName, scheduleDateTime, now);
        }

        return createRetailSchedule(
                request, category, branchCode, branchName, supervisorCode, supervisorName, scheduleDateTime, now);
    }

    // =========================================================================
    // RETAIL FLOW (1 Parent Lifting Order + 1 Weighment + Retail Hdr & Dtl)
    // =========================================================================
    private CreateOfflineScheduleResponseDTO createRetailSchedule(
            CreateOfflineScheduleRequestDTO request,
            String category,
            String branchCode,
            String branchName,
            String supervisorCode,
            String supervisorName,
            LocalDateTime scheduleDateTime,
            LocalDateTime now) {

        BigDecimal computedTotalWeight = BigDecimal.ZERO;
        int computedTotalQuantity = 0;

        for (OfflineScheduleCustomerLineDTO line : request.getCustomers()) {
            computedTotalWeight = computedTotalWeight.add(line.getWeight());
            computedTotalQuantity += line.getQuantity();
        }

        String combinedVehicles = request.getCustomers().stream()
                .map(c -> c.getVehicleNo().trim().toUpperCase())
                .distinct()
                .collect(Collectors.joining(","));

        // Resolve Internal Customer Code & Name
        String internalCustCode = StringUtils.hasText(request.getInternalCustomerCode())
                ? request.getInternalCustomerCode().trim()
                : (request.getCustomers().size() == 1 ? request.getCustomers().get(0).getCustomerCode().trim() : null);

        String internalCustName = StringUtils.hasText(request.getInternalCustomerName())
                ? request.getInternalCustomerName().trim()
                : (internalCustCode != null ? lookupCustomerName(internalCustCode) : null);

        // 1. Save parent schedule row in tbl_birds_lifting_order so PostgreSQL generates temp_id
        OfflineBirdsLiftingOrder savedOrder = saveLiftingOrder(
                request,
                category,
                branchCode,
                supervisorCode,
                combinedVehicles,
                internalCustCode,
                internalCustName,
                computedTotalWeight,
                computedTotalQuantity,
                scheduleDateTime,
                now);

        String offIndentId = savedOrder.getOffIndentId();

        // 2. Insert 1 unique row into tbl_birds_weighment with off_scheduleno = offIndentId & Internal Customer only
        saveWeighmentRow(
                request,
                offIndentId,
                category,
                branchCode,
                branchName,
                supervisorCode,
                supervisorName,
                combinedVehicles,
                internalCustCode,
                internalCustName,
                computedTotalWeight,
                computedTotalQuantity,
                scheduleDateTime,
                now);

        // 3. Group external customer lines by vehicleNo and save tbl_retail_order_hdr & tbl_retail_order_dtl
        Map<String, List<OfflineScheduleCustomerLineDTO>> linesByVehicle = request.getCustomers().stream()
                .collect(Collectors.groupingBy(
                        line -> line.getVehicleNo().trim().toUpperCase(),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        long nextHeaderId = retailHdrRepo.findMaxHeaderId() + 1;
        long nextLineId = retailDtlRepo.findMaxLineId() + 1;

        for (Map.Entry<String, List<OfflineScheduleCustomerLineDTO>> entry : linesByVehicle.entrySet()) {
            String vehicleNo = entry.getKey();
            long currentHeaderId = nextHeaderId++;

            OfflineRetailOrderHdr hdr = new OfflineRetailOrderHdr();
            hdr.setHeaderId(currentHeaderId);
            hdr.setReqHeaderId(savedOrder.getTempId());
            hdr.setBrBranchCode(branchCode);
            hdr.setVehicleNo(vehicleNo);
            hdr.setTransDate(scheduleDateTime);
            hdr.setCreationDate(scheduleDateTime);
            hdr.setRefSource("OFFLINE");
            hdr.setSyncAt(now);
            retailHdrRepo.save(hdr);

            for (OfflineScheduleCustomerLineDTO line : entry.getValue()) {
                OfflineRetailOrderDtl dtl = new OfflineRetailOrderDtl();
                dtl.setLineId(nextLineId++);
                dtl.setHeaderId(currentHeaderId);
                dtl.setCustomerCode(line.getCustomerCode().trim());
                dtl.setWeight(line.getWeight());
                dtl.setQuantity(BigDecimal.valueOf(line.getQuantity()));
                dtl.setDelvStatus("PENDING");
                dtl.setRefSource("OFFLINE");
                dtl.setSyncAt(now);
                retailDtlRepo.save(dtl);
            }
        }

        log.info("Created offline {} schedule (offIndentId={}, offScheduleNo={}) for branch {} with {} external customer(s), totalWeight={}, totalQty={}",
                category, offIndentId, offIndentId, branchCode, request.getCustomers().size(),
                computedTotalWeight, computedTotalQuantity);

        return CreateOfflineScheduleResponseDTO.builder()
                .tempId(savedOrder.getTempId())
                .offIndentId(offIndentId)
                .orderCategory(category)
                .branchCode(branchCode)
                .supervisorEmpCode(supervisorCode)
                .scheduleDate(scheduleDateTime.format(DATE_TIME_FMT))
                .customerCount(request.getCustomers().size())
                .totalWeight(computedTotalWeight)
                .totalQuantity(computedTotalQuantity)
                .status("PENDING")
                .build();
    }

    // =========================================================================
    // WHOLESALE / TRADER FLOW (1 or Multiple Traders -> Direct Lifting Order + Weighment)
    // =========================================================================
    private CreateOfflineScheduleResponseDTO createWholesaleSchedule(
            CreateOfflineScheduleRequestDTO request,
            String category,
            String branchCode,
            String branchName,
            String supervisorCode,
            String supervisorName,
            LocalDateTime scheduleDateTime,
            LocalDateTime now) {

        BigDecimal grandTotalWeight = BigDecimal.ZERO;
        int grandTotalQuantity = 0;
        List<Long> createdTempIds = new ArrayList<>();
        List<String> createdOffIndentIds = new ArrayList<>();

        for (OfflineScheduleCustomerLineDTO line : request.getCustomers()) {
            String vehicleNo = line.getVehicleNo().trim().toUpperCase();
            String traderCode = line.getCustomerCode().trim();
            String traderName = lookupTraderName(traderCode);
            BigDecimal lineWeight = line.getWeight();
            int lineQty = line.getQuantity();

            // 1. Save Lifting Order directly with Trader (no Retail Hdr/Dtl)
            OfflineBirdsLiftingOrder savedOrder = saveLiftingOrder(
                    request,
                    category,
                    branchCode,
                    supervisorCode,
                    vehicleNo,
                    traderCode,
                    traderName,
                    lineWeight,
                    lineQty,
                    scheduleDateTime,
                    now);

            String offIndentId = savedOrder.getOffIndentId();

            // 2. Save matching row in tbl_birds_weighment with off_scheduleno = offIndentId
            saveWeighmentRow(
                    request,
                    offIndentId,
                    category,
                    branchCode,
                    branchName,
                    supervisorCode,
                    supervisorName,
                    vehicleNo,
                    traderCode,
                    traderName,
                    lineWeight,
                    lineQty,
                    scheduleDateTime,
                    now);

            createdTempIds.add(savedOrder.getTempId());
            createdOffIndentIds.add(offIndentId);
            grandTotalWeight = grandTotalWeight.add(lineWeight);
            grandTotalQuantity += lineQty;
        }

        String joinedOffIndentIds = String.join(",", createdOffIndentIds);

        log.info("Created {} offline {} (trader) schedule(s) (offIndentIds={}) for branch {}, totalWeight={}, totalQty={}",
                createdTempIds.size(), category, joinedOffIndentIds, branchCode, grandTotalWeight, grandTotalQuantity);

        return CreateOfflineScheduleResponseDTO.builder()
                .tempId(createdTempIds.size() == 1 ? createdTempIds.get(0) : null)
                .offIndentId(joinedOffIndentIds)
                .orderCategory(category)
                .branchCode(branchCode)
                .supervisorEmpCode(supervisorCode)
                .scheduleDate(scheduleDateTime.format(DATE_TIME_FMT))
                .customerCount(request.getCustomers().size())
                .totalWeight(grandTotalWeight)
                .totalQuantity(grandTotalQuantity)
                .status("PENDING")
                .build();
    }

    // =========================================================================
    // SHARED HELPERS FOR LIFTING ORDER & WEIGHMENT
    // =========================================================================
    private OfflineBirdsLiftingOrder saveLiftingOrder(
            CreateOfflineScheduleRequestDTO request,
            String category,
            String branchCode,
            String supervisorCode,
            String vehicleNo,
            String customerCode,
            String customerName,
            BigDecimal weight,
            int quantity,
            LocalDateTime scheduleDateTime,
            LocalDateTime now) {

        OfflineBirdsLiftingOrder order = new OfflineBirdsLiftingOrder();
        order.setOffIndentId(null);
        order.setErpIndentId(null);
        order.setPostedFlag("N");
        order.setBranchId(request.getBranchId());
        order.setBranchCode(branchCode);
        order.setMobileUserEmpId(supervisorCode);
        order.setSource(category);
        order.setOrderType(category);
        order.setVehicleNo(vehicleNo);
        order.setNoOfKgs(weight);
        order.setNoOfBirds(quantity);
        order.setOrderRequestDate(scheduleDateTime);
        order.setCreationDate(scheduleDateTime);
        order.setDiCreationDate(scheduleDateTime);
        order.setLiftingStatus("PENDING");
        order.setDownloadFlag("N");
        order.setApplication("BRO-WEIGHMENT");
        order.setRefSource("OFFLINE");
        order.setSyncAt(now);
        order.setCustomerCode(customerCode);
        order.setCusName(customerName);

        if (StringUtils.hasText(request.getFarmerCode())) {
            order.setFarmerCode(request.getFarmerCode().trim());
        }
        if (StringUtils.hasText(request.getFarmerName())) {
            order.setFarmerName(request.getFarmerName().trim());
        }
        if (StringUtils.hasText(request.getBirdType())) {
            order.setBreed(request.getBirdType().trim());
        }

        OfflineBirdsLiftingOrder savedOrder = liftingOrderRepo.save(order);

        // Set off_indentid to the generated temp_id
        String offIndentId = String.valueOf(savedOrder.getTempId());
        savedOrder.setOffIndentId(offIndentId);
        return liftingOrderRepo.save(savedOrder);
    }

    private void saveWeighmentRow(
            CreateOfflineScheduleRequestDTO request,
            String offIndentId,
            String category,
            String branchCode,
            String branchName,
            String supervisorCode,
            String supervisorName,
            String vehicleNo,
            String customerCode,
            String customerName,
            BigDecimal weight,
            int quantity,
            LocalDateTime scheduleDateTime,
            LocalDateTime now) {

        Long maxTransId = offlineJdbc.queryForObject(
                "SELECT COALESCE(MAX(trans_id), 0) FROM tbl_birds_weighment", Long.class);
        long nextTransId = (maxTransId != null ? maxTransId : 0L) + 1;

        OfflineBirdsWeighment weighment = new OfflineBirdsWeighment();
        weighment.setOffScheduleNo(offIndentId);
        weighment.setScheduleNo(null);
        weighment.setTransId(nextTransId);
        weighment.setRefId(nextTransId);
        weighment.setDcDate(scheduleDateTime);
        weighment.setOrderDate(scheduleDateTime);
        weighment.setCreationDate(now);
        weighment.setBranchCode(branchCode);
        weighment.setBranchName(branchName);
        weighment.setCustomerCode(customerCode);
        weighment.setCustomerName(customerName);
        weighment.setVehicleNo(vehicleNo);
        weighment.setWmSupervisorCode(supervisorCode);
        weighment.setWmSupervisorName(supervisorName);
        weighment.setNetWt(weight);
        weighment.setNoOfBirds(quantity);
        weighment.setOrderedQty(BigDecimal.valueOf(quantity));
        if (quantity > 0) {
            weighment.setAvgWt(weight.divide(BigDecimal.valueOf(quantity), 3, RoundingMode.HALF_UP));
        }
        if (StringUtils.hasText(request.getFarmerCode())) {
            weighment.setFarmCode(request.getFarmerCode().trim());
        }
        if (StringUtils.hasText(request.getFarmerName())) {
            weighment.setFarmName(request.getFarmerName().trim());
        }
        if (StringUtils.hasText(request.getBirdType())) {
            weighment.setBirdType(request.getBirdType().trim());
        }
        weighment.setSource(category);
        weighment.setStatus("PENDING");
        weighment.setRefSource("OFFLINE");
        weighment.setSyncAt(now);
        weighmentRepo.save(weighment);
    }

    private String lookupBranchName(String branchCode) {
        List<String> results = offlineJdbc.query(
                "SELECT branch_name FROM tbl_organization WHERE branch_code = ? LIMIT 1",
                (rs, rowNum) -> rs.getString("branch_name"),
                branchCode);
        return results.isEmpty() ? null : results.get(0);
    }

    private String lookupSupervisorName(String empCode) {
        List<String> results = offlineJdbc.query(
                "SELECT emp_name FROM tbl_device_data WHERE TRIM(emp_code) = ? LIMIT 1",
                (rs, rowNum) -> rs.getString("emp_name"),
                empCode);
        return results.isEmpty() ? null : results.get(0);
    }

    private String lookupCustomerName(String accountNumber) {
        List<String> results = offlineJdbc.query(
                "SELECT party_name FROM tbl_cust_parties WHERE TRIM(account_number) = ? LIMIT 1",
                (rs, rowNum) -> rs.getString("party_name"),
                accountNumber);
        return results.isEmpty() ? null : results.get(0);
    }

    private String lookupTraderName(String traderCode) {
        List<String> results = offlineJdbc.query(
                "SELECT party_name FROM tbl_cust_parties WHERE TRIM(account_number) = ? LIMIT 1",
                (rs, rowNum) -> rs.getString("party_name"),
                traderCode);
        if (!results.isEmpty()) {
            return results.get(0);
        }
        if (traderCode.matches("\\d+")) {
            List<String> idResults = offlineJdbc.query(
                    "SELECT party_name FROM tbl_cust_parties WHERE cust_account_id = ? LIMIT 1",
                    (rs, rowNum) -> rs.getString("party_name"),
                    Long.parseLong(traderCode));
            if (!idResults.isEmpty()) {
                return idResults.get(0);
            }
        }
        return null;
    }

    private void validateRequest(CreateOfflineScheduleRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        if (!StringUtils.hasText(request.getOrderCategory())
                || !ALLOWED_CATEGORIES.contains(request.getOrderCategory().trim().toUpperCase())) {
            throw new IllegalArgumentException("orderCategory must be one of: RETAIL, WHOLESALE, BREEDER");
        }
        if (request.getBranchId() == null || !StringUtils.hasText(request.getBranchCode())) {
            throw new IllegalArgumentException("branchId and branchCode are required");
        }
        if (!StringUtils.hasText(request.getSupervisorEmpCode())) {
            throw new IllegalArgumentException("supervisorEmpCode is required");
        }
        if (request.getCustomers() == null || request.getCustomers().isEmpty()) {
            throw new IllegalArgumentException("At least one customer line is required");
        }

        for (int i = 0; i < request.getCustomers().size(); i++) {
            OfflineScheduleCustomerLineDTO line = request.getCustomers().get(i);
            int rowNum = i + 1;
            if (!StringUtils.hasText(line.getCustomerCode())) {
                throw new IllegalArgumentException("Customer code is required on row " + rowNum);
            }
            if (!StringUtils.hasText(line.getVehicleNo())) {
                throw new IllegalArgumentException("Vehicle number is required on row " + rowNum);
            }
            if (line.getWeight() == null || line.getWeight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Weight must be greater than 0 on row " + rowNum);
            }
            if (line.getQuantity() == null || line.getQuantity() <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than 0 on row " + rowNum);
            }
        }
    }
}
