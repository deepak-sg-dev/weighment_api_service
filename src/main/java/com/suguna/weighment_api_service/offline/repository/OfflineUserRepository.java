package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfflineUserRepository extends JpaRepository<OfflineUser, Long> {

    List<OfflineUser> findByApplicationOrderByTempIdDesc(String application);

    Optional<OfflineUser> findByUserNameAndApplication(String userName, String application);
}
