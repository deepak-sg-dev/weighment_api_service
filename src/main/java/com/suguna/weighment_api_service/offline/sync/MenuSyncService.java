package com.suguna.weighment_api_service.offline.sync;

import com.suguna.weighment_api_service.admin.entities.Menu;
import com.suguna.weighment_api_service.admin.repositories.MenuRepository;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineMenu;
import com.suguna.weighment_api_service.offline.repository.OfflineMenuRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@ConditionalOnOfflineEnabled
@RequiredArgsConstructor
public class MenuSyncService {

    private static final String APP_NAME = "WMT_APP";
    private static final String SOURCE_ORACLE = "ORACLE";

    private final MenuRepository oracleMenuRepository;
    private final OfflineMenuRepository offlineMenuRepository;

    // Runs 5 seconds after application startup, then every 60 seconds after completion
    @Scheduled(initialDelay = 5000, fixedDelay = 60000)
    @Transactional("offlineTransactionManager")
    public void syncMenusFromOracle() {
        LocalDateTime syncTime = LocalDateTime.now();

        try {
            // Uses your existing MenuRepository method
            List<Menu> oracleMenus = oracleMenuRepository.findByApplicationOrderBySeqAsc(APP_NAME);

            if (oracleMenus.isEmpty()) {
                log.info("No menus found in Oracle for application: {}", APP_NAME);
                return;
            }

            Map<Long, OfflineMenu> existingByOracleId = offlineMenuRepository
                    .findByRefSource(SOURCE_ORACLE)
                    .stream()
                    .filter(m -> m.getId() != null)
                    .collect(Collectors.toMap(
                            OfflineMenu::getId,
                            Function.identity(),
                            (existing, duplicate) -> existing
                    ));

            List<OfflineMenu> recordsToSave = new ArrayList<>();

            for (Menu ora : oracleMenus) {
                OfflineMenu pg = existingByOracleId.getOrDefault(ora.getId(), new OfflineMenu());

                pg.setId(ora.getId());
                pg.setApplication(ora.getApplication());
                pg.setMenuName(ora.getMenuName());
                pg.setMenuPath(ora.getMenuPath());
                pg.setParentId(ora.getParentId());
                pg.setMenuType(ora.getMenuType());
                pg.setMenuFor(ora.getMenuFor());
                pg.setSeq(ora.getSeq());
                pg.setStatus(ora.getStatus());

                if (pg.getIsDeleted() == null) {
                    pg.setIsDeleted(0L);
                }

                if (pg.getTempId() == null) {
                    pg.setCreatedAt(syncTime);
                }

                pg.setUpdatedAt(syncTime);
                pg.setRefSource(SOURCE_ORACLE);
                pg.setSyncAt(syncTime);

                recordsToSave.add(pg);
            }

            offlineMenuRepository.saveAll(recordsToSave);
            log.info("Successfully synced {} menus from Oracle to Postgres at {}", recordsToSave.size(), syncTime);

        } catch (Exception e) {
            log.error("Failed to sync menus from Oracle to Postgres: {}", e.getMessage(), e);
        }
    }
}
