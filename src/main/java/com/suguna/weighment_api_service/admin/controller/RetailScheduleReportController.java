package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.RetailScheduleFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.RetailScheduleReportResponse;
import com.suguna.weighment_api_service.admin.services.RetailScheduleReport_1Service;
import jakarta.validation.Valid;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/reports/retail-schedule")
public class RetailScheduleReportController {

    private static final DateTimeFormatter DMY_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Autowired
    @Qualifier("onlineRetailScheduleReportService")
    private RetailScheduleReport_1Service onlineRetailScheduleReportService;

    @Autowired
    @Qualifier("offlineRetailScheduleReportService")
    private RetailScheduleReport_1Service offlineRetailScheduleReportService;

    private RetailScheduleReport_1Service resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineRetailScheduleReportService : onlineRetailScheduleReportService;
    }

    @GetMapping
    public ResponseEntity<List<RetailScheduleReportResponse>> getRetailScheduleReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam(required = false) String npickScheduleNo,
            @RequestParam(required = false) String erpScheduleNo,
            @RequestParam(defaultValue = "All") String status,
            @RequestParam(required = false) String branchCode) {

        RetailScheduleFilterRequest filter = buildFilter(
                parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                npickScheduleNo, erpScheduleNo, status, branchCode);
        return ResponseEntity.ok(resolveService(dbMode).getRetailScheduleReport(filter));
    }

    @PostMapping("/search")
    public ResponseEntity<List<RetailScheduleReportResponse>> searchRetailScheduleReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody RetailScheduleFilterRequest filter) {

        return ResponseEntity.ok(resolveService(dbMode).getRetailScheduleReport(filter));
    }

    // ==================== EXCEL EXPORT ====================

    @GetMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportRetailScheduleExcelGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam(required = false) String npickScheduleNo,
            @RequestParam(required = false) String erpScheduleNo,
            @RequestParam(defaultValue = "All") String status,
            @RequestParam(required = false) String branchCode) {

        RetailScheduleFilterRequest filter = buildFilter(
                parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                npickScheduleNo, erpScheduleNo, status, branchCode);
        return buildExcelResponse(dbMode, filter);
    }

    @PostMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportRetailScheduleExcelPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody RetailScheduleFilterRequest filter) {

        return buildExcelResponse(dbMode, filter);
    }

    // ==================== PDF EXPORT ====================

    @GetMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportRetailSchedulePdfGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam String fromDate,
            @RequestParam String toDate,
            @RequestParam(required = false) String npickScheduleNo,
            @RequestParam(required = false) String erpScheduleNo,
            @RequestParam(defaultValue = "All") String status,
            @RequestParam(required = false) String branchCode) {

        RetailScheduleFilterRequest filter = buildFilter(
                parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                npickScheduleNo, erpScheduleNo, status, branchCode);
        return buildPdfResponse(dbMode, filter);
    }

    @PostMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportRetailSchedulePdfPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody RetailScheduleFilterRequest filter) {

        return buildPdfResponse(dbMode, filter);
    }

    // ==================== PRIVATE HELPERS ====================

    private LocalDate parseFlexibleDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        String trimmed = dateStr.trim();
        if (trimmed.indexOf('-') == 2) {
            return LocalDate.parse(trimmed, DMY_FMT);
        }
        return LocalDate.parse(trimmed);
    }

    private RetailScheduleFilterRequest buildFilter(
            LocalDate fromDate, LocalDate toDate, String npickScheduleNo,
            String erpScheduleNo, String status, String branchCode) {

        return RetailScheduleFilterRequest.builder()
                .fromDate(fromDate)
                .toDate(toDate)
                .npickScheduleNo(npickScheduleNo)
                .erpScheduleNo(erpScheduleNo)
                .status(status)
                .branchCode(branchCode)
                .build();
    }

    private ResponseEntity<InputStreamResource> buildExcelResponse(String dbMode, RetailScheduleFilterRequest filter) {
        RetailScheduleReport_1Service service = resolveService(dbMode);
        List<RetailScheduleReportResponse> data = service.getRetailScheduleReport(filter);
        ByteArrayInputStream stream = service.exportRetailScheduleToExcel(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Retail_Schedule_Report.xlsx");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(new InputStreamResource(stream));
    }

    private ResponseEntity<InputStreamResource> buildPdfResponse(String dbMode, RetailScheduleFilterRequest filter) {
        RetailScheduleReport_1Service service = resolveService(dbMode);
        List<RetailScheduleReportResponse> data = service.getRetailScheduleReport(filter);
        ByteArrayInputStream stream = service.exportRetailScheduleToPdf(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Retail_Schedule_Report.pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(stream));
    }
}
