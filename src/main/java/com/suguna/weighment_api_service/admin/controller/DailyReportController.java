package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.DailyReportFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.DailyReportListResponse;
import com.suguna.weighment_api_service.admin.dtos.responses.DailyReportResponse;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.DailyReportService;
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
@RequestMapping("/api/admin/reports/daily-report")
public class DailyReportController {

    private static final DateTimeFormatter DMY_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Autowired
    @Qualifier("onlineDailyReportService")
    private DailyReportService onlineDailyReportService;

    @Autowired
    @Qualifier("offlineDailyReportService")
    private DailyReportService offlineDailyReportService;

    private DailyReportService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineDailyReportService : onlineDailyReportService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<DailyReportListResponse>> getDailyReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit) {

        DailyReportFilterRequest filter = buildFilter(
                parseFlexibleDate(date), parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                branchCode, farmCode, page, limit);

        return Response.success(
                "Daily report fetched successfully",
                resolveService(dbMode).getDailyReport(filter)
        );
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponse<DailyReportListResponse>> searchDailyReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody DailyReportFilterRequest filter) {

        return Response.success(
                "Daily report fetched successfully",
                resolveService(dbMode).getDailyReport(filter)
        );
    }

    // ==================== EXCEL EXPORT ====================

    @GetMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportDailyReportExcelGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode) {

        DailyReportFilterRequest filter = buildFilter(
                parseFlexibleDate(date), parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                branchCode, farmCode, null, null);
        return buildExcelResponse(dbMode, filter);
    }

    @PostMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportDailyReportExcelPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody DailyReportFilterRequest filter) {

        return buildExcelResponse(dbMode, filter);
    }

    // ==================== PDF EXPORT ====================

    @GetMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportDailyReportPdfGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode) {

        DailyReportFilterRequest filter = buildFilter(
                parseFlexibleDate(date), parseFlexibleDate(fromDate), parseFlexibleDate(toDate),
                branchCode, farmCode, null, null);
        return buildPdfResponse(dbMode, filter);
    }

    @PostMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportDailyReportPdfPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody DailyReportFilterRequest filter) {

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

    private DailyReportFilterRequest buildFilter(
            LocalDate date, LocalDate fromDate, LocalDate toDate,
            String branchCode, String farmCode, Integer page, Integer limit) {

        return DailyReportFilterRequest.builder()
                .reportDate(date)
                .fromDate(fromDate)
                .toDate(toDate)
                .branchCode(branchCode)
                .farmCode(farmCode)
                .page(page)
                .limit(limit)
                .build();
    }

    private ResponseEntity<InputStreamResource> buildExcelResponse(String dbMode, DailyReportFilterRequest filter) {
        DailyReportService service = resolveService(dbMode);
        List<DailyReportResponse> data = service.getAllDailyReportForExport(filter);
        ByteArrayInputStream stream = service.exportDailyReportToExcel(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Daily_Procurement_Report.xlsx");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(new InputStreamResource(stream));
    }

    private ResponseEntity<InputStreamResource> buildPdfResponse(String dbMode, DailyReportFilterRequest filter) {
        DailyReportService service = resolveService(dbMode);
        List<DailyReportResponse> data = service.getAllDailyReportForExport(filter);
        ByteArrayInputStream stream = service.exportDailyReportToPdf(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Daily_Procurement_Report.pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(stream));
    }
}
