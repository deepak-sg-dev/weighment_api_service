package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.responses.BranchDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.FarmerDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.ModuleDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RegionDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.SupervisorDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.TraderDepotDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.TraderDropdownDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.VehicleDropdownDTO;
import com.suguna.weighment_api_service.admin.services.MasterService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineMasterService")
@ConditionalOnOfflineEnabled
public class OfflineMasterServiceImpl implements MasterService {

    private final JdbcTemplate jdbcTemplate;

    public OfflineMasterServiceImpl(@Qualifier("offlineDataSource") DataSource offlineDataSource) {
        this.jdbcTemplate = new JdbcTemplate(offlineDataSource);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<BranchDropdownDTO> getBranches() {
        String sql = """
                SELECT branch_id, branch_code, branch_name, disable_date
                FROM tbl_organization
                WHERE UPPER(division_name) = 'BROILER'
                ORDER BY CASE WHEN disable_date IS NULL THEN 0 ELSE 1 END ASC,
                         LOWER(branch_name) ASC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            BranchDropdownDTO dto = new BranchDropdownDTO();
            long bId = rs.getLong("branch_id");
            dto.setId(rs.wasNull() ? null : bId);
            dto.setCode(rs.getString("branch_code"));
            dto.setName(rs.getString("branch_name"));
            Date disableDate = rs.getDate("disable_date");
            dto.setStatus(disableDate == null ? "ACTIVE" : "INACTIVE");
            return dto;
        });
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<TraderDropdownDTO> getTraders(Long branchId) {
        String sql = "SELECT DISTINCT customer_id, customer_name FROM tbl_traders";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            TraderDropdownDTO dto = new TraderDropdownDTO();
            long custId = rs.getLong("customer_id");
            dto.setId(rs.wasNull() ? null : custId);
            dto.setName(rs.getString("customer_name"));
            return dto;
        });
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<TraderDepotDropdownDTO> getTraderDepots(Long traderId) {
        String sql = "SELECT customer_id, ship_location FROM tbl_trader_depots WHERE customer_id = ?";
        Map<String, TraderDepotDropdownDTO> uniqueDepots = new LinkedHashMap<>();

        jdbcTemplate.query(sql, rs -> {
            String location = rs.getString("ship_location");
            long custId = rs.getLong("customer_id");
            Long customerId = rs.wasNull() ? null : custId;

            if (location != null && !uniqueDepots.containsKey(location)) {
                TraderDepotDropdownDTO dto = new TraderDepotDropdownDTO();
                dto.setId(customerId);
                dto.setName(location);
                uniqueDepots.put(location, dto);
            }
        }, traderId);

        return uniqueDepots.values().stream().toList();
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<VehicleDropdownDTO> getVehicles(Long branchId) {
        String sql = "SELECT DISTINCT vehicle_no FROM tbl_vehicles WHERE operating_unit = ?";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            String vehicleNo = rs.getString("vehicle_no");
            VehicleDropdownDTO dto = new VehicleDropdownDTO();
            dto.setId(vehicleNo);
            dto.setName(vehicleNo);
            return dto;
        }, branchId);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<FarmerDropdownDTO> getFarmers(Long branchId) {
        List<String> branchCodes = jdbcTemplate.queryForList(
                "SELECT branch_code FROM tbl_organization WHERE branch_id = ? LIMIT 1",
                String.class,
                branchId
        );

        if (branchCodes.isEmpty() || branchCodes.get(0) == null) {
            throw new RuntimeException("Branch not found");
        }

        String branchCode = branchCodes.get(0);
        String sql = "SELECT DISTINCT farmer_code, farmer_name FROM tbl_farmers WHERE branch_code = ?";

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            FarmerDropdownDTO dto = new FarmerDropdownDTO();
            dto.setId(rs.getString("farmer_code"));
            dto.setName(rs.getString("farmer_name"));
            return dto;
        }, branchCode);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<SupervisorDropdownDTO> getSupervisors(Long branchId) {
        String sql = """
                SELECT emp_code, emp_name
                FROM tbl_device_data
                WHERE organization_id = ?
                  AND UPPER(application) = 'BRO-WEIGHMENT'
                  AND UPPER(status) = 'A'
                """;

        Map<String, SupervisorDropdownDTO> uniqueSupervisors = new LinkedHashMap<>();

        jdbcTemplate.query(sql, rs -> {
            String empCode = rs.getString("emp_code");
            String empName = rs.getString("emp_name");

            if (empCode != null && !uniqueSupervisors.containsKey(empCode)) {
                SupervisorDropdownDTO dto = new SupervisorDropdownDTO();
                dto.setId(empCode);
                dto.setName(empName);
                uniqueSupervisors.put(empCode, dto);
            }
        }, branchId);

        return uniqueSupervisors.values().stream().toList();
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<RegionDropdownDTO> getRegions() {
        String sql = """
                SELECT region_id, region_code, region, disable_date
                FROM tbl_organization
                WHERE UPPER(division_name) = 'BROILER' AND region_id IS NOT NULL
                """;

        Map<Long, RegionDropdownDTO> uniqueRegions = new LinkedHashMap<>();

        jdbcTemplate.query(sql, rs -> {
            long regId = rs.getLong("region_id");
            if (rs.wasNull()) {
                return;
            }

            uniqueRegions.computeIfAbsent(regId, id -> {
                try {
                    RegionDropdownDTO dto = new RegionDropdownDTO();
                    dto.setId(regId);
                    dto.setCode(rs.getString("region_code"));
                    dto.setName(rs.getString("region"));
                    Date disableDate = rs.getDate("disable_date");
                    dto.setStatus(disableDate == null ? "ACTIVE" : "INACTIVE");
                    return dto;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        });

        return uniqueRegions.values().stream().toList();
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<ModuleDropdownDTO> getModules() {
        String sql = """
                SELECT module_id, module_code, module_name, display_order
                FROM tbl_app_module_master
                WHERE UPPER(TRIM(app_code)) = 'WMT_APP'
                  AND UPPER(TRIM(active_flag)) = 'Y'
                ORDER BY display_order, module_id
                """;
        try {
            return jdbcTemplate.query(sql, (rs, rowNum) -> {
                ModuleDropdownDTO dto = new ModuleDropdownDTO();
                dto.setModuleId(rs.getLong("module_id"));
                dto.setCode(rs.getString("module_code"));
                dto.setName(rs.getString("module_name"));
                int order = rs.getInt("display_order");
                dto.setDisplayOrder(rs.wasNull() ? null : order);
                return dto;
            });
        } catch (RuntimeException ex) {
            return List.of();
        }
    }
}
