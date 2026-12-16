package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderDtl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface OfflineRetailOrderDtlRepository extends JpaRepository<OfflineRetailOrderDtl, Long> {

    @Query("SELECT COALESCE(MAX(d.lineId), 0) FROM OfflineRetailOrderDtl d")
    Long findMaxLineId();
}
