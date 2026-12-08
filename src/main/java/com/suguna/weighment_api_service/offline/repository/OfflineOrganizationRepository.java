package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineOrganization;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineOrganizationRepository extends JpaRepository<OfflineOrganization, Long> {

    // Branch queries
    Optional<OfflineOrganization> findByBranchId(Long branchId);

    Page<OfflineOrganization> findByDivisionNameIgnoreCaseAndBranchIdAndDisableDateIsNull(
            String divisionName, Long branchId, Pageable pageable);

    Page<OfflineOrganization> findByDivisionNameIgnoreCaseAndBranchNameContainingIgnoreCaseAndDisableDateIsNull(
            String divisionName, String branchName, Pageable pageable);

    Page<OfflineOrganization> findByDivisionNameIgnoreCaseAndDisableDateIsNull(
            String divisionName, Pageable pageable);

    // Region queries
    List<OfflineOrganization> findByDivisionNameIgnoreCaseAndRegionId(
            String divisionName, Long regionId);

    List<OfflineOrganization> findByDivisionNameIgnoreCaseAndRegionIdIsNotNull(
            String divisionName);

    List<OfflineOrganization> findByDivisionNameIgnoreCase(
            String divisionName);
}
