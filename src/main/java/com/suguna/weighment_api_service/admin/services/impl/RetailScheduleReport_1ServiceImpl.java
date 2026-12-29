package com.suguna.weighment_api_service.admin.services.impl;

import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.suguna.weighment_api_service.admin.dtos.requests.RetailScheduleFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.RetailScheduleReportResponse;
import com.suguna.weighment_api_service.admin.entities.*;
import com.suguna.weighment_api_service.admin.repositories.RetailScheduleReport_1Repository;
import com.suguna.weighment_api_service.admin.repositories.SugMaiRetailOrderDtlRepository;
import com.suguna.weighment_api_service.admin.repositories.SugMaiRetailOrderHdrRepository;
import com.suguna.weighment_api_service.admin.services.RetailScheduleReport_1Service;
import com.suguna.weighment_api_service.admin.specifications.ReportScheduleSpecification_1;
import com.suguna.weighment_api_service.admin.utils.CommonPdfPageEvent;
import com.suguna.weighment_api_service.admin.utils.PdfTableUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service("onlineRetailScheduleReportService")
@RequiredArgsConstructor
public class RetailScheduleReport_1ServiceImpl implements RetailScheduleReport_1Service {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter DOWNLOAD_TIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    private static final int IN_LIMIT = 999;

    private final RetailScheduleReport_1Repository scheduleRepo;
    private final SugMaiRetailOrderHdrRepository retailHdrRepository;
    private final SugMaiRetailOrderDtlRepository retailDtlRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<RetailScheduleReportResponse> getRetailScheduleReport(RetailScheduleFilterRequest filter) {
        if (filter.getFromDate() != null && filter.getToDate() != null
                && filter.getFromDate().isAfter(filter.getToDate())) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }

        long t0 = System.currentTimeMillis();

        // 1. Fetch base schedule entities using indexed specification (RETAIL source only)
        List<BirdsLiftingOrderEntity_1> schedules =
                scheduleRepo.findAll(ReportScheduleSpecification_1.withFilters(filter))
                        .stream()
                        .filter(s -> "RETAIL".equalsIgnoreCase(s.getSource()))
                        .toList();

        long t1 = System.currentTimeMillis();
        log.info("RetailScheduleReport Step 1 (schedules={}) took {} ms", schedules.size(), (t1 - t0));

