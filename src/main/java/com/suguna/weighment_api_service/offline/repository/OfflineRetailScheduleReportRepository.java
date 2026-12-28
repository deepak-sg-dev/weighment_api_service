package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface OfflineRetailScheduleReportRepository
        extends JpaRepository<OfflineBirdsLiftingOrder, Long>,
        JpaSpecificationExecutor<OfflineBirdsLiftingOrder> {
}
