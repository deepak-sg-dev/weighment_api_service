package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.domain.SupervisorProfile;
import com.suguna.weighment_api_service.dto.auth.AllowedModuleDto;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.integration.oracle.SupervisorModuleSqlClient;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.repository.DeviceRegistry;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SupervisorModulePermissionServiceTest {

    private SupervisorModuleSqlClient sqlClient;
    private SupervisorModulePermissionService permissionService;

    @BeforeEach
    void setUp() {
        sqlClient = mock(SupervisorModuleSqlClient.class);
        permissionService = new SupervisorModulePermissionService(
                sqlClient, mock(DeviceRegistry.class), new OracleErpProperties());
    }

    @Test
    void mapsScheduleSourceToModuleCode() {
        LiftingSchedule retail = new LiftingSchedule();
        retail.setOrderSource("RETAIL");
        LiftingSchedule wholesale = new LiftingSchedule();
        wholesale.setOrderSource("MOBILE");
        LiftingSchedule breeder = new LiftingSchedule();
        breeder.setOrderSource("BREEDER");

        assertEquals(AppModuleCodes.RETAIL_BROILER, permissionService.moduleForSchedule(retail));
        assertEquals(AppModuleCodes.WHOLESALE_BROILER, permissionService.moduleForSchedule(wholesale));
        assertEquals(AppModuleCodes.BREEDER_CULLS, permissionService.moduleForSchedule(breeder));
    }

    @Test
    void employeeWithoutMappedModulesIsDenied() {
        AuthenticatedSupervisor supervisor = employee("039324", 2025L);
        when(sqlClient.findActiveModules("039324", 2025L)).thenReturn(List.of());

        assertTrue(permissionService.listAllowedModules(supervisor).isEmpty());
        assertThrows(ApiException.class, () -> permissionService.requireModule(supervisor, AppModuleCodes.RETAIL_BROILER));
        LiftingSchedule retail = new LiftingSchedule();
        retail.setOrderSource("RETAIL");
        assertFalse(permissionService.allowsSchedule(supervisor, retail));
    }

    @Test
    void employeeWithRetailModuleCanAccessRetailOnly() {
        AuthenticatedSupervisor supervisor = employee("039324", 2025L);
        when(sqlClient.findActiveModules("039324", 2025L))
                .thenReturn(List.of(AllowedModuleDto.builder()
                        .moduleId(1L)
                        .code(AppModuleCodes.RETAIL_BROILER)
                        .name("Retail Broiler")
                        .displayOrder(1)
                        .build()));

        LiftingSchedule retail = new LiftingSchedule();
        retail.setOrderSource("RETAIL");
        LiftingSchedule wholesale = new LiftingSchedule();
        wholesale.setOrderSource("MOBILE");

        assertTrue(permissionService.allowsSchedule(supervisor, retail));
        assertFalse(permissionService.allowsSchedule(supervisor, wholesale));
        permissionService.requireModule(supervisor, AppModuleCodes.RETAIL_BROILER);
        assertThrows(
                ApiException.class, () -> permissionService.requireModule(supervisor, AppModuleCodes.WHOLESALE_BROILER));
    }

    @Test
    void driverSkipsModuleChecks() {
        AuthenticatedSupervisor driver = new AuthenticatedSupervisor(
                "DEV1",
                SupervisorProfile.builder().id("1").code("TN34R4567").active(true).build(),
                "DRIVER",
                "TN34R4567");
        LiftingSchedule retail = new LiftingSchedule();
        retail.setOrderSource("RETAIL");

        permissionService.requireModule(driver, AppModuleCodes.BREEDER_CULLS);
        assertTrue(permissionService.allowsSchedule(driver, retail));
        assertTrue(permissionService.listAllowedModules(driver).isEmpty());
    }

    private static AuthenticatedSupervisor employee(String code, Long ledgerId) {
        return new AuthenticatedSupervisor(
                "DEV1",
                SupervisorProfile.builder()
                        .id("1")
                        .code(code)
                        .ledgerId(ledgerId)
                        .active(true)
                        .build());
    }
}
