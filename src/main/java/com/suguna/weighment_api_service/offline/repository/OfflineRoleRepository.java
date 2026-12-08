package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineRoleRepository extends JpaRepository<OfflineRole, Long> {
    List<OfflineRole> findByApplicationAndStatus(String application, String status);
}
