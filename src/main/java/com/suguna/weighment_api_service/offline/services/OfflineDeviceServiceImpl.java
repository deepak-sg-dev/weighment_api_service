package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateDeviceRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateDeviceRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateDeviceStatusRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CreateDeviceResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.DeviceDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.DeviceItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.DeviceListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateDeviceResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateDeviceStatusResponseDTO;
import com.suguna.weighment_api_service.admin.services.DeviceService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineDevice;
import com.suguna.weighment_api_service.offline.repository.OfflineDeviceRepository;
import com.suguna.weighment_api_service.offline.specifications.OfflineDeviceSpecification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service("offlineDeviceService")
@ConditionalOnOfflineEnabled
public class OfflineDeviceServiceImpl implements DeviceService {

    @Autowired
    private OfflineDeviceRepository repository;

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public DeviceListResponseDTO getDevices(
            Integer page,
            Integer limit,
            String search,
            Long branchId) {

        if (page == null || page < 1) {
            page = 1;
        }

        if (limit == null || limit < 1) {
            limit = 20;
        }

        Pageable pageable = PageRequest.of(page - 1, limit);

        Page<OfflineDevice> devices = repository.findAll(
                OfflineDeviceSpecification.filter(
                        "WMT_APP",
                        branchId,
                        search),
                pageable);

        List<DeviceItemDTO> items = devices.getContent()
                .stream()
                .map(device -> {
                    DeviceItemDTO dto = new DeviceItemDTO();
                    dto.setId(device.getAndroidId());
                    dto.setImei(
                            device.getDeviceId() != null
                                    ? String.valueOf(device.getDeviceId())
                                    : null);
                    dto.setBranchId(device.getOrganizationId());
                    dto.setSupervisorId(device.getEmpId());
                    dto.setStatus(
                            "A".equalsIgnoreCase(device.getStatus())
                                    ? "ACTIVE"
                                    : "INACTIVE");
                    return dto;
                })
                .collect(Collectors.toList());

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(page);
        pagination.setLimit(limit);
        pagination.setTotal(devices.getTotalElements());

        DeviceListResponseDTO response = new DeviceListResponseDTO();
        response.setItems(items);
        response.setPagination(pagination);

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public DeviceDetailResponseDTO getDeviceById(String id) {

        OfflineDevice device = repository.findFirstByAndroidId(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        DeviceDetailResponseDTO dto = new DeviceDetailResponseDTO();
        dto.setId(device.getAndroidId());
        dto.setImei(
                device.getDeviceId() != null
                        ? String.valueOf(device.getDeviceId())
                        : null);
        dto.setBranchId(device.getOrganizationId());
        dto.setSupervisorId(device.getEmpId());
        dto.setStatus(
                "A".equalsIgnoreCase(device.getStatus())
                        ? "ACTIVE"
                        : "INACTIVE");

        return dto;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public CreateDeviceResponseDTO createDevice(CreateDeviceRequestDTO request) {

        String rawIdentifier = null;
        if (request.getImei() != null && !request.getImei().isBlank()) {
            rawIdentifier = request.getImei().trim();
        } else if (request.getDeviceId() != null && !request.getDeviceId().isBlank()) {
            rawIdentifier = request.getDeviceId().trim();
        }

        if (rawIdentifier == null) {
            throw new RuntimeException("IMEI or Device Id is required");
        }

        if (request.getBranchId() == null) {
            throw new RuntimeException("Branch Id is required");
        }

        if (request.getSupervisorId() == null) {
            throw new RuntimeException("Supervisor Id is required");
        }

        if (repository.existsByAndroidId(rawIdentifier)) {
            throw new RuntimeException("Device Id / IMEI already exists");
        }

        OfflineDevice device = new OfflineDevice();

        device.setAndroidId(rawIdentifier);
        device.setDeviceId(0L);
        device.setOrganizationId(request.getBranchId());
        device.setEmpId(request.getSupervisorId());

        String empCode = (request.getSupervisorCode() != null && !request.getSupervisorCode().isBlank())
                ? request.getSupervisorCode().trim()
                : String.valueOf(request.getSupervisorId());
        device.setEmpCode(empCode);

        if (request.getSupervisorName() != null && !request.getSupervisorName().isBlank()) {
            device.setEmpName(request.getSupervisorName().trim());
        }

        device.setLedgerId(request.getLedgerId() != null ? request.getLedgerId() : 0L);
        device.setApplication("WMT_APP");
        device.setCreatedBy(2680L);
        device.setStatus("A");
        device.setUserType("EMPLOYEE");
        device.setRefSource("OFFLINE");

        LocalDateTime now = LocalDateTime.now();
        device.setCreationDate(now);
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);
        device.setUpdatedBy(2680L);

        OfflineDevice savedDevice = repository.save(device);

        CreateDeviceResponseDTO response = new CreateDeviceResponseDTO();
        response.setId(savedDevice.getDeviceId());

        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateDeviceResponseDTO updateDevice(
            String deviceId,
            UpdateDeviceRequestDTO request) {

        OfflineDevice device = repository.findFirstByAndroidId(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        if (request.getBranchId() != null) {
            device.setOrganizationId(request.getBranchId());
        }

        if (request.getSupervisorId() != null) {
            device.setEmpId(request.getSupervisorId());
        }

        if (request.getLedgerId() != null) {
            device.setLedgerId(request.getLedgerId());
        }

        LocalDateTime now = LocalDateTime.now();
        device.setUpdatedBy(2680L);
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);

        repository.save(device);

        UpdateDeviceResponseDTO response = new UpdateDeviceResponseDTO();
        response.setUpdated(true);

        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateDeviceStatusResponseDTO updateDeviceStatus(
            String deviceId,
            UpdateDeviceStatusRequestDTO request) {

        OfflineDevice device = repository.findFirstByAndroidId(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        if ("ACTIVE".equalsIgnoreCase(request.getStatus())) {
            device.setStatus("A");
        } else if ("INACTIVE".equalsIgnoreCase(request.getStatus())) {
            device.setStatus("I");
        } else {
            throw new RuntimeException("Invalid status");
        }

        LocalDateTime now = LocalDateTime.now();
        device.setUpdatedBy(2680L);
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);

        repository.save(device);

        UpdateDeviceStatusResponseDTO response = new UpdateDeviceStatusResponseDTO();
        response.setUpdated(true);

        return response;
    }
}
