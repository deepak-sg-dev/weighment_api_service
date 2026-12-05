package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineAdminConfig;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineAdminConfigRepository extends JpaRepository<OfflineAdminConfig, Long> {

    Optional<OfflineAdminConfig> findFirstByApplicationAndRegionIdIsNullAndBranchIdIsNullAndActiveOrderByIdDesc(
            String application, String active);

    Optional<OfflineAdminConfig> findFirstByApplicationAndRegionIdAndBranchIdIsNullAndActiveOrderByIdDesc(
            String application, Long regionId, String active);

    Optional<OfflineAdminConfig> findFirstByApplicationAndBranchIdAndActiveOrderByIdDesc(
            String application, Long branchId, String active);
}
