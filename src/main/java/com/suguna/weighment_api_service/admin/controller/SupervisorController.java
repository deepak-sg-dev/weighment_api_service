package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.SaveSupervisorModulesRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.SupervisorService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/supervisors")
@Tag(
        name = "Supervisor Management",
        description = "Supervisor management APIs"
)
public class SupervisorController {

    @Autowired
    @Qualifier("onlineSupervisorService")
    private SupervisorService onlineSupervisorService;

    @Autowired
    @Qualifier("offlineSupervisorService")
    private SupervisorService offlineSupervisorService;

    private SupervisorService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineSupervisorService : onlineSupervisorService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SupervisorListResponseDTO>> getSupervisors(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String status) {

        return Response.success(
                "Supervisors fetched successfully",
                resolveService(dbMode).getSupervisors(
                        page,
                        limit,
                        search,
                        branchId,
                        status)
        );
    }

    @GetMapping("/{supervisorId}")
    public ResponseEntity<ApiResponse<SupervisorResponseDTO>> getSupervisor(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable String supervisorId) {

        return Response.success(
                "Supervisor details fetched successfully",
                resolveService(dbMode).getSupervisor(supervisorId)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<UpdateResponseDTO>> saveSupervisorModules(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody SaveSupervisorModulesRequestDTO request) {

        return Response.success(
                "Supervisor module mapping saved successfully",
                resolveService(dbMode).saveSupervisorModules(request)
        );
    }

    @PatchMapping("/{supervisorId}")
    public ResponseEntity<ApiResponse<UpdateResponseDTO>> updateSupervisorModules(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable String supervisorId,
            @RequestBody SaveSupervisorModulesRequestDTO request) {

        return Response.success(
                "Supervisor module mapping updated successfully",
                resolveService(dbMode).updateSupervisorModules(supervisorId, request)
        );
    }
}