        if (schedules.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Branch lookup map
        Set<String> branchCodes = schedules.stream()
                .map(BirdsLiftingOrderEntity_1::getBranchCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, String> branchMap = findByFieldIn(OrganizationMvEntity_1.class, "branchCode", branchCodes).stream()
                .collect(Collectors.toMap(
                        OrganizationMvEntity_1::getBranchCode,
                        OrganizationMvEntity_1::getBranchName,
                        (a, b) -> a));

        // 3. Supervisor lookup map (preserves leading zeros like "039192")
        Set<String> empCodes = schedules.stream()
                .map(BirdsLiftingOrderEntity_1::getMobileUserEmpId)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.toSet());

        Map<String, String> supervisorMap = findByFieldIn(DeviceDataEntity_1.class, "empCode", empCodes).stream()
                .collect(Collectors.toMap(
                        d -> d.getEmpCode().trim(),
                        DeviceDataEntity_1::getEmpName,
                        (a, b) -> a));

        // 4. Fast Retail Headers & Details lookup via branchCode + vehicleNo
        Set<String> vehicleNos = schedules.stream()
                .map(BirdsLiftingOrderEntity_1::getVehicleNo)
                .filter(StringUtils::hasText)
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

        long t2 = System.currentTimeMillis();
        log.info("RetailScheduleReport Step 4 (retailHeaders={}) took {} ms", retailHeaders.size(), (t2 - t1));

        // 5. Collect all distinct customer account numbers
        Set<String> accountNumbers = new HashSet<>();
        for (BirdsLiftingOrderEntity_1 s : schedules) {
            if (s.getCustomerCode() != null) {
                accountNumbers.add(String.valueOf(s.getCustomerCode()));
            }
        }
        for (List<SugMaiRetailOrderDtl> dtls : detailsByHeaderId.values()) {
            for (SugMaiRetailOrderDtl d : dtls) {
                if (StringUtils.hasText(d.getCustomerCode())) {
                    accountNumbers.add(d.getCustomerCode().trim());
                }
            }
        }

        // 6. Customer name & primary address lookup maps
        List<CustomerAccountEntity_1> accounts = findByFieldIn(CustomerAccountEntity_1.class, "accountNumber", accountNumbers);

        Map<String, CustomerAccountEntity_1> accountByNumber = accounts.stream()
                .collect(Collectors.toMap(CustomerAccountEntity_1::getAccountNumber, Function.identity(), (a, b) -> a));

        Set<Long> partyIds = accounts.stream()
                .map(CustomerAccountEntity_1::getPartyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> partyNameMap = findByFieldIn(HzPartyEntity_1.class, "partyId", partyIds).stream()
                .collect(Collectors.toMap(HzPartyEntity_1::getPartyId, HzPartyEntity_1::getPartyName, (a, b) -> a));

        Map<Long, String> addressByCustAcctId = loadPrimaryAddresses(accounts);

        long t3 = System.currentTimeMillis();
        log.info("RetailScheduleReport Step 6 (customers={}) took {} ms", accounts.size(), (t3 - t2));

        // 7. Assemble final report rows
        Set<BigDecimal> usedHeaderIds = new HashSet<>();
        List<RetailScheduleReportResponse> responseList = new ArrayList<>();

        for (BirdsLiftingOrderEntity_1 s : schedules) {
            String branchName = branchMap.get(s.getBranchCode());
            String supervisor = StringUtils.hasText(s.getMobileUserEmpId())
                    ? supervisorMap.get(s.getMobileUserEmpId().trim())
                    : null;
            String downloadLog = formatDownloadLog(s);
            String defaultCustCode = s.getCustomerCode() != null ? String.valueOf(s.getCustomerCode()) : null;

            CustomerAccountEntity_1 internalAcct = defaultCustCode != null ? accountByNumber.get(defaultCustCode) : null;
            String internalCustName = (internalAcct != null && partyNameMap.get(internalAcct.getPartyId()) != null)
                    ? partyNameMap.get(internalAcct.getPartyId())
                    : s.getCusName();

            List<SugMaiRetailOrderDtl> orders = findMatchingRetailDetails(
                    s, retailHeaders, detailsByHeaderId, usedHeaderIds);

            if (orders.isEmpty()) {
                String custAddr = internalAcct != null ? addressByCustAcctId.get(internalAcct.getCustAccountId()) : null;

                responseList.add(RetailScheduleReportResponse.builder()
                        .scheduleDate(s.getCreationDate() != null ? s.getCreationDate().format(DATE_TIME_FMT) : null)
                        .branchName(branchName)
                        .supervisor(supervisor)
                        .farmName(s.getFarmerName())
                        .customerCode(defaultCustCode)
                        .customerName(internalCustName)
                        .internalCustomerName(internalCustName)
                        .externalCustomerName(null)
                        .customerAddress(custAddr)
                        .weight(null)
                        .quantity(null)
                        .deliveryStatus(s.getDeliveryStatus())
                        .deliveryDate(null)
                        .downloadLog(downloadLog)
                        .scheduleCode(s.getErpIndentId())
                        .erpScheduleCode(s.getErpIndentId())
                        .npickScheduleCode(s.getErpIndentId())
                        .status(s.getLiftingStatus())
                        .build());
            } else {
                for (SugMaiRetailOrderDtl d : orders) {
                    String effCustCode = StringUtils.hasText(d.getCustomerCode()) ? d.getCustomerCode().trim() : defaultCustCode;
                    CustomerAccountEntity_1 extAcct = effCustCode != null ? accountByNumber.get(effCustCode) : null;
                    String externalCustName = (extAcct != null && partyNameMap.get(extAcct.getPartyId()) != null)
                            ? partyNameMap.get(extAcct.getPartyId())
                            : effCustCode;
                    String custAddr = extAcct != null
                            ? addressByCustAcctId.get(extAcct.getCustAccountId())
                            : (internalAcct != null ? addressByCustAcctId.get(internalAcct.getCustAccountId()) : null);

                    String lineDeliveryStatus = StringUtils.hasText(d.getDelvStatus())
                            ? d.getDelvStatus()
                            : s.getDeliveryStatus();
                    String lineStatus = StringUtils.hasText(d.getDelvStatus())
                            ? d.getDelvStatus()
                            : s.getLiftingStatus();
                    LocalDateTime delvTime = d.getDelvEndDt() != null ? d.getDelvEndDt() : d.getDelvStartDt();

                    responseList.add(RetailScheduleReportResponse.builder()
                            .scheduleDate(s.getCreationDate() != null ? s.getCreationDate().format(DATE_TIME_FMT) : null)
                            .branchName(branchName)
                            .supervisor(supervisor)
                            .farmName(s.getFarmerName())
                            .customerCode(effCustCode)
                            .customerName(externalCustName)
                            .internalCustomerName(internalCustName)
                            .externalCustomerName(externalCustName)
                            .customerAddress(custAddr)
                            .weight(d.getWeight())
                            .quantity(d.getQuantity())
                            .deliveryStatus(lineDeliveryStatus)
                            .deliveryDate(delvTime != null ? delvTime.format(DOWNLOAD_TIME_FMT) : null)
                            .downloadLog(downloadLog)
                            .scheduleCode(s.getErpIndentId())
                            .erpScheduleCode(s.getErpIndentId())
                            .npickScheduleCode(s.getErpIndentId())
                            .status(lineStatus)
                            .build());
                }
            }
        }

        log.info("RetailScheduleReport total time: {} ms (rows={})", (System.currentTimeMillis() - t0), responseList.size());
        return responseList;
    }

    private List<SugMaiRetailOrderDtl> findMatchingRetailDetails(
            BirdsLiftingOrderEntity_1 order,
            List<SugMaiRetailOrderHdr> headers,
            Map<BigDecimal, List<SugMaiRetailOrderDtl>> detailsByHeaderId,
            Set<BigDecimal> usedHeaderIds) {

        LocalDateTime refDate = order.getOrderRequestDate() != null
                ? order.getOrderRequestDate()
                : order.getCreationDate();

        if (!StringUtils.hasText(order.getBranchCode()) || !StringUtils.hasText(order.getVehicleNo()) || refDate == null) {
            return Collections.emptyList();
        }

        for (SugMaiRetailOrderHdr hdr : headers) {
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
                    || !hdr.getTransDate().toLocalDate().equals(refDate.toLocalDate())) {
                continue;
            }
            if (hdr.getCreationDate() != null) {
                long diffSeconds = Math.abs(
                        Duration.between(hdr.getCreationDate(), refDate).getSeconds());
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

    @Override
    public ByteArrayInputStream exportRetailScheduleToExcel(
            List<RetailScheduleReportResponse> list,
            RetailScheduleFilterRequest filter) {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Retail Schedule Report");
            int rowIdx = 0;

            org.apache.poi.ss.usermodel.Font boldFont = workbook.createFont();
            boldFont.setBold(true);

            CellStyle boldStyle = workbook.createCellStyle();
            boldStyle.setFont(boldFont);

            Row titleRow = sheet.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("RETAIL SCHEDULE REPORT");
            titleCell.setCellStyle(boldStyle);

            if (filter != null && filter.getFromDate() != null && filter.getToDate() != null) {
                Row periodRow = sheet.createRow(rowIdx++);
                periodRow.createCell(0).setCellValue(
                        "Period: " + filter.getFromDate().format(DATE_FMT)
                                + " to " + filter.getToDate().format(DATE_FMT)
                );
            }

            rowIdx++;

            BigDecimal totalWeight = list.stream()
                    .map(RetailScheduleReportResponse::getWeight)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalQuantity = list.stream()
                    .map(RetailScheduleReportResponse::getQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Row summaryHeader = sheet.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell sumHdrCell = summaryHeader.createCell(0);
            sumHdrCell.setCellValue("Summary");
            sumHdrCell.setCellStyle(boldStyle);

            Row summaryRow = sheet.createRow(rowIdx++);
            summaryRow.createCell(0).setCellValue("Total Records");
            summaryRow.createCell(1).setCellValue(list.size());
            summaryRow.createCell(2).setCellValue("Total Weight");
            summaryRow.createCell(3).setCellValue(totalWeight.doubleValue());
            summaryRow.createCell(4).setCellValue("Total Quantity");
            summaryRow.createCell(5).setCellValue(totalQuantity.doubleValue());

            rowIdx++;

            String[] headers = {
                    "Schedule No", "Schedule Date", "Branch Name", "Supervisor", "Farm Name",
                    "Customer Code", "Customer Name", "Customer Address",
                    "Weight", "Quantity", "Delivery Status", "Delivery Date",
                    "Download Log", "Status"
            };

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(boldStyle);
            }

            for (RetailScheduleReportResponse d : list) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(d.getErpScheduleCode() != null ? d.getErpScheduleCode() : "");
                row.createCell(1).setCellValue(d.getScheduleDate() != null ? d.getScheduleDate() : "");
                row.createCell(2).setCellValue(d.getBranchName() != null ? d.getBranchName() : "");
                row.createCell(3).setCellValue(d.getSupervisor() != null ? d.getSupervisor() : "");
                row.createCell(4).setCellValue(d.getFarmName() != null ? d.getFarmName() : "");
                row.createCell(5).setCellValue(d.getCustomerCode() != null ? d.getCustomerCode() : "");
                row.createCell(6).setCellValue(d.getCustomerName() != null ? d.getCustomerName() : "");
                row.createCell(7).setCellValue(d.getCustomerAddress() != null ? d.getCustomerAddress() : "");
                row.createCell(8).setCellValue(d.getWeight() != null ? d.getWeight().doubleValue() : 0.0);
                row.createCell(9).setCellValue(d.getQuantity() != null ? d.getQuantity().doubleValue() : 0.0);
                row.createCell(10).setCellValue(d.getDeliveryStatus() != null ? d.getDeliveryStatus() : "");
                row.createCell(11).setCellValue(d.getDeliveryDate() != null ? d.getDeliveryDate() : "");
                row.createCell(12).setCellValue(d.getDownloadLog() != null ? d.getDownloadLog() : "");
                row.createCell(13).setCellValue(d.getStatus() != null ? d.getStatus() : "");
            }

            Row totalRow = sheet.createRow(rowIdx);
            org.apache.poi.ss.usermodel.Cell totalLbl = totalRow.createCell(7);
            totalLbl.setCellValue("TOTAL");
            totalLbl.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalWtCell = totalRow.createCell(8);
            totalWtCell.setCellValue(totalWeight.doubleValue());
            totalWtCell.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalQtyCell = totalRow.createCell(9);
            totalQtyCell.setCellValue(totalQuantity.doubleValue());
            totalQtyCell.setCellStyle(boldStyle);

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());

        } catch (IOException e) {
            log.error("Error while generating Retail Schedule Excel Report", e);
            throw new RuntimeException("Error while generating Retail Schedule Excel Report", e);
        }
    }

