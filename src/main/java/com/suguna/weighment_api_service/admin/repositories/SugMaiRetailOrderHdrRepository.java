package com.suguna.weighment_api_service.admin.repositories;

import com.suguna.weighment_api_service.admin.entities.SugMaiRetailOrderHdr;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface SugMaiRetailOrderHdrRepository extends JpaRepository<SugMaiRetailOrderHdr, BigDecimal> {
    List<SugMaiRetailOrderHdr> findByBrBranchCodeInAndVehicleNoIn(
            Collection<String> branchCodes,
            Collection<String> vehicleNos
    );
}
