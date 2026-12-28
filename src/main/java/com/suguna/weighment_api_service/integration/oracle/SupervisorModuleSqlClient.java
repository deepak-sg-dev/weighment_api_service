package com.suguna.weighment_api_service.integration.oracle;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.dto.auth.AllowedModuleDto;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Active weighment modules for a supervisor from {@code SUG_MAI_APP_SUPERVISOR_MODULE} joined to
 * {@code SUG_MAI_APP_MODULE_MASTER}.
 */
@Component
public class SupervisorModuleSqlClient {

    static final String FIND_ACTIVE_MODULES_SQL =
            """
            SELECT m.module_id,
                   m.module_code,
                   m.module_name,
                   m.display_order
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

    public SupervisorModuleSqlClient(JdbcTemplate jdbcTemplate, OracleErpProperties erpProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.erpProperties = erpProperties;
    }

    public List<AllowedModuleDto> findActiveModules(String supervisorCode, Long ledgerId) {
        if (supervisorCode == null || supervisorCode.isBlank() || ledgerId == null) {
            return List.of();
        }
        return jdbcTemplate.query(
                FIND_ACTIVE_MODULES_SQL,
                (rs, rowNum) -> AllowedModuleDto.builder()
                        .moduleId(rs.getLong("module_id"))
                        .code(trim(rs.getString("module_code")))
                        .name(trim(rs.getString("module_name")))
                        .displayOrder(readDisplayOrder(rs.getObject("display_order")))
                        .build(),
                supervisorCode.trim(),
                supervisorCode.trim(),
                ledgerId,
                erpProperties.getDeviceLoginApplicationCode());
    }

    private static Integer readDisplayOrder(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
