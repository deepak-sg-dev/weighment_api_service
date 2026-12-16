package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/schedules")
@Tag(
        name = "Schedule Management",
        description = "Schedule management APIs"
)
public class ScheduleController {

    private final NewScheduleService onlineNewScheduleService;
    private final NewScheduleService offlineNewScheduleService;

    public ScheduleController(
            @Qualifier("onlineNewScheduleService") NewScheduleService onlineNewScheduleService,
            @Qualifier("offlineNewScheduleService") NewScheduleService offlineNewScheduleService) {
        this.onlineNewScheduleService = onlineNewScheduleService;
        this.offlineNewScheduleService = offlineNewScheduleService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<NewScheduleListResponseDTO>> getSchedules(
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String supervisorId,
            @RequestParam(required = false) String traderId,
            @RequestParam(required = false) String depot,
            @RequestParam(required = false) String vehicleId,
            @RequestParam(required = false) String pickupDate,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "RETAIL") String source) {

        NewScheduleService activeService = "OFFLINE".equalsIgnoreCase(dbMode)
                ? offlineNewScheduleService
                : onlineNewScheduleService;

        return Response.success(
                "Schedules fetched successfully",
                activeService.getSchedules(
                        page,
                        limit,
                        search,
                        branchId,
                        supervisorId,
                        traderId,
                        depot,
                        vehicleId,
                        pickupDate,
                        status,
                        source));
    }

    @GetMapping("/{scheduleNo}")
    public ResponseEntity<ApiResponse<AdminScheduleDetailResponseDTO>> getScheduleDetail(
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode,
            @PathVariable String scheduleNo) {

        NewScheduleService activeService = "OFFLINE".equalsIgnoreCase(dbMode)
                ? offlineNewScheduleService
                : onlineNewScheduleService;

        return Response.success(
                "Schedule details fetched successfully",
                activeService.getScheduleDetail(scheduleNo));
    }
}
