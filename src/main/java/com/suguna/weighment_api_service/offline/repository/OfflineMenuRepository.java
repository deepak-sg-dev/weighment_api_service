package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.offline.entity.OfflineMenu;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfflineMenuRepository extends JpaRepository<OfflineMenu, Long> {

    List<OfflineMenu> findByApplicationAndStatus(String application, String status);

    List<OfflineMenu> findByApplicationOrderBySeqAsc(String application);

    List<OfflineMenu> findByApplicationAndMenuTypeAndStatusOrderBySeqAsc(
            String application,
            String menuType,
            String status);

    // Used by MenuSyncService
    List<OfflineMenu> findByRefSource(String refSource);

    Optional<OfflineMenu> findFirstById(Long id);
}
