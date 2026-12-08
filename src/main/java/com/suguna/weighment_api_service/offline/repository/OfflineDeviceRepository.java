package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineDevice;
import com.suguna.weighment_api_service.offline.entity.OfflineDeviceId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface OfflineDeviceRepository
        extends JpaRepository<OfflineDevice, OfflineDeviceId>,
        JpaSpecificationExecutor<OfflineDevice> {

    Optional<OfflineDevice> findFirstByAndroidId(String androidId);

    boolean existsByAndroidId(String androidId);
}
