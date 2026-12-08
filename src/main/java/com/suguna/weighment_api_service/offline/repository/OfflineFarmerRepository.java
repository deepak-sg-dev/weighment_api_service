package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineFarmer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineFarmerRepository extends JpaRepository<OfflineFarmer, Long> {

    List<OfflineFarmer> findByBranchCode(String branchCode);
}
