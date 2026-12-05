package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineRoleMenuAccess;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineRoleMenuAccessRepository extends JpaRepository<OfflineRoleMenuAccess, Long> {

    List<OfflineRoleMenuAccess> findByRoleId(Long roleId);

    List<OfflineRoleMenuAccess> findByRoleIdAndStatus(Long roleId, String status);

    List<OfflineRoleMenuAccess> findByTempRoleIdAndStatus(Long tempRoleId, String status);
}
