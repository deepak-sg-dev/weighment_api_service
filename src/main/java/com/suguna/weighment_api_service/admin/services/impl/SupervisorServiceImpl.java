package com.suguna.weighment_api_service.admin.services.impl;

import com.suguna.weighment_api_service.admin.dtos.requests.SaveSupervisorModulesRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.entities.OrganizationMV;
import com.suguna.weighment_api_service.admin.entities.Supervisor;
import com.suguna.weighment_api_service.admin.repositories.OrganizationMVRepository;
import com.suguna.weighment_api_service.admin.repositories.SupervisorRepository;
import com.suguna.weighment_api_service.admin.services.SupervisorService;
import com.suguna.weighment_api_service.admin.specifications.SupervisorSpecification;
import com.suguna.weighment_api_service.integration.oracle.SupervisorModuleAdminSqlClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service("onlineSupervisorService")
public class SupervisorServiceImpl implements SupervisorService {

    private static final String APPLICATION = "BRO-WEIGHMENT";
    private static final String DEVICE_APPLICATION = "WMT_APP";

    @Autowired
    private SupervisorRepository supervisorRepository;

    @Autowired
    private OrganizationMVRepository organizationMVRepository;

    @Autowired
    private SupervisorModuleAdminSqlClient supervisorModuleAdminSqlClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public SupervisorListResponseDTO getSupervisors(
            Integer page,
            Integer limit,
            String search,
            Long branchId,
            String status) {

        Pageable pageable = PageRequest.of(
                page - 1,
                limit,
                Sort.by(Sort.Direction.ASC, "empName"));

        Page<Supervisor> supervisors = supervisorRepository.findAll(
                SupervisorSpecification.filter(
                        APPLICATION,
                        branchId,
                        "A",
                        search),
                pageable);

        Set<Long> branchIds = supervisors.getContent().stream()
                .map(Supervisor::getOrganizationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> branchNameMap = branchIds.isEmpty()
                ? Collections.emptyMap()
                : organizationMVRepository.findAllById(branchIds).stream()
                .collect(Collectors.toMap(
                        OrganizationMV::getBranchId,
                        OrganizationMV::getBranchName,
                        (existing, replacement) -> existing
                ));

        List<SupervisorResponseDTO> items = supervisors.getContent()
                .stream()
                .map(supervisor -> mapSupervisor(
                        supervisor,
                        branchNameMap.get(supervisor.getOrganizationId())))
                .toList();

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(page);
        pagination.setLimit(limit);
        pagination.setTotal(supervisors.getTotalElements());

        SupervisorListResponseDTO response = new SupervisorListResponseDTO();
        response.setItems(items);
        response.setPagination(pagination);

        return response;
    }

    @Override
    public SupervisorResponseDTO getSupervisor(String supervisorId) {
        Supervisor supervisor = requireSupervisor(supervisorId);

        String branchName = null;
        if (supervisor.getOrganizationId() != null) {
            branchName = organizationMVRepository.findById(supervisor.getOrganizationId())
                    .map(OrganizationMV::getBranchName)
                    .orElse(null);
        }

        SupervisorResponseDTO dto = mapSupervisor(supervisor, branchName);
        Long ledgerId = resolveLedgerId(supervisor);
        dto.setModules(supervisorModuleAdminSqlClient.findSupervisorModules(supervisor.getEmpCode(), ledgerId));
        return dto;
    }

    @Override
    @Transactional
    public UpdateResponseDTO saveSupervisorModules(SaveSupervisorModulesRequestDTO request) {
        if (request == null || request.getSupervisorId() == null || request.getSupervisorId().isBlank()) {
            throw new RuntimeException("supervisorId is required");
        }
        return updateSupervisorModules(request.getSupervisorId(), request);
    }

    @Override
    @Transactional
    public UpdateResponseDTO updateSupervisorModules(String supervisorId, SaveSupervisorModulesRequestDTO request) {
        Supervisor supervisor = requireSupervisor(supervisorId);
        SaveSupervisorModulesRequestDTO body = request != null ? request : new SaveSupervisorModulesRequestDTO();
        if (body.getDeviceId() != null) {
            updateDeviceId(supervisor.getEmpCode(), body.getDeviceId());
            supervisor.setDeviceId(body.getDeviceId());
        }
        if (body.getModules() != null) {
            List<String> unknown = supervisorModuleAdminSqlClient.unknownModuleCodes(body.getModules());
            if (!unknown.isEmpty()) {
                throw new RuntimeException("Unknown module: " + String.join(", ", unknown));
            }
            Long ledgerId = resolveLedgerId(supervisor);
            supervisorModuleAdminSqlClient.replaceSupervisorModules(
                    supervisor.getEmpCode(), ledgerId, body.getModules(), body.getUpdatedBy());
        }

        UpdateResponseDTO dto = new UpdateResponseDTO();
        dto.setUpdated(true);
        return dto;
    }

    private Supervisor requireSupervisor(String supervisorId) {
        return supervisorRepository
                .findByEmpCodeAndApplication(supervisorId, APPLICATION)
                .or(() -> supervisorRepository.findByEmpCodeAndApplication(supervisorId, DEVICE_APPLICATION))
                .orElseThrow(() -> new RuntimeException("Supervisor not found"));
    }

    private void updateDeviceId(String empCode, Long deviceId) {
        jdbcTemplate.update(
                """
                UPDATE sug_mai_devicedata
                   SET device_id = ?
                 WHERE TRIM(emp_code) = TRIM(?)
                   AND UPPER(application) IN (?, ?)
                """,
                deviceId,
                empCode,
                APPLICATION,
                DEVICE_APPLICATION);
    }

    private Long resolveLedgerId(Supervisor supervisor) {
        if (supervisor.getLedgerId() != null) {
            return supervisor.getLedgerId();
        }
        List<Long> ledgers = jdbcTemplate.query(
                """
                SELECT ledger_id
                  FROM sug_mai_devicedata
                 WHERE TRIM(emp_code) = TRIM(?)
                   AND UPPER(application) IN (?, ?)
                   AND ledger_id IS NOT NULL
                 ORDER BY CASE WHEN UPPER(application) = ? THEN 0 ELSE 1 END
                """,
                (rs, rowNum) -> rs.getLong("ledger_id"),
                supervisor.getEmpCode(),
                DEVICE_APPLICATION,
                APPLICATION,
                DEVICE_APPLICATION);
        return ledgers.isEmpty() ? null : ledgers.get(0);
    }

    private SupervisorResponseDTO mapSupervisor(Supervisor supervisor, String branchName) {
        SupervisorResponseDTO dto = new SupervisorResponseDTO();
        dto.setSupervisorId(supervisor.getEmpCode());
        dto.setName(supervisor.getEmpName());
        dto.setBranchId(supervisor.getOrganizationId());
        dto.setBranchName(branchName);
        dto.setMobile(supervisor.getContactNumber());
        dto.setSupervisorCode(supervisor.getEmpCode());
        dto.setDeviceId(supervisor.getDeviceId());
        dto.setDeviceImei(
                supervisor.getDeviceId() != null
                        ? String.valueOf(supervisor.getDeviceId())
                        : null);
        dto.setNLineId(supervisor.getLineId());
        dto.setStatus(
                "A".equalsIgnoreCase(supervisor.getStatus())
                        ? "ACTIVE"
                        : "INACTIVE");
        return dto;
    }
}
