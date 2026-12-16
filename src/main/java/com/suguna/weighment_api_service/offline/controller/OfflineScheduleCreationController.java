package com.suguna.weighment_api_service.offline.controller;

import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.dtos.CreateOfflineScheduleRequestDTO;
import com.suguna.weighment_api_service.offline.dtos.CreateOfflineScheduleResponseDTO;
import com.suguna.weighment_api_service.offline.dtos.OfflineDropdownItemDTO;
import com.suguna.weighment_api_service.offline.services.OfflineScheduleCreationServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/offline/schedules")
@ConditionalOnOfflineEnabled
@RequiredArgsConstructor
@Tag(name = "Offline Schedule Creation", description = "Offline-only endpoints for creating Retail, Wholesale, and Breeder schedules")
public class OfflineScheduleCreationController {

    private final OfflineScheduleCreationServiceImpl offlineScheduleService;

    @GetMapping("/branches")
    @Operation(summary = "Get active branches from offline DB")
    public ResponseEntity<ApiResponse<List<OfflineDropdownItemDTO>>> getBranches() {
        List<OfflineDropdownItemDTO> branches = offlineScheduleService.getBranches();
        return Response.success("Branches fetched successfully", branches);
    }

    @GetMapping("/supervisors")
    @Operation(summary = "Get active supervisors belonging to the selected branch from offline DB")
    public ResponseEntity<ApiResponse<List<OfflineDropdownItemDTO>>> getSupervisors(
            @RequestParam Long branchId) {
        List<OfflineDropdownItemDTO> supervisors = offlineScheduleService.getSupervisorsByBranch(branchId);
        return Response.success("Supervisors fetched successfully", supervisors);
    }

    @GetMapping("/customers")
    @Operation(summary = "Get customers from offline DB (supports optional search by code or name)")
    public ResponseEntity<ApiResponse<List<OfflineDropdownItemDTO>>> getCustomers(
            @RequestParam(required = false) String search) {
        List<OfflineDropdownItemDTO> customers = offlineScheduleService.getCustomers(search);
        return Response.success("Customers fetched successfully", customers);
    }

    @PostMapping
    @Operation(summary = "Create a new schedule (RETAIL, WHOLESALE, BREEDER) strictly in offline PostgreSQL DB")
    public ResponseEntity<ApiResponse<CreateOfflineScheduleResponseDTO>> createSchedule(
            @RequestBody CreateOfflineScheduleRequestDTO request,
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode) {

        if ("ONLINE".equalsIgnoreCase(dbMode)) {
            throw new IllegalArgumentException("Schedule creation is restricted to OFFLINE mode only");
        }

        CreateOfflineScheduleResponseDTO created = offlineScheduleService.createOfflineSchedule(request);
        return Response.success("Offline schedule created successfully", created);
    }

    @PostMapping("/trader")
    @Operation(summary = "Create a Wholesale/Trader schedule (supports 1 or multiple traders) strictly in offline PostgreSQL DB")
    public ResponseEntity<ApiResponse<CreateOfflineScheduleResponseDTO>> createTraderSchedule(
            @RequestBody CreateOfflineScheduleRequestDTO request,
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode) {

        if ("ONLINE".equalsIgnoreCase(dbMode)) {
            throw new IllegalArgumentException("Schedule creation is restricted to OFFLINE mode only");
        }

        request.setOrderCategory("WHOLESALE");
        CreateOfflineScheduleResponseDTO created = offlineScheduleService.createOfflineSchedule(request);
        return Response.success("Offline trader schedule created successfully", created);
    }
}
