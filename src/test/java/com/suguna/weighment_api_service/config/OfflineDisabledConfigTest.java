package com.suguna.weighment_api_service.config;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.admin.services.UserService;
import org.junit.jupiter.api.Test;

class OfflineDisabledConfigTest {

    @Test
    void disabledOfflineServiceDoesNotOpenPostgres() {
        UserService users = new OfflineDisabledConfig().offlineUserService();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> users.getUserById(1L));

        assertTrue(ex.getMessage().contains("offline.enabled"));
    }
}
