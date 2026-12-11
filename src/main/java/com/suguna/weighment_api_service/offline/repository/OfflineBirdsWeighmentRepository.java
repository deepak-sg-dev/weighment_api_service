package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineBirdsWeighment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OfflineBirdsWeighmentRepository extends JpaRepository<OfflineBirdsWeighment, Long> {
}
