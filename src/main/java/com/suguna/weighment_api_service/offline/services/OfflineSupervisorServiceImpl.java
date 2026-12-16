package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorResponseDTO;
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
            dto.setDeviceImei(deviceId != null ? String.valueOf(deviceId) : null);
            dto.setNLineId(rs.getString("line_id"));
            dto.setStatus("A".equalsIgnoreCase(dbStatus) ? "ACTIVE" : "INACTIVE");
            return dto;
        }, supervisorId, APPLICATION);

        if (results.isEmpty()) {
            throw new RuntimeException("Supervisor not found");
        }

        return results.get(0);
    }
}
