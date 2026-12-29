package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.admin.dtos.responses.ModuleDropdownDTO;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Admin read/write for weighment module master and supervisor module mapping. */
@Component
public class SupervisorModuleAdminSqlClient {

    static final String FIND_MASTER_SQL =
            """
            SELECT module_id, module_code, module_name, display_order
              FROM sug_mai_app_module_master
             WHERE UPPER(TRIM(app_code)) = UPPER(TRIM(?))
               AND UPPER(TRIM(active_flag)) = 'Y'
             ORDER BY display_order, module_id
            """;

    static final String FIND_SUPERVISOR_MODULES_SQL =
            """
            SELECT m.module_id, m.module_code, m.module_name, m.display_order
              FROM sug_mai_app_supervisor_module s
              JOIN sug_mai_app_module_master m
                ON m.module_id = s.module_id
             WHERE (TRIM(s.supervisor_code) = TRIM(?)
                    OR LTRIM(TRIM(s.supervisor_code), '0') = LTRIM(TRIM(?), '0'))
               AND s.ledger_id = ?
               AND UPPER(TRIM(m.app_code)) = UPPER(TRIM(?))
               AND UPPER(TRIM(s.active_flag)) = 'Y'
               AND UPPER(TRIM(m.active_flag)) = 'Y'
             ORDER BY m.display_order, m.module_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final OracleErpProperties erpProperties;

    public SupervisorModuleAdminSqlClient(JdbcTemplate jdbcTemplate, OracleErpProperties erpProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.erpProperties = erpProperties;
    }

    public List<ModuleDropdownDTO> findMasterModules() {
        return jdbcTemplate.query(
                FIND_MASTER_SQL,
                (rs, rowNum) -> mapModule(rs.getLong("module_id"), rs.getString("module_code"),
                        rs.getString("module_name"), rs.getObject("display_order")),
                erpProperties.getDeviceLoginApplicationCode());
    }

    public List<ModuleDropdownDTO> findSupervisorModules(String supervisorCode, Long ledgerId) {
        if (supervisorCode == null || supervisorCode.isBlank() || ledgerId == null) {
            return List.of();
        }
        return jdbcTemplate.query(
                FIND_SUPERVISOR_MODULES_SQL,
                (rs, rowNum) -> mapModule(rs.getLong("module_id"), rs.getString("module_code"),
                        rs.getString("module_name"), rs.getObject("display_order")),
                supervisorCode.trim(),
                supervisorCode.trim(),
                ledgerId,
                erpProperties.getDeviceLoginApplicationCode());
    }

    public void replaceSupervisorModules(
            String supervisorCode, Long ledgerId, List<String> moduleCodes, Long updatedBy) {
        if (supervisorCode == null || supervisorCode.isBlank() || ledgerId == null) {
            throw new RuntimeException("Supervisor ledger is required to save module mapping");
        }
        List<ModuleDropdownDTO> master = findMasterModules();
        Set<String> selected = normalizeCodes(moduleCodes);
        Set<Long> selectedIds = new LinkedHashSet<>();
        for (ModuleDropdownDTO module : master) {
            if (module.getCode() != null && selected.contains(module.getCode().trim().toUpperCase(Locale.ROOT))) {
                selectedIds.add(module.getModuleId());
                upsert(supervisorCode.trim(), module.getModuleId(), ledgerId, "Y", updatedBy);
            }
        }
        for (ModuleDropdownDTO module : master) {
            if (!selectedIds.contains(module.getModuleId())) {
                upsert(supervisorCode.trim(), module.getModuleId(), ledgerId, "N", updatedBy);
            }
        }
    }

    private void upsert(String supervisorCode, Long moduleId, Long ledgerId, String activeFlag, Long updatedBy) {
        int updated = jdbcTemplate.update(
                """
                UPDATE sug_mai_app_supervisor_module
                   SET active_flag = ?,
                       updated_date = SYSDATE,
                       updated_by = ?
                 WHERE (TRIM(supervisor_code) = TRIM(?)
                        OR LTRIM(TRIM(supervisor_code), '0') = LTRIM(TRIM(?), '0'))
                   AND module_id = ?
                   AND ledger_id = ?
                """,
                activeFlag,
                updatedBy,
                supervisorCode,
                supervisorCode,
                moduleId,
                ledgerId);
        if (updated > 0) {
            return;
        }
        jdbcTemplate.update(
                """
                INSERT INTO sug_mai_app_supervisor_module
                    (supervisor_code, module_id, ledger_id, active_flag,
                     created_date, updated_date, created_by, updated_by)
                VALUES (?, ?, ?, ?, SYSDATE, SYSDATE, ?, ?)
                """,
                supervisorCode,
                moduleId,
                ledgerId,
                activeFlag,
                updatedBy,
                updatedBy);
    }

    private static Set<String> normalizeCodes(List<String> moduleCodes) {
        Set<String> selected = new LinkedHashSet<>();
        if (moduleCodes == null) {
            return selected;
        }
        for (String code : moduleCodes) {
            if (code != null && !code.isBlank()) {
                selected.add(code.trim().toUpperCase(Locale.ROOT));
            }
        }
        return selected;
    }

    private static ModuleDropdownDTO mapModule(long moduleId, String code, String name, Object displayOrder) {
        ModuleDropdownDTO dto = new ModuleDropdownDTO();
        dto.setModuleId(moduleId);
        dto.setCode(code == null ? null : code.trim());
        dto.setName(name == null ? null : name.trim());
        if (displayOrder instanceof Number number) {
            dto.setDisplayOrder(number.intValue());
        }
        return dto;
    }

    public List<String> unknownModuleCodes(List<String> moduleCodes) {
        Set<String> known = new LinkedHashSet<>();
        for (ModuleDropdownDTO module : findMasterModules()) {
            if (module.getCode() != null) {
                known.add(module.getCode().trim().toUpperCase(Locale.ROOT));
            }
        }
        List<String> unknown = new ArrayList<>();
        for (String code : normalizeCodes(moduleCodes)) {
            if (!known.contains(code)) {
                unknown.add(code);
            }
        }
        return unknown;
    }
}
