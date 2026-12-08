package com.suguna.weighment_api_service.admin.repositories;

import com.suguna.weighment_api_service.admin.entities.HzCustAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface HzCustAccountRepository extends JpaRepository<HzCustAccount, BigDecimal> {
    List<HzCustAccount> findByAccountNumberIn(Collection<String> accountNumbers);
}
