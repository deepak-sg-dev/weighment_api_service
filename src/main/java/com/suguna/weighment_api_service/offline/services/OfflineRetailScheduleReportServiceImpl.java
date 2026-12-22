package com.suguna.weighment_api_service.offline.services;

import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.suguna.weighment_api_service.admin.dtos.requests.RetailScheduleFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.RetailScheduleReportResponse;
import com.suguna.weighment_api_service.admin.services.RetailScheduleReport_1Service;
import com.suguna.weighment_api_service.admin.utils.CommonPdfPageEvent;
import com.suguna.weighment_api_service.admin.utils.PdfTableUtil;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.*;
import com.suguna.weighment_api_service.offline.repository.OfflineRetailScheduleReportRepository;
import com.suguna.weighment_api_service.offline.specifications.OfflineReportScheduleSpecification;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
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

@Slf4j
@Service("offlineRetailScheduleReportService")
@ConditionalOnOfflineEnabled
@RequiredArgsConstructor
public class OfflineRetailScheduleReportServiceImpl implements RetailScheduleReport_1Service {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter DOWNLOAD_TIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    private static final int IN_LIMIT = 999;

    private final OfflineRetailScheduleReportRepository scheduleRepo;

    @PersistenceContext(unitName = "offline")
    private EntityManager offlineEntityManager;

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<RetailScheduleReportResponse> getRetailScheduleReport(RetailScheduleFilterRequest filter) {
        if (filter.getFromDate() != null && filter.getToDate() != null
                && filter.getFromDate().isAfter(filter.getToDate())) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }

        long t0 = System.currentTimeMillis();

        // 1. Fetch base schedule entities (RETAIL source only)
        List<OfflineBirdsLiftingOrder> schedules =
                scheduleRepo.findAll(OfflineReportScheduleSpecification.withFilters(filter))
                        .stream()
                        .filter(s -> "RETAIL".equalsIgnoreCase(s.getSource()))
                        .toList();

