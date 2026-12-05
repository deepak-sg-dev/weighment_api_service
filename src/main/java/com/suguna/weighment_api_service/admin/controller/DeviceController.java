package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateDeviceRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateDeviceRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateDeviceStatusRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CreateDeviceResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.DeviceDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.DeviceListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateDeviceResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateDeviceStatusResponseDTO;
import com.suguna.weighment_api_service.admin.services.DeviceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/devices")
@Tag(
        name = "Device Management",
        description = "Device listing, creation, update and status management APIs"
)
public class DeviceController {

    @Autowired
    @Qualifier("onlineDeviceService")
    private DeviceService onlineService;

    @Autowired
    @Qualifier("offlineDeviceService")
    private DeviceService offlineService;

    private DeviceService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @GetMapping
    public ResponseEntity<DeviceListResponseDTO> getDevices(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long branchId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getDevices(
                        page,
                        limit,
                        search,
                        branchId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeviceDetailResponseDTO> getDeviceById(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable String id) {

        return ResponseEntity.ok(
                resolveService(dbMode).getDeviceById(id));
    }

    @PostMapping
    public ResponseEntity<CreateDeviceResponseDTO> createDevice(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody CreateDeviceRequestDTO request) {

        return ResponseEntity.ok(
                resolveService(dbMode).createDevice(request));
    }

    @PatchMapping("/{deviceId}")
    public ResponseEntity<UpdateDeviceResponseDTO> updateDevice(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable String deviceId,
            @RequestBody UpdateDeviceRequestDTO request) {

        return ResponseEntity.ok(
                resolveService(dbMode).updateDevice(
                        deviceId,
                        request));
    }

    @PatchMapping("/{deviceId}/status")
    public ResponseEntity<UpdateDeviceStatusResponseDTO> updateDeviceStatus(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable String deviceId,
            @RequestBody UpdateDeviceStatusRequestDTO request) {

        return ResponseEntity.ok(
                resolveService(dbMode).updateDeviceStatus(
                        deviceId,
                        request));
    }
}
