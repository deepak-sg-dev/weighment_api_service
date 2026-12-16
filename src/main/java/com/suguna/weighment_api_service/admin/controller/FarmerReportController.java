package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.FarmerReportFilterRequest;
import com.suguna.weighment_api_service.admin.dtos.responses.FarmerReportListResponse;
import com.suguna.weighment_api_service.admin.dtos.responses.FarmerReportResponse;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.FarmerReportService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/reports/farmer-report")
public class FarmerReportController {

    @Autowired
    @Qualifier("onlineFarmerReportService")
    private FarmerReportService onlineFarmerReportService;

    @Autowired
    @Qualifier("offlineFarmerReportService")
    private FarmerReportService offlineFarmerReportService;

    private FarmerReportService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineFarmerReportService : onlineFarmerReportService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<FarmerReportListResponse>> getFarmerReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate fromDate,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit) {

        FarmerReportFilterRequest filter = buildFilter(fromDate, toDate, branchCode, farmCode, page, limit);

        return Response.success(
                "Farmer report fetched successfully",
                resolveService(dbMode).getFarmerReport(filter)
        );
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponse<FarmerReportListResponse>> searchFarmerReport(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody FarmerReportFilterRequest filter) {

        return Response.success(
                "Farmer report fetched successfully",
                resolveService(dbMode).getFarmerReport(filter)
        );
    }

    // ==================== EXCEL EXPORT ====================

    @GetMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportFarmerReportExcelGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate fromDate,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode) {

        FarmerReportFilterRequest filter = buildFilter(fromDate, toDate, branchCode, farmCode, null, null);
        return buildExcelResponse(dbMode, filter);
    }

    @PostMapping("/export/excel")
    public ResponseEntity<InputStreamResource> exportFarmerReportExcelPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody FarmerReportFilterRequest filter) {

        return buildExcelResponse(dbMode, filter);
    }

    // ==================== PDF EXPORT ====================

    @GetMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportFarmerReportPdfGet(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate fromDate,
            @RequestParam @DateTimeFormat(pattern = "dd-MM-yyyy") LocalDate toDate,
            @RequestParam(required = false) String branchCode,
            @RequestParam(required = false) String farmCode) {

        FarmerReportFilterRequest filter = buildFilter(fromDate, toDate, branchCode, farmCode, null, null);
        return buildPdfResponse(dbMode, filter);
    }

    @PostMapping("/export/pdf")
    public ResponseEntity<InputStreamResource> exportFarmerReportPdfPost(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @Valid @RequestBody FarmerReportFilterRequest filter) {

        return buildPdfResponse(dbMode, filter);
    }

    // ==================== PRIVATE HELPERS ====================

    private FarmerReportFilterRequest buildFilter(
            LocalDate fromDate, LocalDate toDate, String branchCode,
            String farmCode, Integer page, Integer limit) {

        return FarmerReportFilterRequest.builder()
                .fromDate(fromDate)
                .toDate(toDate)
                .branchCode(branchCode)
                .farmCode(farmCode)
                .page(page)
                .limit(limit)
                .build();
    }

    private ResponseEntity<InputStreamResource> buildExcelResponse(String dbMode, FarmerReportFilterRequest filter) {
        FarmerReportService service = resolveService(dbMode);
        List<FarmerReportResponse> data = service.getAllFarmerReportForExport(filter);
        ByteArrayInputStream stream = service.exportFarmerReportToExcel(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Farmer_Report.xlsx");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(new InputStreamResource(stream));
    }

    private ResponseEntity<InputStreamResource> buildPdfResponse(String dbMode, FarmerReportFilterRequest filter) {
        FarmerReportService service = resolveService(dbMode);
        List<FarmerReportResponse> data = service.getAllFarmerReportForExport(filter);
        ByteArrayInputStream stream = service.exportFarmerReportToPdf(data, filter);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Farmer_Report.pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(stream));
    }
}
