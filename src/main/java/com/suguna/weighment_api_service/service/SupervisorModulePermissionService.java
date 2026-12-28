package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.domain.DeviceRegistration;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.domain.SupervisorProfile;
import com.suguna.weighment_api_service.dto.auth.AllowedModuleDto;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.integration.oracle.SupervisorModuleSqlClient;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.repository.DeviceRegistry;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * Supervisor module access from {@code SUG_MAI_APP_SUPERVISOR_MODULE}. Driver sessions skip these
 * checks.
 */
@Service
public class SupervisorModulePermissionService {

    private final SupervisorModuleSqlClient supervisorModuleSqlClient;
    private final DeviceRegistry deviceRegistry;
    private final OracleErpProperties erpProperties;

    public SupervisorModulePermissionService(
            SupervisorModuleSqlClient supervisorModuleSqlClient,
            DeviceRegistry deviceRegistry,
            OracleErpProperties erpProperties) {
        this.supervisorModuleSqlClient = supervisorModuleSqlClient;
        this.deviceRegistry = deviceRegistry;
        this.erpProperties = erpProperties;
    }

    public List<AllowedModuleDto> listAllowedModules(AuthenticatedSupervisor supervisor) {
        if (supervisor == null || supervisor.isDriver()) {
            return List.of();
        }
        return listAllowedModules(supervisor.getSupervisor(), supervisor.getDeviceId());
    }

    public List<AllowedModuleDto> listAllowedModules(SupervisorProfile supervisor, String deviceId) {
        if (supervisor == null || supervisor.getCode() == null || supervisor.getCode().isBlank()) {
            return List.of();
        }
        Long ledgerId = resolveLedgerId(supervisor, deviceId);
        return supervisorModuleSqlClient.findActiveModules(supervisor.getCode(), ledgerId);
    }

    public boolean hasModule(AuthenticatedSupervisor supervisor, String moduleCode) {
        if (supervisor != null && supervisor.isDriver()) {
            return true;
        }
        return hasModule(listAllowedModules(supervisor), moduleCode);
    }

    public void requireAnyModule(AuthenticatedSupervisor supervisor) {
        if (supervisor != null && supervisor.isDriver()) {
            return;
        }
        if (listAllowedModules(supervisor).isEmpty()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Supervisor has no permitted weighment modules");
        }
    }

    public void requireModule(AuthenticatedSupervisor supervisor, String moduleCode) {
        if (supervisor != null && supervisor.isDriver()) {
            return;
        }
        if (!hasModule(listAllowedModules(supervisor), moduleCode)) {
            throw new ApiException(
                    ErrorCode.FORBIDDEN, "Supervisor is not permitted for module " + moduleCode);
        }
    }

    public void requireScheduleAccess(AuthenticatedSupervisor supervisor, LiftingSchedule schedule) {
        if (supervisor != null && supervisor.isDriver()) {
            return;
        }
        requireModule(supervisor, moduleForSchedule(schedule));
    }

    public boolean allowsSchedule(AuthenticatedSupervisor supervisor, LiftingSchedule schedule) {
        if (supervisor != null && supervisor.isDriver()) {
            return true;
        }
        return hasModule(listAllowedModules(supervisor), moduleForSchedule(schedule));
    }

    public String moduleForSchedule(LiftingSchedule schedule) {
        String source = schedule == null ? null : schedule.getOrderSource();
        if (source != null && BreederCullsConstants.SOURCE.equalsIgnoreCase(source.trim())) {
            return AppModuleCodes.BREEDER_CULLS;
        }
        if (source != null
                && erpProperties.getRetailLiftingSource() != null
                && source.trim().equalsIgnoreCase(erpProperties.getRetailLiftingSource().trim())) {
            return AppModuleCodes.RETAIL_BROILER;
        }
        return AppModuleCodes.WHOLESALE_BROILER;
    }

    private Long resolveLedgerId(SupervisorProfile supervisor, String deviceId) {
        if (supervisor.getLedgerId() != null) {
            return supervisor.getLedgerId();
        }
        if (deviceId == null || deviceId.isBlank()) {
            return null;
        }
        return deviceRegistry
                .findByDeviceId(deviceId)
                .map(DeviceRegistration::getSupervisor)
                .map(SupervisorProfile::getLedgerId)
                .orElse(null);
    }

    private static boolean hasModule(List<AllowedModuleDto> modules, String moduleCode) {
        if (moduleCode == null || moduleCode.isBlank() || modules == null || modules.isEmpty()) {
            return false;
        }
        String expected = moduleCode.trim().toUpperCase(Locale.ROOT);
        return modules.stream()
                .map(AllowedModuleDto::getCode)
                .filter(code -> code != null && !code.isBlank())
                .anyMatch(code -> expected.equals(code.trim().toUpperCase(Locale.ROOT)));
    }
}
