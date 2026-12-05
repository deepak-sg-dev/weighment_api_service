package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineVehicle;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineVehicleRepository extends JpaRepository<OfflineVehicle, Long> {

    List<OfflineVehicle> findByOperatingUnit(BigDecimal operatingUnit);
}