    @Override
    public ByteArrayInputStream exportRetailScheduleToPdf(
            List<RetailScheduleReportResponse> list,
            RetailScheduleFilterRequest filter) {

        Document document = new Document(PageSize.A4.rotate(), 10, 10, 12, 20);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);

            String subtitle = "";
            if (filter != null && filter.getFromDate() != null && filter.getToDate() != null) {
                subtitle = "Period: " + filter.getFromDate().format(DATE_FMT) + " to " + filter.getToDate().format(DATE_FMT);
            }

            writer.setPageEvent(new CommonPdfPageEvent("RETAIL SCHEDULE REPORT", subtitle));
            document.open();

            BigDecimal totalWeight = list.stream()
                    .map(RetailScheduleReportResponse::getWeight)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalQuantity = list.stream()
                    .map(RetailScheduleReportResponse::getQuantity)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            PdfPTable table = new PdfPTable(14);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.setSplitRows(false);
            table.setWidths(new float[]{
                    2.0f, // Schedule No
                    2.3f, // Schedule Date
                    2.2f, // Branch Name
                    2.8f, // Supervisor
                    2.5f, // Farm Name
                    1.8f, // Cust Code
                    3.2f, // Customer Name
                    3.8f, // Customer Address
                    1.5f, // Weight
                    1.5f, // Quantity
                    1.8f, // Delivery Status
                    2.1f, // Delivery Date
                    2.6f, // Download Log
                    1.6f  // Status
            });

