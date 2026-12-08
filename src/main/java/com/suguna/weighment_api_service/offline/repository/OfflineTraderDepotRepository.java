package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineTraderDepot;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineTraderDepotRepository extends JpaRepository<OfflineTraderDepot, Long> {

    List<OfflineTraderDepot> findByCustomerId(Long customerId);
}
