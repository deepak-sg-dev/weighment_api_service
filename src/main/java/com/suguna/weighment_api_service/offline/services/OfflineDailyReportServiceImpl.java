package com.suguna.weighment_api_service.offline.services;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.suguna.weighment_api_service.admin.dtos.requests.DailyReportFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.DailyReportListResponse;
import com.suguna.weighment_api_service.admin.dtos.responses.DailyReportResponse;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.services.DailyReportService;
import com.suguna.weighment_api_service.admin.utils.CommonPdfPageEvent;
import com.suguna.weighment_api_service.admin.utils.PdfTableUtil;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.*;
import com.suguna.weighment_api_service.offline.repository.OfflineDailyReportRepository;
import com.suguna.weighment_api_service.offline.specifications.OfflineDailyReportSpecification;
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
import java.math.RoundingMode;
import java.time.LocalDate;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service("offlineDailyReportService")
@ConditionalOnOfflineEnabled
@RequiredArgsConstructor
public class OfflineDailyReportServiceImpl implements DailyReportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME_SEC_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    private static final int IN_LIMIT = 999;

    private final OfflineDailyReportRepository offlineDailyReportRepository;

    @PersistenceContext(unitName = "offline")
    private EntityManager offlineEntityManager;

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public DailyReportListResponse getDailyReport(DailyReportFilterRequest filter) {
        LocalDate effectiveFrom = resolveFromDate(filter);
        LocalDate effectiveTo = resolveToDate(filter, effectiveFrom);
        validateDateRange(effectiveFrom, effectiveTo);

        int currentPage = (filter != null && filter.getPage() != null && filter.getPage() >= 1) ? filter.getPage() : 1;
        int currentLimit = (filter != null && filter.getLimit() != null && filter.getLimit() > 0) ? filter.getLimit() : 20;
        Pageable pageable = PageRequest.of(currentPage - 1, currentLimit);

        long t0 = System.currentTimeMillis();

        Page<OfflineBirdsWeighment> weighmentPage = offlineDailyReportRepository.findAll(
                OfflineDailyReportSpecification.withFilters(filter, effectiveFrom, effectiveTo),
                pageable
        );

        List<DailyReportResponse> items = assembleDailyReportRows(weighmentPage.getContent(), t0);

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(currentPage);
        pagination.setLimit(currentLimit);
        pagination.setTotal(weighmentPage.getTotalElements());

        return DailyReportListResponse.builder()
                .items(items)
                .pagination(pagination)
                .build();
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<DailyReportResponse> getAllDailyReportForExport(DailyReportFilterRequest filter) {
        LocalDate effectiveFrom = resolveFromDate(filter);
        LocalDate effectiveTo = resolveToDate(filter, effectiveFrom);
        validateDateRange(effectiveFrom, effectiveTo);

        long t0 = System.currentTimeMillis();

        List<OfflineBirdsWeighment> weighments = offlineDailyReportRepository.findAll(
                OfflineDailyReportSpecification.withFilters(filter, effectiveFrom, effectiveTo),
                Sort.by(Sort.Order.asc("dcDate"), Sort.Order.asc("refId"))
        );

        return assembleDailyReportRows(weighments, t0);
    }

    private List<DailyReportResponse> assembleDailyReportRows(List<OfflineBirdsWeighment> weighments, long startTimeMs) {
        if (weighments == null || weighments.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Fetch matching RETAIL lifting orders by schedule_no -> erpindentid
        Set<String> scheduleNos = weighments.stream()
                .map(wm -> wm.getScheduleNo() != null ? String.valueOf(wm.getScheduleNo()).trim() : null)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, OfflineBirdsLiftingOrder> retailOrderByIndent =
                findByFieldIn(OfflineBirdsLiftingOrder.class, "erpIndentId", scheduleNos).stream()
                        .filter(blo -> "RETAIL".equalsIgnoreCase(blo.getSource()))
                        .collect(Collectors.toMap(
                                OfflineBirdsLiftingOrder::getErpIndentId,
                                Function.identity(),
                                (a, b) -> a
                        ));

        List<OfflineBirdsWeighment> retailWeighments = weighments.stream()
                .filter(wm -> wm.getScheduleNo() != null
                        && retailOrderByIndent.containsKey(String.valueOf(wm.getScheduleNo()).trim()))
                .toList();

        if (retailWeighments.isEmpty()) {
            return Collections.emptyList();
        }

        // 3. Supervisor lookup map
        Set<String> empCodes = retailWeighments.stream()
                .filter(wm -> !StringUtils.hasText(wm.getWmSupervisorName()))
                .map(OfflineBirdsWeighment::getWmSupervisorCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        Map<String, String> supervisorMap = findByFieldIn(OfflineDeviceData.class, "empCode", empCodes).stream()
                .collect(Collectors.toMap(
                        OfflineDeviceData::getEmpCode,
                        OfflineDeviceData::getEmpName,
                        (a, b) -> a
                ));

        // 4. Retail Orders lookup
        Set<String> matchedIndentIds = retailOrderByIndent.keySet();
        Map<String, List<OfflineRetailOrderDtl>> retailOrderDtlsByIndent = loadRetailOrdersByIndent(matchedIndentIds);

        // 5. Collect distinct customer account numbers
        Set<String> accountNumbers = new HashSet<>();
        for (OfflineBirdsWeighment wm : retailWeighments) {
            String schKey = String.valueOf(wm.getScheduleNo()).trim();
            OfflineBirdsLiftingOrder blo = retailOrderByIndent.get(schKey);
            if (blo != null && blo.getCustomerCode() != null) {
                accountNumbers.add(blo.getCustomerCode().trim());
            }
            List<OfflineRetailOrderDtl> dtls = retailOrderDtlsByIndent.get(schKey);
            if (dtls != null) {
                for (OfflineRetailOrderDtl d : dtls) {
                    if (StringUtils.hasText(d.getCustomerCode())) {
                        accountNumbers.add(d.getCustomerCode().trim());
                    }
                }
            }
        }

        // 6. Single combined lookup from tbl_cust_parties (account_number -> party_name)
        Map<String, String> partyNameByAccount = findByFieldIn(OfflineCustomerParty.class, "accountNumber", accountNumbers)
                .stream()
                .filter(cp -> cp.getAccountNumber() != null && cp.getPartyName() != null)
                .collect(Collectors.toMap(
                        OfflineCustomerParty::getAccountNumber,
                        OfflineCustomerParty::getPartyName,
                        (a, b) -> a
                ));

        // 7. Assemble final DailyReportResponse rows (21 columns)
        List<DailyReportResponse> responseList = new ArrayList<>();
        for (OfflineBirdsWeighment wm : retailWeighments) {
            String schCode = String.valueOf(wm.getScheduleNo()).trim();
            OfflineBirdsLiftingOrder blo = retailOrderByIndent.get(schCode);

            String farmerName = StringUtils.hasText(blo.getFarmerName()) ? blo.getFarmerName() : wm.getFarmName();
            String farmCode = StringUtils.hasText(blo.getFarmerCode()) ? blo.getFarmerCode() : wm.getFarmCode();
            String supervisorName = StringUtils.hasText(wm.getWmSupervisorName())
                    ? wm.getWmSupervisorName()
                    : (wm.getWmSupervisorCode() != null ? supervisorMap.get(wm.getWmSupervisorCode()) : null);
            String vehicleNo = StringUtils.hasText(blo.getVehicleNo()) ? blo.getVehicleNo() : wm.getVehicleNo();
            String defaultCustCode = blo.getCustomerCode() != null ? blo.getCustomerCode().trim() : null;

            String dcDateStr = wm.getDcDate() != null ? wm.getDcDate().format(DATE_FMT) : null;
            String wmStartStr = wm.getWmStartTime() != null ? wm.getWmStartTime().format(TIME_FMT) : null;
            String wmEndStr = wm.getWmEndTime() != null ? wm.getWmEndTime().format(TIME_FMT) : null;
            BigDecimal feedBags = wm.getFeedStockBags() != null ? BigDecimal.valueOf(wm.getFeedStockBags()) : null;

            List<OfflineRetailOrderDtl> dtls = retailOrderDtlsByIndent.get(schCode);
            if (dtls == null || dtls.isEmpty()) {
                String custName = (defaultCustCode != null && partyNameByAccount.get(defaultCustCode) != null)
                        ? partyNameByAccount.get(defaultCustCode)
                        : blo.getCusName();

                responseList.add(DailyReportResponse.builder()
                        .schCode(schCode)
                        .farmerName(farmerName)
                        .farmCode(farmCode)
                        .customerName(custName)
                        .customerCode(defaultCustCode)
                        .supervisorCode(wm.getWmSupervisorCode())
                        .supervisorName(supervisorName)
                        .dcNumber(wm.getRefId() != null ? String.valueOf(wm.getRefId()) : null)
                        .weighmentStartDate(dcDateStr)
                        .weighmentStartTime(wmStartStr)
                        .weighmentEndTime(wmEndStr)
                        .vehicleNo(vehicleNo)
                        .weightOfBirds(blo.getNoOfKgs())
                        .noOfBirds(blo.getNoOfBirds())
                        .birdType(wm.getBirdType())
                        .avgWeight(wm.getAvgWt())
                        .feedStockBag(feedBags)
                        .branchCode(wm.getBranchCode())
                        .schDate(dcDateStr)
                        .deliveryStartTime(null)
                        .deliveryEndTime(null)
                        .build());
            } else {
                for (OfflineRetailOrderDtl d : dtls) {
                    String effCustCode = StringUtils.hasText(d.getCustomerCode()) ? d.getCustomerCode().trim() : defaultCustCode;
                    String custName = (effCustCode != null && partyNameByAccount.get(effCustCode) != null)
                            ? partyNameByAccount.get(effCustCode)
                            : blo.getCusName();

                    responseList.add(DailyReportResponse.builder()
                            .schCode(schCode)
                            .farmerName(farmerName)
                            .farmCode(farmCode)
                            .customerName(custName)
                            .customerCode(effCustCode)
                            .supervisorCode(wm.getWmSupervisorCode())
                            .supervisorName(supervisorName)
                            .dcNumber(wm.getRefId() != null ? String.valueOf(wm.getRefId()) : null)
                            .weighmentStartDate(dcDateStr)
                            .weighmentStartTime(wmStartStr)
                            .weighmentEndTime(wmEndStr)
                            .vehicleNo(vehicleNo)
                            .weightOfBirds(blo.getNoOfKgs())
                            .noOfBirds(blo.getNoOfBirds())
                            .birdType(wm.getBirdType())
                            .avgWeight(wm.getAvgWt())
                            .feedStockBag(feedBags)
                            .branchCode(wm.getBranchCode())
                            .schDate(dcDateStr)
                            .deliveryStartTime(d.getDelvStartDt() != null ? d.getDelvStartDt().format(DATE_TIME_SEC_FMT) : null)
                            .deliveryEndTime(d.getDelvEndDt() != null ? d.getDelvEndDt().format(DATE_TIME_SEC_FMT) : null)
                            .build());
                }
            }
        }

        log.info("Offline DailyReport total assembly time: {} ms (rows={})",
                (System.currentTimeMillis() - startTimeMs), responseList.size());
        return responseList;
    }

    @Override
    public ByteArrayInputStream exportDailyReportToExcel(
            List<DailyReportResponse> list,
            DailyReportFilterRequest filter) {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Daily Procurement Report");
            int rowIdx = 0;

            org.apache.poi.ss.usermodel.Font boldFont = workbook.createFont();
            boldFont.setBold(true);

            CellStyle boldStyle = workbook.createCellStyle();
            boldStyle.setFont(boldFont);

            Row titleRow = sheet.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("DAILY PROCUREMENT REPORT");
            titleCell.setCellStyle(boldStyle);

            LocalDate effectiveFrom = resolveFromDate(filter);
            LocalDate effectiveTo = resolveToDate(filter, effectiveFrom);
            Row periodRow = sheet.createRow(rowIdx++);
            periodRow.createCell(0).setCellValue("Period: " + effectiveFrom.format(DATE_FMT) + " to " + effectiveTo.format(DATE_FMT));

            rowIdx++;

            BigDecimal totalWeight = list.stream()
                    .map(DailyReportResponse::getWeightOfBirds)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int totalBirds = list.stream()
                    .map(DailyReportResponse::getNoOfBirds)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .sum();

            BigDecimal overallAvgWeight = totalBirds > 0
                    ? totalWeight.divide(BigDecimal.valueOf(totalBirds), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            BigDecimal totalFeedStock = list.stream()
                    .map(DailyReportResponse::getFeedStockBag)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Row summaryHeader = sheet.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell sumHdrCell = summaryHeader.createCell(0);
            sumHdrCell.setCellValue("Summary");
            sumHdrCell.setCellStyle(boldStyle);

            Row summaryRow = sheet.createRow(rowIdx++);
            summaryRow.createCell(0).setCellValue("Total Weight (Kgs)");
            summaryRow.createCell(1).setCellValue(totalWeight.doubleValue());
            summaryRow.createCell(2).setCellValue("Total Birds");
            summaryRow.createCell(3).setCellValue(totalBirds);
            summaryRow.createCell(4).setCellValue("Overall Avg Weight");
            summaryRow.createCell(5).setCellValue(overallAvgWeight.doubleValue());
            summaryRow.createCell(6).setCellValue("Total Feed Stock Bags");
            summaryRow.createCell(7).setCellValue(totalFeedStock.doubleValue());

            rowIdx++;

            String[] headers = {
                    "Sch Code", "Farmer Name", "Farm Code", "Customer Name", "Customer Code",
                    "Supervisor Code", "Supervisor Name", "DC Number",
                    "WM Start Date", "WM Start Time", "WM End Time", "Vehicle No",
                    "Weight of Birds", "No of Birds", "Bird Type", "Avg Weight",
                    "Feed Stock Bag", "Branch Code", "Sch Date", "Delivery Start Time", "Delivery End Time"
            };

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(boldStyle);
            }

            for (DailyReportResponse d : list) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(d.getSchCode() != null ? d.getSchCode() : "");
                row.createCell(1).setCellValue(d.getFarmerName() != null ? d.getFarmerName() : "");
                row.createCell(2).setCellValue(d.getFarmCode() != null ? d.getFarmCode() : "");
                row.createCell(3).setCellValue(d.getCustomerName() != null ? d.getCustomerName() : "");
                row.createCell(4).setCellValue(d.getCustomerCode() != null ? d.getCustomerCode() : "");
                row.createCell(5).setCellValue(d.getSupervisorCode() != null ? d.getSupervisorCode() : "");
                row.createCell(6).setCellValue(d.getSupervisorName() != null ? d.getSupervisorName() : "");
                row.createCell(7).setCellValue(d.getDcNumber() != null ? d.getDcNumber() : "");
                row.createCell(8).setCellValue(d.getWeighmentStartDate() != null ? d.getWeighmentStartDate() : "");
                row.createCell(9).setCellValue(d.getWeighmentStartTime() != null ? d.getWeighmentStartTime() : "");
                row.createCell(10).setCellValue(d.getWeighmentEndTime() != null ? d.getWeighmentEndTime() : "");
                row.createCell(11).setCellValue(d.getVehicleNo() != null ? d.getVehicleNo() : "");
                row.createCell(12).setCellValue(d.getWeightOfBirds() != null ? d.getWeightOfBirds().doubleValue() : 0.0);
                row.createCell(13).setCellValue(d.getNoOfBirds() != null ? d.getNoOfBirds() : 0);
                row.createCell(14).setCellValue(d.getBirdType() != null ? d.getBirdType() : "");
                row.createCell(15).setCellValue(d.getAvgWeight() != null ? d.getAvgWeight().doubleValue() : 0.0);
                row.createCell(16).setCellValue(d.getFeedStockBag() != null ? d.getFeedStockBag().doubleValue() : 0.0);
                row.createCell(17).setCellValue(d.getBranchCode() != null ? d.getBranchCode() : "");
                row.createCell(18).setCellValue(d.getSchDate() != null ? d.getSchDate() : "");
                row.createCell(19).setCellValue(d.getDeliveryStartTime() != null ? d.getDeliveryStartTime() : "");
                row.createCell(20).setCellValue(d.getDeliveryEndTime() != null ? d.getDeliveryEndTime() : "");
            }

            Row totalRow = sheet.createRow(rowIdx);
            org.apache.poi.ss.usermodel.Cell totalLbl = totalRow.createCell(11);
            totalLbl.setCellValue("TOTAL");
            totalLbl.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalWtCell = totalRow.createCell(12);
            totalWtCell.setCellValue(totalWeight.doubleValue());
            totalWtCell.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell totalBirdsCell = totalRow.createCell(13);
            totalBirdsCell.setCellValue(totalBirds);
            totalBirdsCell.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell avgWtCell = totalRow.createCell(15);
            avgWtCell.setCellValue(overallAvgWeight.doubleValue());
            avgWtCell.setCellStyle(boldStyle);

            org.apache.poi.ss.usermodel.Cell feedCell = totalRow.createCell(16);
            feedCell.setCellValue(totalFeedStock.doubleValue());
            feedCell.setCellStyle(boldStyle);

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());

        } catch (IOException e) {
            log.error("Error while generating Offline Daily Excel Report", e);
            throw new RuntimeException("Error while generating Offline Daily Excel Report", e);
        }
    }

    @Override
    public ByteArrayInputStream exportDailyReportToPdf(
            List<DailyReportResponse> list,
            DailyReportFilterRequest filter) {

        Document document = new Document(PageSize.A3.rotate(), 10, 10, 12, 20);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);

            LocalDate effectiveFrom = resolveFromDate(filter);
            LocalDate effectiveTo = resolveToDate(filter, effectiveFrom);
            String subtitle = "Period: " + effectiveFrom.format(DATE_FMT) + " to " + effectiveTo.format(DATE_FMT);

            writer.setPageEvent(new CommonPdfPageEvent("DAILY PROCUREMENT REPORT", subtitle));
            document.open();

            BigDecimal totalWeight = list.stream()
                    .map(DailyReportResponse::getWeightOfBirds)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int totalBirds = list.stream()
                    .map(DailyReportResponse::getNoOfBirds)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .sum();

            BigDecimal overallAvgWeight = totalBirds > 0
                    ? totalWeight.divide(BigDecimal.valueOf(totalBirds), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            BigDecimal totalFeedStock = list.stream()
                    .map(DailyReportResponse::getFeedStockBag)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            PdfPTable table = new PdfPTable(21);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.setSplitRows(false);
            table.setWidths(new float[]{
                    1.8f, 3.2f, 1.8f, 3.6f, 1.8f,
                    1.8f, 2.8f, 1.8f,
                    1.9f, 1.7f, 1.7f, 2.2f,
                    1.8f, 1.5f, 1.6f, 1.6f,
                    1.6f, 1.6f, 1.9f, 2.4f, 2.4f
            });

            table.addCell(PdfTableUtil.headerCellLeft("Sch Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Farmer Name"));
            table.addCell(PdfTableUtil.headerCellLeft("Farm Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Customer Name"));
            table.addCell(PdfTableUtil.headerCellLeft("Customer Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Supervisor Code"));
            table.addCell(PdfTableUtil.headerCellLeft("Supervisor Name"));
            table.addCell(PdfTableUtil.headerCellLeft("DC No"));
            table.addCell(PdfTableUtil.headerCellLeft("WM Date"));
            table.addCell(PdfTableUtil.headerCellLeft("Start Time"));
            table.addCell(PdfTableUtil.headerCellLeft("End Time"));
            table.addCell(PdfTableUtil.headerCellLeft("Vehicle No"));
            table.addCell(PdfTableUtil.headerCellRight("Weight"));
            table.addCell(PdfTableUtil.headerCellRight("Birds"));
            table.addCell(PdfTableUtil.headerCellLeft("Bird Type"));
            table.addCell(PdfTableUtil.headerCellRight("Avg Wt"));
            table.addCell(PdfTableUtil.headerCellRight("Feed Bag"));
            table.addCell(PdfTableUtil.headerCellLeft("Branch"));
            table.addCell(PdfTableUtil.headerCellLeft("Sch Date"));
            table.addCell(PdfTableUtil.headerCellLeft("Delv Start"));
            table.addCell(PdfTableUtil.headerCellLeft("Delv End"));

            int index = 0;
            for (DailyReportResponse d : list) {
                Color bg = (index % 2 == 0) ? new Color(245, 245, 245) : Color.WHITE;

                table.addCell(PdfTableUtil.dataCell(d.getSchCode(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getFarmerName(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getFarmCode(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getCustomerName(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getCustomerCode(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getSupervisorCode(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getSupervisorName(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getDcNumber(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getWeighmentStartDate(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getWeighmentStartTime(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getWeighmentEndTime(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getVehicleNo(), bg));
                table.addCell(PdfTableUtil.dataCellRight(d.getWeightOfBirds(), bg));
                table.addCell(PdfTableUtil.dataCellRight(d.getNoOfBirds(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getBirdType(), bg));
                table.addCell(PdfTableUtil.dataCellRight(d.getAvgWeight(), bg));
                table.addCell(PdfTableUtil.dataCellRight(d.getFeedStockBag(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getBranchCode(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getSchDate(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getDeliveryStartTime(), bg));
                table.addCell(PdfTableUtil.dataCell(d.getDeliveryEndTime(), bg));

                index++;
            }

            Color totalBg = new Color(220, 230, 241);

            PdfPCell totalLabel = PdfTableUtil.dataCellBold("TOTAL", totalBg, Element.ALIGN_RIGHT);
            totalLabel.setColspan(12);
            table.addCell(totalLabel);

            table.addCell(PdfTableUtil.dataCellBold(totalWeight, totalBg, Element.ALIGN_RIGHT));
            table.addCell(PdfTableUtil.dataCellBold(totalBirds, totalBg, Element.ALIGN_RIGHT));
            table.addCell(PdfTableUtil.dataCell("", totalBg));
            table.addCell(PdfTableUtil.dataCellBold(overallAvgWeight, totalBg, Element.ALIGN_RIGHT));
            table.addCell(PdfTableUtil.dataCellBold(totalFeedStock, totalBg, Element.ALIGN_RIGHT));

            PdfPCell endSpacer = PdfTableUtil.dataCell("", totalBg);
            endSpacer.setColspan(4);
            table.addCell(endSpacer);

            document.add(table);
            document.close();

        } catch (Exception e) {
            log.error("Error while generating Offline Daily PDF Report", e);
            throw new RuntimeException("Error while generating Offline Daily PDF Report", e);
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

        CriteriaBuilder cb = offlineEntityManager.getCriteriaBuilder();
        CriteriaQuery<OfflineRetailOrderHdr> hdrQuery = cb.createQuery(OfflineRetailOrderHdr.class);
        hdrQuery.select(hdrQuery.from(OfflineRetailOrderHdr.class));
        List<OfflineRetailOrderHdr> hdrs = offlineEntityManager.createQuery(hdrQuery).getResultList();

        if (hdrs.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<Long> reqHeaderIds = hdrs.stream()
                .map(OfflineRetailOrderHdr::getReqHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, Long> retailHdrIdByReqHdrId = hdrs.stream()
                .filter(h -> h.getReqHeaderId() != null)
                .collect(Collectors.toMap(
                        OfflineRetailOrderHdr::getReqHeaderId,
                        OfflineRetailOrderHdr::getHeaderId,
                        (a, b) -> a
                ));

        List<OfflineOeOrderHeader> oeHeaders =
                findByFieldIn(OfflineOeOrderHeader.class, "sourceDocumentId", reqHeaderIds);
        if (oeHeaders.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Long> retailHdrIdByOeHdrId = new HashMap<>();
        for (OfflineOeOrderHeader oh : oeHeaders) {
            Long retailHdrId = retailHdrIdByReqHdrId.get(oh.getSourceDocumentId());
            if (retailHdrId != null) {
                retailHdrIdByOeHdrId.put(oh.getHeaderId(), retailHdrId);
            }
        }

        if (retailHdrIdByOeHdrId.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfflineOeOrderLine> oeLines =
                findByFieldIn(OfflineOeOrderLine.class, "headerId", retailHdrIdByOeHdrId.keySet());

        Set<Long> matchedRetailHdrIds = new HashSet<>();
        List<OfflineOeOrderLine> matchedLines = new ArrayList<>();
        for (OfflineOeOrderLine line : oeLines) {
            if (StringUtils.hasText(line.getAttribute2()) && erpIndentIds.contains(line.getAttribute2().trim())) {
                Long retailHdrId = retailHdrIdByOeHdrId.get(line.getHeaderId());
                if (retailHdrId != null) {
                    matchedRetailHdrIds.add(retailHdrId);
                    matchedLines.add(line);
                }
            }
        }

        if (matchedRetailHdrIds.isEmpty()) {
            return Collections.emptyMap();
        }

        List<OfflineRetailOrderDtl> dtls =
                findByFieldIn(OfflineRetailOrderDtl.class, "headerId", matchedRetailHdrIds);

        Map<Long, List<OfflineRetailOrderDtl>> dtlsByRetailHdrId = dtls.stream()
                .collect(Collectors.groupingBy(OfflineRetailOrderDtl::getHeaderId));

        Map<String, List<OfflineRetailOrderDtl>> result = new HashMap<>();
        for (OfflineOeOrderLine line : matchedLines) {
            Long retailHdrId = retailHdrIdByOeHdrId.get(line.getHeaderId());
            List<OfflineRetailOrderDtl> dtlList = dtlsByRetailHdrId.get(retailHdrId);
            if (dtlList != null) {
                result.computeIfAbsent(line.getAttribute2().trim(), k -> new ArrayList<>()).addAll(dtlList);
            }
        }
        return result;
    }

    private LocalDate resolveFromDate(DailyReportFilterRequest filter) {
        if (filter == null) {
            return LocalDate.now();
        }
        return filter.getReportDate() != null
                ? filter.getReportDate()
                : (filter.getFromDate() != null ? filter.getFromDate() : LocalDate.now());
    }

    private LocalDate resolveToDate(DailyReportFilterRequest filter, LocalDate effectiveFrom) {
        if (filter == null) {
            return effectiveFrom;
        }
        return filter.getReportDate() != null
                ? filter.getReportDate()
                : (filter.getToDate() != null ? filter.getToDate() : effectiveFrom);
    }

    private void validateDateRange(LocalDate effectiveFrom, LocalDate effectiveTo) {
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }
    }
}
