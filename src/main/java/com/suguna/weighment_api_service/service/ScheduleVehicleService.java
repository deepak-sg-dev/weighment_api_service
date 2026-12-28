package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleVehicleDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleResponse;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.exception.ConflictException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.repository.ScheduleRepository;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import com.suguna.weighment_api_service.util.VehicleTypeSupport;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;

/**
 * Updates vehicle/driver on {@code sug_mai_birds_lifting_order} (one row per schedule today).
 *
 * <p>Do not gate on {@code lifting_status} / {@code delivery_status} {@code COMPLETED} — lifting may
 * finish while delivery continues, and a later phase may use one vehicle at farm and different vehicles
 * per shop (per-delivery API + columns, not schedule-level COMPLETED).
 */
@Service
public class ScheduleVehicleService {

    private final ScheduleRepository scheduleRepository;
    private final SupervisorModulePermissionService supervisorModulePermissionService;

    public ScheduleVehicleService(
            ScheduleRepository scheduleRepository,
            SupervisorModulePermissionService supervisorModulePermissionService) {
        this.scheduleRepository = scheduleRepository;
        this.supervisorModulePermissionService = supervisorModulePermissionService;
    }

    public UpdateScheduleVehicleResponse updateVehicle(
            AuthenticatedSupervisor supervisor, String scheduleId, UpdateScheduleVehicleRequest request) {
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = loadScheduleForUpdate(supervisor, scheduleId);
        ensureMutable(schedule);
        UpdateScheduleVehicleRequest.VehiclePayload vehicle = request.getVehicle();
        String plate = VehicleRegistrationSupport.normalizeOrNull(vehicle.getNumber());
        if (plate == null) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "vehicle number is required (ERP placeholder '-' is not stored)");
        }
        String vehicleTypeCode = VehicleTypeSupport.toStorageCode(vehicle.getVehicleType());
        if (vehicle.getVehicleType() != null
                && !vehicle.getVehicleType().isBlank()
                && vehicleTypeCode == null) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED, "vehicle type must be P (PRIMARY) or S (SECONDARY)");
        }
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        String supervisorCode = supervisor.getSupervisor().getCode();
        scheduleRepository.updateVehicle(
                supervisorCode,
                normalized,
                plate,
                vehicle.getDriverName().trim(),
                vehicle.getDriverMobile().trim(),
                vehicleTypeCode,
                supervisorCode);
        ScheduleVehicleDto dto = new ScheduleVehicleDto();
        dto.setNumber(plate);
        dto.setDriverName(vehicle.getDriverName().trim());
        dto.setDriverMobile(vehicle.getDriverMobile().trim());
        dto.setVehicleType(VehicleTypeSupport.toApiLabel(vehicleTypeCode));
        return UpdateScheduleVehicleResponse.builder()
                .success(true)
                .message("Vehicle updated")
                .scheduleId(normalized)
                .vehicle(dto)
                .updatedAt(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.now().atOffset(ZoneOffset.ofHoursMinutes(5, 30))))
                .build();
    }

    /** Only hard stops: cancelled indent or closed schedule — not lifting/delivery {@code COMPLETED}. */
    private void ensureMutable(LiftingSchedule schedule) {
        if (schedule.getStatus() == ScheduleStatus.CLOSED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is closed");
        }
        if (schedule.getLiftingStatus() != null
                && "CANCELLED".equalsIgnoreCase(schedule.getLiftingStatus().trim())) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is cancelled");
        }
    }

    private LiftingSchedule loadScheduleForUpdate(AuthenticatedSupervisor supervisor, String scheduleId) {
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        LiftingSchedule schedule = scheduleRepository
                .findForActionByScheduleIdAndSupervisorId(normalized, supervisor.getSupervisor().getCode())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", normalized));
        supervisorModulePermissionService.requireScheduleAccess(supervisor, schedule);
        return schedule;
    }

    private void validateDevice(AuthenticatedSupervisor supervisor, String deviceId) {
        if (!supervisor.getDeviceId().equals(deviceId.trim())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "deviceId does not match authenticated session");
        }
    }
}
