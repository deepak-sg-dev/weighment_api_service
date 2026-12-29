package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.SaveSupervisorModulesRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.ModuleDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.services.SupervisorService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineSupervisorService")
@ConditionalOnOfflineEnabled
public class OfflineSupervisorServiceImpl implements SupervisorService {

    private static final String APPLICATION = "BRO-WEIGHMENT";

    private final JdbcTemplate jdbcTemplate;

    public OfflineSupervisorServiceImpl(@Qualifier("offlineDataSource") DataSource offlineDataSource) {
        this.jdbcTemplate = new JdbcTemplate(offlineDataSource);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public SupervisorListResponseDTO getSupervisors(
            Integer page,
            Integer limit,
            String search,
            Long branchId,
            String status) {

        StringBuilder whereClause = new StringBuilder(" WHERE UPPER(d.application) = ? AND UPPER(d.status) = ? ");
        List<Object> params = new ArrayList<>();
        params.add(APPLICATION);
        params.add("A");

        if (branchId != null) {
            whereClause.append(" AND d.organization_id = ? ");
            params.add(branchId);
        }

        if (search != null && !search.trim().isEmpty()) {
            String keyword = "%" + search.trim().toLowerCase() + "%";
            whereClause.append("""
                    AND (
                        LOWER(d.emp_name) LIKE ? OR
                        LOWER(d.emp_code) LIKE ? OR
                        LOWER(d.contact_number) LIKE ? OR
                        LOWER(CAST(d.device_id AS TEXT)) LIKE ? OR
                        LOWER(COALESCE(d.line_id, '')) LIKE ?
                    )
                    """);
            params.add(keyword);
            params.add(keyword);
            params.add(keyword);
            params.add(keyword);
            params.add(keyword);
        }

        // 1. Get total count for pagination
        String countSql = "SELECT COUNT(*) FROM tbl_device_data d " + whereClause;
        Long total = jdbcTemplate.queryForObject(countSql, Long.class, params.toArray());
        if (total == null) {
            total = 0L;
        }

        // 2. Fetch paginated & sorted rows with branch_name from tbl_organization
        int offset = (page - 1) * limit;
        String dataSql = """
                SELECT d.emp_code, d.emp_name, d.organization_id, o.branch_name,
                       d.contact_number, d.device_id, d.line_id, d.status
                FROM tbl_device_data d
                LEFT JOIN tbl_organization o ON o.branch_id = d.organization_id
                """ + whereClause + " ORDER BY d.emp_name ASC LIMIT ? OFFSET ?";

        List<Object> dataParams = new ArrayList<>(params);
        dataParams.add(limit);
        dataParams.add(offset);

        List<SupervisorResponseDTO> items = jdbcTemplate.query(dataSql, (rs, rowNum) -> {
            SupervisorResponseDTO dto = new SupervisorResponseDTO();
            String empCode = rs.getString("emp_code");
            long orgId = rs.getLong("organization_id");
            Long organizationId = rs.wasNull() ? null : orgId;
            long devId = rs.getLong("device_id");
            Long deviceId = rs.wasNull() ? null : devId;
            String dbStatus = rs.getString("status");

            dto.setSupervisorId(empCode);
            dto.setName(rs.getString("emp_name"));
            dto.setBranchId(organizationId);
            dto.setBranchName(rs.getString("branch_name"));
            dto.setMobile(rs.getString("contact_number"));
            dto.setSupervisorCode(empCode);
            dto.setDeviceId(deviceId);
            dto.setDeviceImei(deviceId != null ? String.valueOf(deviceId) : null);
            dto.setNLineId(rs.getString("line_id"));
            dto.setStatus("A".equalsIgnoreCase(dbStatus) ? "ACTIVE" : "INACTIVE");
            return dto;
        }, dataParams.toArray());

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(page);
        pagination.setLimit(limit);
        pagination.setTotal(total);

        SupervisorListResponseDTO response = new SupervisorListResponseDTO();
        response.setItems(items);
        response.setPagination(pagination);

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public SupervisorResponseDTO getSupervisor(String supervisorId) {
        String sql = """
                SELECT d.emp_code, d.emp_name, d.organization_id, o.branch_name,
                       d.contact_number, d.device_id, d.line_id, d.status
                FROM tbl_device_data d
                LEFT JOIN tbl_organization o ON o.branch_id = d.organization_id
                WHERE d.emp_code = ? AND UPPER(d.application) = ?
                LIMIT 1
                """;

        List<SupervisorResponseDTO> results = jdbcTemplate.query(sql, (rs, rowNum) -> {
            SupervisorResponseDTO dto = new SupervisorResponseDTO();
            String empCode = rs.getString("emp_code");
            long orgId = rs.getLong("organization_id");
            Long organizationId = rs.wasNull() ? null : orgId;
            long devId = rs.getLong("device_id");
            Long deviceId = rs.wasNull() ? null : devId;
            String dbStatus = rs.getString("status");

            dto.setSupervisorId(empCode);
            dto.setName(rs.getString("emp_name"));
            dto.setBranchId(organizationId);
            dto.setBranchName(rs.getString("branch_name"));
            dto.setMobile(rs.getString("contact_number"));
            dto.setSupervisorCode(empCode);
            dto.setDeviceId(deviceId);
            dto.setDeviceImei(deviceId != null ? String.valueOf(deviceId) : null);
            dto.setNLineId(rs.getString("line_id"));
            dto.setStatus("A".equalsIgnoreCase(dbStatus) ? "ACTIVE" : "INACTIVE");
            return dto;
        }, supervisorId, APPLICATION);

        if (results.isEmpty()) {
            throw new RuntimeException("Supervisor not found");
        }

        SupervisorResponseDTO dto = results.get(0);
        dto.setModules(findSupervisorModules(dto.getSupervisorCode(), resolveLedgerId(dto.getSupervisorCode())));
        return dto;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO saveSupervisorModules(SaveSupervisorModulesRequestDTO request) {
        if (request == null || request.getSupervisorId() == null || request.getSupervisorId().isBlank()) {
            throw new RuntimeException("supervisorId is required");
        }
        return updateSupervisorModules(request.getSupervisorId(), request);
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateSupervisorModules(String supervisorId, SaveSupervisorModulesRequestDTO request) {
        getSupervisor(supervisorId);
        SaveSupervisorModulesRequestDTO body = request != null ? request : new SaveSupervisorModulesRequestDTO();
        if (body.getDeviceId() != null) {
            jdbcTemplate.update(
                    "UPDATE tbl_device_data SET device_id = ? WHERE emp_code = ?",
                    body.getDeviceId(),
                    supervisorId);
        }
        if (body.getModules() != null) {
            replaceSupervisorModules(
                    supervisorId, resolveLedgerId(supervisorId), body.getModules(), body.getUpdatedBy());
        }
        UpdateResponseDTO dto = new UpdateResponseDTO();
        dto.setUpdated(true);
        return dto;
    }

    private Long resolveLedgerId(String supervisorCode) {
        try {
            List<Long> ledgers = jdbcTemplate.query(
                    """
                    SELECT ledger_id FROM tbl_device_data
                    WHERE emp_code = ? AND ledger_id IS NOT NULL
                    LIMIT 1
                    """,
                    (rs, rowNum) -> rs.getLong("ledger_id"),
                    supervisorCode);
            return ledgers.isEmpty() ? 0L : ledgers.get(0);
        } catch (RuntimeException ex) {
            return 0L;
        }
    }

    private List<ModuleDropdownDTO> findSupervisorModules(String supervisorCode, Long ledgerId) {
        try {
            return jdbcTemplate.query(
                    """
                    SELECT m.module_id, m.module_code, m.module_name, m.display_order
                    FROM tbl_app_supervisor_module s
                    JOIN tbl_app_module_master m ON m.module_id = s.module_id
                    WHERE TRIM(s.supervisor_code) = TRIM(?)
                      AND s.ledger_id = ?
                      AND UPPER(TRIM(s.active_flag)) = 'Y'
                      AND UPPER(TRIM(m.active_flag)) = 'Y'
                    ORDER BY m.display_order, m.module_id
                    """,
                    (rs, rowNum) -> {
                        ModuleDropdownDTO dto = new ModuleDropdownDTO();
                        dto.setModuleId(rs.getLong("module_id"));
                        dto.setCode(rs.getString("module_code"));
                        dto.setName(rs.getString("module_name"));
                        int order = rs.getInt("display_order");
                        dto.setDisplayOrder(rs.wasNull() ? null : order);
                        return dto;
                    },
                    supervisorCode,
                    ledgerId);
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    private void replaceSupervisorModules(
            String supervisorCode, Long ledgerId, List<String> moduleCodes, Long updatedBy) {
        List<ModuleDropdownDTO> master;
        try {
            master = jdbcTemplate.query(
                    """
                    SELECT module_id, module_code, module_name, display_order
                    FROM tbl_app_module_master
                    WHERE UPPER(TRIM(active_flag)) = 'Y'
                    """,
                    (rs, rowNum) -> {
                        ModuleDropdownDTO dto = new ModuleDropdownDTO();
                        dto.setModuleId(rs.getLong("module_id"));
                        dto.setCode(rs.getString("module_code"));
                        return dto;
                    });
        } catch (RuntimeException ex) {
            throw new RuntimeException("Module master is not available offline");
        }
        java.util.Set<String> selected = new java.util.LinkedHashSet<>();
        for (String code : moduleCodes) {
            if (code != null && !code.isBlank()) {
                selected.add(code.trim().toUpperCase());
            }
        }
        for (ModuleDropdownDTO module : master) {
            String code = module.getCode() == null ? "" : module.getCode().trim().toUpperCase();
            String flag = selected.contains(code) ? "Y" : "N";
            int updated = jdbcTemplate.update(
                    """
                    UPDATE tbl_app_supervisor_module
                       SET active_flag = ?,
                           updated_date = CURRENT_TIMESTAMP,
                           updated_by = ?
                     WHERE supervisor_code = ? AND module_id = ? AND ledger_id = ?
                    """,
                    flag,
                    updatedBy,
                    supervisorCode,
                    module.getModuleId(),
                    ledgerId);
            if (updated == 0) {
                jdbcTemplate.update(
                        """
                        INSERT INTO tbl_app_supervisor_module
                            (supervisor_code, module_id, ledger_id, active_flag,
                             created_date, updated_date, created_by, updated_by)
                        VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?)
                        """,
                        supervisorCode,
                        module.getModuleId(),
                        ledgerId,
                        flag,
                        updatedBy,
                        updatedBy);
            }
        }
    }
}
