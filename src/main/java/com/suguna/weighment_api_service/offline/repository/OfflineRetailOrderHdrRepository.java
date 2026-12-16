package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineRetailOrderHdr;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface OfflineRetailOrderHdrRepository extends JpaRepository<OfflineRetailOrderHdr, Long> {

    @Query("SELECT COALESCE(MAX(h.headerId), 0) FROM OfflineRetailOrderHdr h")
    Long findMaxHeaderId();
}
