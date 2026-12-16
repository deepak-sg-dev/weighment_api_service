package com.suguna.weighment_api_service.config;

import com.suguna.weighment_api_service.admin.services.AuthService;
import com.suguna.weighment_api_service.admin.services.BranchService;
import com.suguna.weighment_api_service.admin.services.ConfigurationService;
import com.suguna.weighment_api_service.admin.services.DailyReportService;
import com.suguna.weighment_api_service.admin.services.DeviceService;
import com.suguna.weighment_api_service.admin.services.FarmerReportService;
import com.suguna.weighment_api_service.admin.services.MasterService;
import com.suguna.weighment_api_service.admin.services.MenuService;
import com.suguna.weighment_api_service.admin.services.NewScheduleService;
import com.suguna.weighment_api_service.admin.services.RegionService;
import com.suguna.weighment_api_service.admin.services.RetailScheduleReport_1Service;
import com.suguna.weighment_api_service.admin.services.RoleService;
import com.suguna.weighment_api_service.admin.services.SupervisorService;
import com.suguna.weighment_api_service.admin.services.UserContextService;
import com.suguna.weighment_api_service.admin.services.UserService;
import java.lang.reflect.Proxy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "offline.enabled", havingValue = "false", matchIfMissing = true)
public class OfflineDisabledConfig {

    private static final String DISABLED =
            "Offline Postgres is disabled. Set offline.enabled=true after that database exists.";

    @Bean("offlineUserService")
    public UserService offlineUserService() {
        return unavailable(UserService.class);
    }

    @Bean("offlineAuthService")
    public AuthService offlineAuthService() {
        return unavailable(AuthService.class);
    }

    @Bean("offlineMasterService")
    public MasterService offlineMasterService() {
        return unavailable(MasterService.class);
    }

    @Bean("offlineAdminMenuService")
    public MenuService offlineAdminMenuService() {
        return unavailable(MenuService.class);
    }

    @Bean("offlineRoleService")
    public RoleService offlineRoleService() {
        return unavailable(RoleService.class);
    }

    @Bean("offlineDeviceService")
    public DeviceService offlineDeviceService() {
        return unavailable(DeviceService.class);
    }

    @Bean("offlineConfigurationService")
    public ConfigurationService offlineConfigurationService() {
        return unavailable(ConfigurationService.class);
    }

    @Bean("offlineUserContextService")
    public UserContextService offlineUserContextService() {
        return unavailable(UserContextService.class);
    }

    @Bean("offlineBranchService")
    public BranchService offlineBranchService() {
        return unavailable(BranchService.class);
    }

    @Bean("offlineRegionService")
    public RegionService offlineRegionService() {
        return unavailable(RegionService.class);
    }

    @Bean("offlineSupervisorService")
    public SupervisorService offlineSupervisorService() {
        return unavailable(SupervisorService.class);
    }

    @Bean("offlineDailyReportService")
    public DailyReportService offlineDailyReportService() {
        return unavailable(DailyReportService.class);
    }

    @Bean("offlineFarmerReportService")
    public FarmerReportService offlineFarmerReportService() {
        return unavailable(FarmerReportService.class);
    }

    @Bean("offlineNewScheduleService")
    public NewScheduleService offlineNewScheduleService() {
        return unavailable(NewScheduleService.class);
    }

    @Bean("offlineRetailScheduleReportService")
    public RetailScheduleReport_1Service offlineRetailScheduleReportService() {
        return unavailable(RetailScheduleReport_1Service.class);
    }

    @SuppressWarnings("unchecked")
    private static <T> T unavailable(Class<T> type) {
        return (T) Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] {type},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "toString" -> type.getSimpleName() + "[offline-disabled]";
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> null;
                        };
                    }
                    throw new IllegalStateException(DISABLED);
                });
    }
}
