package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.responses.BranchAccessDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PermissionResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserContextResponseDTO;
import com.suguna.weighment_api_service.admin.services.UserContextService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineUserContextService")
@ConditionalOnOfflineEnabled
public class OfflineUserContextServiceImpl implements UserContextService {

    private final JdbcTemplate jdbcTemplate;

    public OfflineUserContextServiceImpl(@Qualifier("offlineDataSource") DataSource offlineDataSource) {
        this.jdbcTemplate = new JdbcTemplate(offlineDataSource);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public PermissionResponseDTO getPermissions(Long userId) {
        Map<String, Object> user = findUserById(userId);
        Long roleId = toLong(user.get("role_id"));
        RoleDTO roleDTO = findRoleById(roleId);

        PermissionResponseDTO response = new PermissionResponseDTO();
        response.setRole(roleDTO);
        response.setBranchAccess(getAccessibleBranches(userId));
        response.setPermissions(fetchPermissionsForRole(roleId));
        response.setScope("ASSIGNED_BRANCHES");

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public UserContextResponseDTO getUserContext(Long userId) {
        Map<String, Object> user = findUserById(userId);
        Long roleId = toLong(user.get("role_id"));
        RoleDTO roleDTO = findRoleById(roleId);

        UserContextResponseDTO response = new UserContextResponseDTO();
        response.setId(toLong(user.get("id")));
        response.setName((String) user.get("name"));
        response.setRole(roleDTO);
        response.setBranchAccess(getAccessibleBranches(userId));
        response.setPermissions(fetchPermissionsForRole(roleId));
        response.setScope("ASSIGNED_BRANCHES");

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<BranchAccessDTO> getAccessibleBranches(Long userId) {
        String sql = """
                SELECT m.branch_id, o.branch_name
                FROM tbl_user_branch_mapping m
                INNER JOIN tbl_organization o ON o.branch_id = m.branch_id
                WHERE m.user_id = ? AND UPPER(m.status) = 'A'
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            BranchAccessDTO dto = new BranchAccessDTO();
            dto.setId(rs.getLong("branch_id"));
            dto.setName(rs.getString("branch_name"));
            return dto;
        }, userId);
    }

    private Map<String, Object> findUserById(Long userId) {
        List<Map<String, Object>> users = jdbcTemplate.queryForList(
                "SELECT id, name, role_id FROM tbl_users WHERE id = ? LIMIT 1",
                userId
        );
        if (users.isEmpty()) {
            throw new RuntimeException("User not found");
        }
        return users.get(0);
    }

    private RoleDTO findRoleById(Long roleId) {
        if (roleId == null) {
            throw new RuntimeException("Role not found");
        }
        List<Map<String, Object>> roles = jdbcTemplate.queryForList(
                "SELECT id, role_name FROM tbl_roles WHERE id = ? LIMIT 1",
                roleId
        );
        if (roles.isEmpty()) {
            throw new RuntimeException("Role not found");
        }
        Map<String, Object> role = roles.get(0);
        RoleDTO roleDTO = new RoleDTO();
        roleDTO.setId(toLong(role.get("id")));
        roleDTO.setName((String) role.get("role_name"));
        roleDTO.setDisplayName((String) role.get("role_name"));
        return roleDTO;
    }

    private List<String> fetchPermissionsForRole(Long roleId) {
        String sql = """
                SELECT m.menu_name, a.can_read, a.can_write, a.can_update, a.can_delete
                FROM tbl_role_menu_mapping a
                INNER JOIN tbl_menus m ON m.id = a.menu_id
                WHERE a.role_id = ? AND UPPER(a.status) = 'A'
                """;

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, roleId);
        List<String> permissions = new ArrayList<>();

        for (Map<String, Object> row : rows) {
            String menuName = (String) row.get("menu_name");
            if (menuName == null) {
                continue;
            }

            String module = menuName
                    .trim()
                    .toLowerCase()
                    .replaceAll("[^a-z0-9]+", ".")
                    .replaceAll("^\\.|\\.$", "");

            if ("retail".equals(module) || "wholesale".equals(module)) {
                continue;
            }

            if ("Y".equalsIgnoreCase((String) row.get("can_read"))) {
                permissions.add(module + ".read");
            }
            if ("Y".equalsIgnoreCase((String) row.get("can_write"))) {
                permissions.add(module + ".write");
            }
            if ("Y".equalsIgnoreCase((String) row.get("can_update"))) {
                permissions.add(module + ".update");
            }
            if ("Y".equalsIgnoreCase((String) row.get("can_delete"))) {
                permissions.add(module + ".delete");
            }
        }

        return permissions;
    }

    private Long toLong(Object val) {
        return val instanceof Number ? ((Number) val).longValue() : null;
    }
}
