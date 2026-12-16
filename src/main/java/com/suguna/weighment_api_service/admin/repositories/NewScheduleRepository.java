package com.suguna.weighment_api_service.admin.repositories;

import com.suguna.weighment_api_service.entity.SugMaiBirdsLiftingOrder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface NewScheduleRepository
        extends JpaRepository<SugMaiBirdsLiftingOrder, String>,
        JpaSpecificationExecutor<SugMaiBirdsLiftingOrder> {

    List<SugMaiBirdsLiftingOrder> findByErpindentid(String erpindentid);
}