            table.addCell(PdfTableUtil.headerCellLeft("Schedule No"));
            table.addCell(PdfTableUtil.headerCellLeft("Schedule Date"));
            table.addCell(PdfTableUtil.headerCellLeft("Branch Name"));
            table.addCell(PdfTableUtil.headerCellLeft("Supervisor"));
            table.addCell(PdfTableUtil.headerCellLeft("Farm Name"));
            table.addCell(PdfTableUtil.headerCellLeft("Cust Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Customer Name"));
            table.addCell(PdfTableUtil.headerCellLeft("Customer Address"));
            table.addCell(PdfTableUtil.headerCellRight("Weight"));
            table.addCell(PdfTableUtil.headerCellRight("Quantity"));
            table.addCell(PdfTableUtil.headerCellLeft("Delivery Status"));
            table.addCell(PdfTableUtil.headerCellLeft("Delivery Date"));
            table.addCell(PdfTableUtil.headerCellLeft("Download Log"));
            table.addCell(PdfTableUtil.headerCellLeft("Status"));

            Color evenBg = new Color(250, 250, 250);
            Color oddBg = Color.WHITE;

            for (int i = 0; i < list.size(); i++) {
                RetailScheduleReportResponse d = list.get(i);
                Color rowBg = (i % 2 == 0) ? evenBg : oddBg;

                table.addCell(PdfTableUtil.dataCell(d.getErpScheduleCode(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getScheduleDate(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getBranchName(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getSupervisor(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getFarmName(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getCustomerCode(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getCustomerName(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getCustomerAddress(), rowBg));
                table.addCell(PdfTableUtil.dataCellRight(d.getWeight() != null ? d.getWeight().toPlainString() : "0", rowBg));
                table.addCell(PdfTableUtil.dataCellRight(d.getQuantity() != null ? d.getQuantity().toPlainString() : "0", rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getDeliveryStatus(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getDeliveryDate(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getDownloadLog(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getStatus(), rowBg));
            }

            Color totalBg = new Color(240, 240, 240);
            PdfPCell totalLabel = PdfTableUtil.dataCell("TOTAL", totalBg);
            totalLabel.setColspan(8);
            table.addCell(totalLabel);

            table.addCell(PdfTableUtil.dataCellRight(totalWeight.toPlainString(), totalBg));
            table.addCell(PdfTableUtil.dataCellRight(totalQuantity.toPlainString(), totalBg));

            PdfPCell remainingSpacer = PdfTableUtil.dataCell("", totalBg);
            remainingSpacer.setColspan(4);
            table.addCell(remainingSpacer);

            document.add(table);
            document.close();

        } catch (Exception e) {
            log.error("Error while generating Retail Schedule PDF Report", e);
            throw new RuntimeException("Error while generating Retail Schedule PDF Report", e);
        }

        return new ByteArrayInputStream(out.toByteArray());
    }

    // ==================== JPA CRITERIA LOOKUP HELPERS ====================

    private <T, K> List<T> findByFieldIn(Class<T> entityClass, String fieldName, Collection<K> keys) {
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        List<K> keyList = new ArrayList<>(keys);
        List<T> results = new ArrayList<>();
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        for (int i = 0; i < keyList.size(); i += IN_LIMIT) {
            List<K> batch = keyList.subList(i, Math.min(i + IN_LIMIT, keyList.size()));
            CriteriaQuery<T> cq = cb.createQuery(entityClass);
            Root<T> root = cq.from(entityClass);
            cq.select(root).where(root.get(fieldName).in(batch));
            results.addAll(entityManager.createQuery(cq).getResultList());
        }
        return results;
    }

    private Map<Long, String> loadPrimaryAddresses(List<CustomerAccountEntity_1> accounts) {
        if (accounts.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<Long> custAcctIds = accounts.stream()
                .map(CustomerAccountEntity_1::getCustAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<HzCustAcctSiteEntity_1> sites = findByFieldIn(HzCustAcctSiteEntity_1.class, "custAccountId", custAcctIds).stream()
                .filter(s -> "A".equalsIgnoreCase(s.getStatus()))
                .toList();

        Set<Long> partySiteIds = sites.stream()
                .map(HzCustAcctSiteEntity_1::getPartySiteId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, Long> locationIdByPartySiteId = findByFieldIn(HzPartySiteEntity_1.class, "partySiteId", partySiteIds).stream()
                .filter(ps -> "Y".equalsIgnoreCase(ps.getIdentifyingAddressFlag()) && ps.getLocationId() != null)
                .collect(Collectors.toMap(HzPartySiteEntity_1::getPartySiteId, HzPartySiteEntity_1::getLocationId, (a, b) -> a));

        Map<Long, HzLocationEntity_1> locationById = findByFieldIn(HzLocationEntity_1.class, "locationId", new HashSet<>(locationIdByPartySiteId.values())).stream()
                .collect(Collectors.toMap(HzLocationEntity_1::getLocationId, Function.identity(), (a, b) -> a));

        Map<Long, String> addressByCustAcctId = new HashMap<>();
        for (HzCustAcctSiteEntity_1 site : sites) {
            if (addressByCustAcctId.containsKey(site.getCustAccountId())) {
                continue;
            }
            Long locId = locationIdByPartySiteId.get(site.getPartySiteId());
            HzLocationEntity_1 loc = locId != null ? locationById.get(locId) : null;
            if (loc != null) {
                String formatted = formatAddress(loc);
                if (StringUtils.hasText(formatted)) {
                    addressByCustAcctId.put(site.getCustAccountId(), formatted);
                }
            }
        }
        return addressByCustAcctId;
    }

    private String formatAddress(HzLocationEntity_1 loc) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(loc.getAddress1())) {
            sb.append(loc.getAddress1().trim());
        }
        if (StringUtils.hasText(loc.getAddress2())) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(loc.getAddress2().trim());
        }
        if (StringUtils.hasText(loc.getCity())) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(loc.getCity().trim());
        }
        return sb.toString().trim();
    }

    private String formatDownloadLog(BirdsLiftingOrderEntity_1 schedule) {
        if ("Y".equalsIgnoreCase(schedule.getDownloadFlag())) {
            if (schedule.getDownloadedDate() != null) {
                return "Downloaded on " + schedule.getDownloadedDate().format(DOWNLOAD_TIME_FMT);
            }
            return "Downloaded";
        }
        return "Not Downloaded";
    }
}