        if (schedules.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Branch lookup map
        Set<String> branchCodes = schedules.stream()
                .map(OfflineBirdsLiftingOrder::getBranchCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, String> branchMap = findByFieldIn(OfflineOrganization.class, "branchCode", branchCodes).stream()
                .collect(Collectors.toMap(
                        OfflineOrganization::getBranchCode,
                        OfflineOrganization::getBranchName,
                        (a, b) -> a));

        // 3. Supervisor lookup map (preserves leading zeros like "039192")
        Set<String> empCodes = schedules.stream()
                .map(OfflineBirdsLiftingOrder::getMobileUserEmpId)
                .filter(Objects::nonNull)
                .map(val -> String.valueOf(val).trim())
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, String> supervisorMap = findByFieldIn(OfflineDeviceData.class, "empCode", empCodes).stream()
                .collect(Collectors.toMap(
                        d -> d.getEmpCode().trim(),
                        OfflineDeviceData::getEmpName,
                        (a, b) -> a));

        // 4. Retail orders lookup
        Set<String> erpIndentIds = schedules.stream()
                .map(OfflineBirdsLiftingOrder::getErpIndentId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, List<OfflineRetailOrderDtl>> retailOrderByIndentMap = loadRetailOrdersByIndent(erpIndentIds);

        // 5. Collect customer account numbers
        Set<String> accountNumbers = new HashSet<>();
        for (OfflineBirdsLiftingOrder s : schedules) {
            if (s.getCustomerCode() != null) {
                accountNumbers.add(s.getCustomerCode().trim());
            }
            List<OfflineRetailOrderDtl> dtls = retailOrderByIndentMap.get(s.getErpIndentId());
            if (dtls != null) {
                for (OfflineRetailOrderDtl d : dtls) {
                    if (StringUtils.hasText(d.getCustomerCode())) {
                        accountNumbers.add(d.getCustomerCode().trim());
                    }
                }
            }
        }

        // 6. Customer name & primary address lookup maps
        List<OfflineCustomerParty> custParties = findByFieldIn(OfflineCustomerParty.class, "accountNumber", accountNumbers);

        Map<String, OfflineCustomerParty> custPartyByNumber = custParties.stream()
                .filter(cp -> cp.getAccountNumber() != null)
                .collect(Collectors.toMap(OfflineCustomerParty::getAccountNumber, Function.identity(), (a, b) -> a));

        Set<Long> custAcctIds = custParties.stream()
                .map(OfflineCustomerParty::getCustAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> addressByCustAcctId = findByFieldIn(OfflineCustomerAddress.class, "custAccountId", custAcctIds)
                .stream()
                .filter(ca -> ca.getCustAccountId() != null && StringUtils.hasText(ca.getPrimaryAddress()))
                .collect(Collectors.toMap(
                        OfflineCustomerAddress::getCustAccountId,
                        OfflineCustomerAddress::getPrimaryAddress,
                        (a, b) -> a));

        // 7. Assemble final report rows
        List<RetailScheduleReportResponse> responseList = new ArrayList<>();
        for (OfflineBirdsLiftingOrder s : schedules) {
            String branchName = branchMap.get(s.getBranchCode());
            String supervisor = s.getMobileUserEmpId() != null
                    ? supervisorMap.get(String.valueOf(s.getMobileUserEmpId()).trim())
                    : null;
            String downloadLog = formatDownloadLog(s);
            String defaultCustCode = s.getCustomerCode() != null ? s.getCustomerCode().trim() : null;

            OfflineCustomerParty internalAcct = defaultCustCode != null ? custPartyByNumber.get(defaultCustCode) : null;
            String internalCustName = (internalAcct != null && StringUtils.hasText(internalAcct.getPartyName()))
                    ? internalAcct.getPartyName()
                    : s.getCusName();

            List<OfflineRetailOrderDtl> orders = retailOrderByIndentMap.get(s.getErpIndentId());
            if (orders == null || orders.isEmpty()) {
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
                for (OfflineRetailOrderDtl d : orders) {
                    String effCustCode = StringUtils.hasText(d.getCustomerCode()) ? d.getCustomerCode().trim() : defaultCustCode;
                    OfflineCustomerParty extAcct = effCustCode != null ? custPartyByNumber.get(effCustCode) : null;
                    String externalCustName = (extAcct != null && StringUtils.hasText(extAcct.getPartyName()))
                            ? extAcct.getPartyName()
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

        log.info("Offline RetailScheduleReport total time: {} ms (rows={})", (System.currentTimeMillis() - t0), responseList.size());
        return responseList;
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
                    "Schedule Date", "Branch Name", "Supervisor", "Farm Name",
                    "Customer Code", "Customer Name", "Customer Address",
                    "Weight", "Quantity", "Delivery Status", "Delivery Date",
                    "Download Log", "ERP Schedule Code", "Status"
            };

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(boldStyle);
            }

            for (RetailScheduleReportResponse d : list) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(d.getScheduleDate() != null ? d.getScheduleDate() : "");
                row.createCell(1).setCellValue(d.getBranchName() != null ? d.getBranchName() : "");
                row.createCell(2).setCellValue(d.getSupervisor() != null ? d.getSupervisor() : "");
                row.createCell(3).setCellValue(d.getFarmName() != null ? d.getFarmName() : "");
                row.createCell(4).setCellValue(d.getCustomerCode() != null ? d.getCustomerCode() : "");
                row.createCell(5).setCellValue(d.getCustomerName() != null ? d.getCustomerName() : "");
                row.createCell(6).setCellValue(d.getCustomerAddress() != null ? d.getCustomerAddress() : "");
                row.createCell(7).setCellValue(d.getWeight() != null ? d.getWeight().doubleValue() : 0.0);
                row.createCell(8).setCellValue(d.getQuantity() != null ? d.getQuantity().doubleValue() : 0.0);
                row.createCell(9).setCellValue(d.getDeliveryStatus() != null ? d.getDeliveryStatus() : "");
                row.createCell(10).setCellValue(d.getDeliveryDate() != null ? d.getDeliveryDate() : "");
                row.createCell(11).setCellValue(d.getDownloadLog() != null ? d.getDownloadLog() : "");
                row.createCell(12).setCellValue(d.getErpScheduleCode() != null ? d.getErpScheduleCode() : "");
                row.createCell(13).setCellValue(d.getStatus() != null ? d.getStatus() : "");
            }

            Row totalRow = sheet.createRow(rowIdx);
            org.apache.poi.ss.usermodel.Cell totalLbl = totalRow.createCell(6);
            totalLbl.setCellValue("TOTAL");
            totalLbl.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalWtCell = totalRow.createCell(7);
            totalWtCell.setCellValue(totalWeight.doubleValue());
            totalWtCell.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalQtyCell = totalRow.createCell(8);
            totalQtyCell.setCellValue(totalQuantity.doubleValue());
            totalQtyCell.setCellStyle(boldStyle);

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());

        } catch (IOException e) {
            log.error("Error while generating Offline Retail Schedule Excel Report", e);
            throw new RuntimeException("Error while generating Offline Retail Schedule Excel Report", e);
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
            table.setWidths(new float[]{2.3f, 2.2f, 2.8f, 2.5f, 1.8f, 3.2f, 3.8f, 1.5f, 1.5f, 1.8f, 2.1f, 2.6f, 2.0f, 1.6f});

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
            table.addCell(PdfTableUtil.headerCellLeft("ERP Schedule Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Status"));

            Color evenBg = new Color(250, 250, 250);
            Color oddBg = Color.WHITE;

            for (int i = 0; i < list.size(); i++) {
                RetailScheduleReportResponse d = list.get(i);
                Color rowBg = (i % 2 == 0) ? evenBg : oddBg;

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
                table.addCell(PdfTableUtil.dataCell(d.getErpScheduleCode(), rowBg));
                table.addCell(PdfTableUtil.dataCell(d.getStatus(), rowBg));
            }

            Color totalBg = new Color(240, 240, 240);
            PdfPCell totalLabel = PdfTableUtil.dataCell("TOTAL", totalBg);
            totalLabel.setColspan(7);
            table.addCell(totalLabel);

            table.addCell(PdfTableUtil.dataCellRight(totalWeight.toPlainString(), totalBg));
            table.addCell(PdfTableUtil.dataCellRight(totalQuantity.toPlainString(), totalBg));

            PdfPCell remainingSpacer = PdfTableUtil.dataCell("", totalBg);
            remainingSpacer.setColspan(5);
            table.addCell(remainingSpacer);

            document.add(table);
            document.close();

        } catch (Exception e) {
            log.error("Error while generating Offline Retail Schedule PDF Report", e);
            throw new RuntimeException("Error while generating Offline Retail Schedule PDF Report", e);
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
        CriteriaBuilder cb = offlineEntityManager.getCriteriaBuilder();

        for (int i = 0; i < keyList.size(); i += IN_LIMIT) {
            List<K> batch = keyList.subList(i, Math.min(i + IN_LIMIT, keyList.size()));
            CriteriaQuery<T> cq = cb.createQuery(entityClass);
            Root<T> root = cq.from(entityClass);
            cq.select(root).where(root.get(fieldName).in(batch));
            results.addAll(offlineEntityManager.createQuery(cq).getResultList());
        }
        return results;
    }

    private Map<String, List<OfflineRetailOrderDtl>> loadRetailOrdersByIndent(Set<String> erpIndentIds) {
        if (erpIndentIds == null || erpIndentIds.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfflineOeOrderLine> oeLines = findByFieldIn(OfflineOeOrderLine.class, "attribute2", erpIndentIds);
        if (oeLines.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<Long> oeHeaderIds = oeLines.stream()
                .map(OfflineOeOrderLine::getHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<OfflineOeOrderHeader> oeHeaders = findByFieldIn(OfflineOeOrderHeader.class, "headerId", oeHeaderIds);
        if (oeHeaders.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Long> reqHdrIdByOeHdrId = new HashMap<>();
        Set<Long> reqHeaderIds = new HashSet<>();
        for (OfflineOeOrderHeader oh : oeHeaders) {
            if (oh.getSourceDocumentId() != null) {
                reqHdrIdByOeHdrId.put(oh.getHeaderId(), oh.getSourceDocumentId());
                reqHeaderIds.add(oh.getSourceDocumentId());
            }
        }

        if (reqHeaderIds.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfflineRetailOrderHdr> hdrs = findByFieldIn(OfflineRetailOrderHdr.class, "reqHeaderId", reqHeaderIds);
        if (hdrs.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Long> retailHdrIdByReqHdrId = hdrs.stream()
                .filter(h -> h.getReqHeaderId() != null)
                .collect(Collectors.toMap(OfflineRetailOrderHdr::getReqHeaderId, OfflineRetailOrderHdr::getHeaderId, (a, b) -> a));

        Map<Long, Long> retailHdrIdByOeHdrId = new HashMap<>();
        for (Map.Entry<Long, Long> entry : reqHdrIdByOeHdrId.entrySet()) {
            Long retailHdrId = retailHdrIdByReqHdrId.get(entry.getValue());
            if (retailHdrId != null) {
                retailHdrIdByOeHdrId.put(entry.getKey(), retailHdrId);
            }
        }

        if (retailHdrIdByOeHdrId.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfflineRetailOrderDtl> dtls = findByFieldIn(
                OfflineRetailOrderDtl.class, "headerId", new HashSet<>(retailHdrIdByOeHdrId.values()));

        Map<Long, List<OfflineRetailOrderDtl>> dtlsByRetailHdrId = dtls.stream()
                .collect(Collectors.groupingBy(OfflineRetailOrderDtl::getHeaderId));

        Map<String, List<OfflineRetailOrderDtl>> result = new HashMap<>();
        for (OfflineOeOrderLine line : oeLines) {
            if (StringUtils.hasText(line.getAttribute2())) {
                Long retailHdrId = retailHdrIdByOeHdrId.get(line.getHeaderId());
                List<OfflineRetailOrderDtl> matchedDtls = dtlsByRetailHdrId.get(retailHdrId);
                if (matchedDtls != null) {
                    result.computeIfAbsent(line.getAttribute2(), k -> new ArrayList<>()).addAll(matchedDtls);
                }
            }
        }
        return result;
    }

    private String formatDownloadLog(OfflineBirdsLiftingOrder schedule) {
        if ("Y".equalsIgnoreCase(schedule.getDownloadFlag())) {
            if (schedule.getDownloadedDate() != null) {
                return "Downloaded on " + schedule.getDownloadedDate().format(DOWNLOAD_TIME_FMT);
            }
            return "Downloaded";
        }
        return "Not Downloaded";
    }
}
