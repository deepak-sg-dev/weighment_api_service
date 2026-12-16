package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.services.MenuService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineMenu;
import com.suguna.weighment_api_service.offline.repository.OfflineMenuRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineAdminMenuService")
@ConditionalOnOfflineEnabled
public class OfflineMenuServiceImpl implements MenuService {

    private static final String APP_NAME = "WMT_APP";

    @Autowired
    private OfflineMenuRepository menuRepository;

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public MenuListResponseDTO getMenus(
            String search,
            String status,
            String menuType) {

        List<MenuItemDTO> items = menuRepository
                .findByApplicationOrderBySeqAsc(APP_NAME)
                .stream()
                .filter(m -> search == null
                        || search.isBlank()
                        || (m.getMenuName() != null && m.getMenuName().toLowerCase().contains(search.toLowerCase()))
                        || (m.getMenuPath() != null && m.getMenuPath().toLowerCase().contains(search.toLowerCase())))
                .filter(m -> status == null
                        || status.isBlank()
                        || "ALL".equalsIgnoreCase(status)
                        || status.equalsIgnoreCase(m.getStatus()))
                .filter(m -> menuType == null
                        || menuType.isBlank()
                        || "ALL".equalsIgnoreCase(menuType)
                        || menuType.equalsIgnoreCase(m.getMenuType()))
                .map(m -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(m.getId() != null ? m.getId() : m.getTempId());
                    dto.setName(m.getMenuName());
                    dto.setPath(m.getMenuPath());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public MenuListResponseDTO getParentMenus() {

        List<MenuItemDTO> items = menuRepository
                .findByApplicationAndMenuTypeAndStatusOrderBySeqAsc(
                        APP_NAME,
                        "MAIN",
                        "A")
                .stream()
                .map(m -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(m.getId() != null ? m.getId() : m.getTempId());
                    dto.setName(m.getMenuName());
                    dto.setPath(m.getMenuPath());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);

        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO createMenu(
            CreateMenuRequestDTO request) {

        OfflineMenu menu = new OfflineMenu();

        menu.setMenuName(request.getMenuName());
        menu.setMenuPath(request.getMenuPath());
        menu.setApplication(APP_NAME);
        menu.setParentId(request.getParentId());
        menu.setMenuType(mapMenuType(request.getMenuType()));
        menu.setMenuFor("EMPLOYEE");
        menu.setSeq(request.getSeq());
        menu.setStatus(mapStatus(request.getStatus()));
        menu.setRefSource("OFFLINE");
        menu.setIsDeleted(0L);
        menu.setCreatedAt(LocalDateTime.now());
        menu.setUpdatedAt(LocalDateTime.now());

        menuRepository.save(menu);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);

        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateMenu(
            Long menuId,
            UpdateMenuRequestDTO request) {

        OfflineMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new RuntimeException("Menu not found"));

        if (request.getMenuName() != null) {
            menu.setMenuName(request.getMenuName());
        }

        if (request.getMenuPath() != null) {
            menu.setMenuPath(request.getMenuPath());
        }

        if (request.getParentId() != null) {
            menu.setParentId(request.getParentId());
        }

        if (request.getMenuType() != null) {
            menu.setMenuType(mapMenuType(request.getMenuType()));
        }

        if (request.getSeq() != null) {
            menu.setSeq(request.getSeq());
        }

        if (request.getStatus() != null) {
            menu.setStatus(mapStatus(request.getStatus()));
        }

        menu.setUpdatedAt(LocalDateTime.now());
        menuRepository.save(menu);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);

        return response;
    }

    private String mapStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        if ("ACTIVE".equalsIgnoreCase(status)) {
            return "A";
        }
        if ("INACTIVE".equalsIgnoreCase(status)) {
            return "I";
        }
        return status;
    }

    private String mapMenuType(String menuType) {
        if (menuType == null || menuType.isBlank()) {
            return null;
        }
        if ("MENU".equalsIgnoreCase(menuType)) {
            return "MAIN";
        }
        if ("SUBMENU".equalsIgnoreCase(menuType)
                || "CHILD".equalsIgnoreCase(menuType)) {
            return "CHILD";
        }
        return menuType;
    }
}
