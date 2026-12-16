package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/new-schedules")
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

    @GetMapping("/{scheduleNo}")
    public ResponseEntity<AdminScheduleDetailResponseDTO> getScheduleDetail(
            @PathVariable String scheduleNo) {
        return ResponseEntity.ok(newScheduleService.getScheduleDetail(scheduleNo));
    }
}
