package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineTrader;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineTraderRepository extends JpaRepository<OfflineTrader, Long> {
}
