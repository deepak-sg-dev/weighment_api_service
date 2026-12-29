package com.suguna.weighment_api_service.admin.services.impl;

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
import com.suguna.weighment_api_service.admin.entities.Device;
import com.suguna.weighment_api_service.admin.entities.OrganizationBranch;
import com.suguna.weighment_api_service.admin.entities.Supervisor;
import com.suguna.weighment_api_service.admin.repositories.DeviceRepository;
import com.suguna.weighment_api_service.admin.repositories.OrganizationBranchRepository;
import com.suguna.weighment_api_service.admin.repositories.SupervisorRepository;
import com.suguna.weighment_api_service.admin.services.DeviceService;
import com.suguna.weighment_api_service.admin.specifications.DeviceSpecification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service("onlineDeviceService")
public class DeviceServiceImpl implements DeviceService {

    @Autowired
    private DeviceRepository repository;

    @Autowired
    private OrganizationBranchRepository organizationBranchRepository;

    @Autowired
    private SupervisorRepository supervisorRepository;

    @Override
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

        // Resolve matching Branch IDs and Supervisor Codes when searching by name
        Set<BigDecimal> matchingBranchIds = Collections.emptySet();
        Set<String> matchingSupervisorCodes = Collections.emptySet();

        if (search != null && !search.isBlank()) {
            String searchLower = search.trim().toLowerCase();

            matchingBranchIds = organizationBranchRepository.findAll().stream()
                    .filter(b -> b.getBranchId() != null && b.getBranchName() != null
                            && b.getBranchName().toLowerCase().contains(searchLower))
                    .map(b -> BigDecimal.valueOf(b.getBranchId()))
                    .collect(Collectors.toSet());

            matchingSupervisorCodes = supervisorRepository.findAll().stream()
                    .filter(s -> "WMT_APP".equalsIgnoreCase(s.getApplication()))
                    .filter(s -> s.getEmpCode() != null && s.getEmpName() != null
                            && s.getEmpName().toLowerCase().contains(searchLower))
                    .map(Supervisor::getEmpCode)
                    .collect(Collectors.toSet());
        }

        // Deterministic sort prevents Oracle pagination from returning duplicate rows across pages
        Sort sort = Sort.by(Sort.Direction.DESC, "creationDate")
                .and(Sort.by(Sort.Direction.ASC, "androidId"))
                .and(Sort.by(Sort.Direction.ASC, "empCode"));
        Pageable pageable = PageRequest.of(page - 1, limit, sort);

        Page<Device> devices = repository.findAll(
                DeviceSpecification.filter(
                        "WMT_APP",
                        branchId,
                        search,
                        matchingBranchIds,
                        matchingSupervisorCodes),
                pageable);

        // 1. Collect distinct branch IDs and supervisor codes from the current page
        Set<Long> branchIds = devices.getContent().stream()
                .map(Device::getOrganizationId)
                .filter(Objects::nonNull)
                .map(BigDecimal::longValue)
                .collect(Collectors.toSet());

        Set<String> supervisorCodes = devices.getContent().stream()
                .map(Device::getEmpCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.toSet());

        // 2. Fetch branch and supervisor names in bulk
        Map<Long, String> branchNameMap = branchIds.isEmpty()
                ? Collections.emptyMap()
                : organizationBranchRepository.findByBranchIdIn(branchIds).stream()
                .filter(b -> b.getBranchId() != null && b.getBranchName() != null)
                .collect(Collectors.toMap(
                        OrganizationBranch::getBranchId,
                        OrganizationBranch::getBranchName,
                        (existing, replacement) -> existing));

        Map<String, String> supervisorNameMap = supervisorCodes.isEmpty()
                ? Collections.emptyMap()
                : supervisorRepository.findByEmpCodeInAndApplication(supervisorCodes, "WMT_APP").stream()
                .filter(s -> s.getEmpCode() != null && s.getEmpName() != null)
                .collect(Collectors.toMap(
                        Supervisor::getEmpCode,
                        Supervisor::getEmpName,
                        (existing, replacement) -> existing));

