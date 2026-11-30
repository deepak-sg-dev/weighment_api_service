package com.suguna.weighment_api_service.admin.repositories;

import com.suguna.weighment_api_service.admin.entities.BirdsWeighmentEntity_1;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface DailyReportRepository
        extends JpaRepository<BirdsWeighmentEntity_1, Long>,
        JpaSpecificationExecutor<BirdsWeighmentEntity_1> {
}
