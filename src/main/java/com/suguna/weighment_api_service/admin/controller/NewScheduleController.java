package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import com.suguna.weighment_api_service.dto.common.CommonApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/new-schedules")
@Tag(name = "New Schedule Management", description = "New schedule management APIs")
public class NewScheduleController {

    @Autowired
    private NewScheduleService newScheduleService;

    @GetMapping
    public ResponseEntity<NewScheduleListResponseDTO> getSchedules(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String supervisorId,
            @RequestParam(required = false) String traderId,
            @RequestParam(required = false) String depot,
            @RequestParam(required = false) String vehicleId,
            @RequestParam(required = false) String pickupDate,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "RETAIL") String source) {

        NewScheduleListResponseDTO response = newScheduleService.getSchedules(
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
                source);

        return ResponseEntity.ok(response);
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
    public ResponseEntity<AdminScheduleDetailResponseDTO> getScheduleDetail(
            @Parameter(description = "Schedule number", example = "121557397")
            @PathVariable String scheduleNo) {
        return ResponseEntity.ok(newScheduleService.getScheduleDetail(scheduleNo));
    }

    @Operation(
            summary = "Get schedule details by schedule number (query parameter)",
            description = "Supports complete schedule numbers containing '/' (e.g., 121557397/1.1) without URL path encoding issues."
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
    public ResponseEntity<AdminScheduleDetailResponseDTO> getScheduleDetailByQuery(
            @Parameter(description = "Complete schedule number (supports '/')", example = "121557397/1.1")
            @RequestParam(value = "scheduleNo", required = false) String scheduleNo) {
        return ResponseEntity.ok(newScheduleService.getScheduleDetail(scheduleNo));
    }
}
