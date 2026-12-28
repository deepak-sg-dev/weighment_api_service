package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import com.suguna.weighment_api_service.dto.common.CommonApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

    @Operation(summary = "Get schedule details by schedule number (path parameter)")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Schedule details fetched successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid or blank schedule number",
                    content = @Content(schema = @Schema(implementation = CommonApiResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Schedule not found",
                    content = @Content(schema = @Schema(implementation = CommonApiResponse.class)))
    })
    @GetMapping("/{scheduleNo}")
    public ResponseEntity<ApiResponse<AdminScheduleDetailResponseDTO>> getScheduleDetail(
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode,
            @Parameter(description = "Schedule number", example = "121557397")
            @PathVariable String scheduleNo) {

        NewScheduleService activeService = "OFFLINE".equalsIgnoreCase(dbMode)
                ? offlineNewScheduleService
                : onlineNewScheduleService;

        return Response.success(
                "Schedule details fetched successfully",
                activeService.getScheduleDetail(scheduleNo));
    }

    @Operation(
            summary = "Get schedule details by schedule number (query parameter)",
            description = "Use this endpoint for schedule numbers containing '/' (e.g., 121557397/1.1) without URL path encoding issues."
    )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Schedule details fetched successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid or blank schedule number",
                    content = @Content(schema = @Schema(implementation = CommonApiResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "Schedule not found",
                    content = @Content(schema = @Schema(implementation = CommonApiResponse.class)))
    })
    @GetMapping("/detail")
    public ResponseEntity<ApiResponse<AdminScheduleDetailResponseDTO>> getScheduleDetailByQuery(
            @RequestHeader(value = "X-DB-Mode", required = false) String dbMode,
            @Parameter(description = "Complete schedule number (supports '/')", example = "121557397/1.1")
            @RequestParam(value = "scheduleNo", required = false) String scheduleNo) {

        NewScheduleService activeService = "OFFLINE".equalsIgnoreCase(dbMode)
                ? offlineNewScheduleService
                : onlineNewScheduleService;

        return Response.success(
                "Schedule details fetched successfully",
                activeService.getScheduleDetail(scheduleNo));
    }
}
