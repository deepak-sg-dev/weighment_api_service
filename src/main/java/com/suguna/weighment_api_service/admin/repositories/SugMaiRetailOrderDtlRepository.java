package com.suguna.weighment_api_service.admin.repositories;

import com.suguna.weighment_api_service.admin.entities.SugMaiRetailOrderDtl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface SugMaiRetailOrderDtlRepository extends JpaRepository<SugMaiRetailOrderDtl, BigDecimal> {
    List<SugMaiRetailOrderDtl> findByHeaderIdInOrderByLineIdAsc(Collection<BigDecimal> headerIds);
}