        // 3. Map entities to DTOs
        List<DeviceItemDTO> items = devices.getContent()
                .stream()
                .map(device -> {
                    DeviceItemDTO dto = new DeviceItemDTO();
                    dto.setId(device.getAndroidId());
                    dto.setImei(
                            device.getDeviceId() != null ? device.getDeviceId().toPlainString() : null);

                    Long orgId = device.getOrganizationId() != null
                            ? device.getOrganizationId().longValue()
                            : null;
                    dto.setBranchId(orgId);
                    dto.setBranchName(orgId != null ? branchNameMap.get(orgId) : null);

                    dto.setSupervisorId(
                            device.getEmpId() != null ? device.getEmpId().longValue() : null);
                    String empCode = device.getEmpCode();
                    String resolvedSupName = (empCode != null) ? supervisorNameMap.get(empCode) : null;
                    dto.setSupervisorName(resolvedSupName != null ? resolvedSupName : device.getEmpName());

                    dto.setStatus(
                            "A".equalsIgnoreCase(device.getStatus()) ? "ACTIVE" : "INACTIVE");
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
    public DeviceDetailResponseDTO getDeviceById(String id) {

        Device device = repository.findFirstByAndroidId(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        DeviceDetailResponseDTO dto = new DeviceDetailResponseDTO();
        dto.setId(device.getAndroidId());
        dto.setImei(
                device.getDeviceId() != null ? device.getDeviceId().toPlainString() : null);

        Long orgId = device.getOrganizationId() != null ? device.getOrganizationId().longValue() : null;
        dto.setBranchId(orgId);
        if (orgId != null) {
            organizationBranchRepository.findByBranchIdIn(Collections.singleton(orgId))
                    .stream()
                    .filter(b -> b.getBranchName() != null)
                    .findFirst()
                    .ifPresent(branch -> dto.setBranchName(branch.getBranchName()));
        }

        dto.setSupervisorId(
                device.getEmpId() != null ? device.getEmpId().longValue() : null);
        if (device.getEmpCode() != null && !device.getEmpCode().isBlank()) {
            String resolvedSupName = supervisorRepository
                    .findByEmpCodeAndApplication(device.getEmpCode(), "WMT_APP")
                    .map(Supervisor::getEmpName)
                    .orElse(device.getEmpName());
            dto.setSupervisorName(resolvedSupName);
        } else {
            dto.setSupervisorName(device.getEmpName());
        }

        dto.setStatus(
                "A".equalsIgnoreCase(device.getStatus()) ? "ACTIVE" : "INACTIVE");

        return dto;
    }

    @Override
    public CreateDeviceResponseDTO createDevice(CreateDeviceRequestDTO request) {

        // 1. Resolve unified identifier from either 'imei' or 'deviceId'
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

        Device device = new Device();

        // Store exact string identifier in ANDROIDID
        device.setAndroidId(rawIdentifier);

        // Always save DEVICE_ID as 0
        device.setDeviceId(BigDecimal.ZERO);

        device.setOrganizationId(BigDecimal.valueOf(request.getBranchId()));
        device.setEmpId(BigDecimal.valueOf(request.getSupervisorId()));

        // Composite @Id EMP_CODE cannot be null: use supervisorCode if provided, else fallback to supervisorId
        String empCode = (request.getSupervisorCode() != null && !request.getSupervisorCode().isBlank())
                ? request.getSupervisorCode().trim()
                : String.valueOf(request.getSupervisorId());
        device.setEmpCode(empCode);

        // Optional supervisorName
        if (request.getSupervisorName() != null && !request.getSupervisorName().isBlank()) {
            device.setEmpName(request.getSupervisorName().trim());
        }

        // Optional ledgerId: use provided value or default to 0
        if (request.getLedgerId() != null) {
            device.setLedgerId(BigDecimal.valueOf(request.getLedgerId()));
        } else {
            device.setLedgerId(BigDecimal.ZERO);
        }

        // Composite @Id APPLICATION: aligned with getDevices("WMT_APP")
        device.setApplication("WMT_APP");

        device.setCreatedBy(BigDecimal.valueOf(2680));
        device.setStatus("A");
        device.setUserType("EMPLOYEE");

        Date now = new Date();
        device.setCreationDate(now);
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);
        device.setUpdatedBy(BigDecimal.valueOf(2680));

        Device savedDevice = repository.save(device);

        CreateDeviceResponseDTO response = new CreateDeviceResponseDTO();
        response.setId(savedDevice.getDeviceId().longValue());

        return response;
    }

    @Override
    public UpdateDeviceResponseDTO updateDevice(
            String deviceId,
            UpdateDeviceRequestDTO request) {

        Device device = repository.findFirstByAndroidId(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        // Resolve new identifier if provided in either 'deviceId' or 'imei'
        String newIdentifier = null;
        if (request.getDeviceId() != null && !request.getDeviceId().isBlank()) {
            newIdentifier = request.getDeviceId().trim();
        } else if (request.getImei() != null && !request.getImei().isBlank()) {
            newIdentifier = request.getImei().trim();
        }

        if (newIdentifier != null && !newIdentifier.equals(device.getAndroidId())) {
            if (repository.existsByAndroidId(newIdentifier)) {
                throw new RuntimeException("Device Id / IMEI already exists");
            }
            device.setAndroidId(newIdentifier);
        }

        if (request.getBranchId() != null) {
            device.setOrganizationId(BigDecimal.valueOf(request.getBranchId()));
        }

        if (request.getSupervisorId() != null) {
            device.setEmpId(BigDecimal.valueOf(request.getSupervisorId()));
        }

        if (request.getLedgerId() != null) {
            device.setLedgerId(BigDecimal.valueOf(request.getLedgerId()));
        }

        Date now = new Date();
        device.setUpdatedBy(BigDecimal.valueOf(2680));
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);

        repository.save(device);

        UpdateDeviceResponseDTO response = new UpdateDeviceResponseDTO();
        response.setUpdated(true);

        return response;
    }

    @Override
    public UpdateDeviceStatusResponseDTO updateDeviceStatus(
            String deviceId,
            UpdateDeviceStatusRequestDTO request) {

        Device device = repository.findFirstByAndroidId(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        if (request == null || request.getStatus() == null || request.getStatus().isBlank()) {
            boolean isCurrentlyActive = "A".equalsIgnoreCase(device.getStatus());
            device.setStatus(isCurrentlyActive ? "I" : "A");
        } else {
            String st = request.getStatus().trim().toUpperCase();
            if ("ACTIVE".equals(st) || "A".equals(st)) {
                device.setStatus("A");
            } else if ("INACTIVE".equals(st) || "I".equals(st)) {
                device.setStatus("I");
            } else {
                throw new RuntimeException("Invalid status: " + request.getStatus());
            }
        }

        Date now = new Date();
        device.setUpdatedBy(BigDecimal.valueOf(2680));
        device.setUpdationDate(now);
        device.setLastUpdatedDate(now);

        repository.save(device);

        UpdateDeviceStatusResponseDTO response = new UpdateDeviceStatusResponseDTO();
        response.setUpdated(true);

        return response;
    }
}
