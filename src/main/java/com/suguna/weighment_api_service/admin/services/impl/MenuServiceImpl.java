package com.suguna.weighment_api_service.admin.services.impl;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.entities.Menu;
import com.suguna.weighment_api_service.admin.repositories.MenuRepository;
import com.suguna.weighment_api_service.admin.services.MenuService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service("onlineAdminMenuService")
public class MenuServiceImpl implements MenuService {

    private static final String APP_NAME = "WMT_APP";

    @Autowired
    private MenuRepository menuRepository;

    @Override
    public MenuListResponseDTO getMenus(
            String search,
            String status,
            String menuType) {

        List<Menu> allMenus = menuRepository.findByApplicationOrderBySeqAsc(APP_NAME);

        Map<Long, String> menuNameById = allMenus.stream()
                .collect(Collectors.toMap(
                        Menu::getId,
                        Menu::getMenuName,
                        (existing, replacement) -> existing
                ));

        String normalizedStatus = mapStatus(status);
        String normalizedType = mapMenuType(menuType);

        String trimmedSearch = (search != null) ? search.trim().toLowerCase() : null;
        String cleanIdSearch = (trimmedSearch != null && trimmedSearch.startsWith("#"))
                ? trimmedSearch.substring(1)
                : trimmedSearch;

        List<MenuItemDTO> items = allMenus.stream()
                .filter(m -> matchesSearch(m, menuNameById, trimmedSearch, cleanIdSearch))
                .filter(m -> normalizedStatus == null
                        || "ALL".equalsIgnoreCase(normalizedStatus)
                        || normalizedStatus.equalsIgnoreCase(m.getStatus()))
                .filter(m -> normalizedType == null
                        || "ALL".equalsIgnoreCase(normalizedType)
                        || normalizedType.equalsIgnoreCase(m.getMenuType()))
                .map(m -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(m.getId());
                    dto.setName(m.getMenuName());
                    dto.setPath(m.getMenuPath());
                    dto.setParentId(m.getParentId());
                    dto.setParentMenuName(
                            m.getParentId() != null ? menuNameById.get(m.getParentId()) : null
                    );
                    dto.setSeq(m.getSeq());
                    dto.setStatus(m.getStatus());
                    dto.setMenuType(m.getMenuType());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);

        return response;
    }

    private boolean matchesSearch(
            Menu m,
            Map<Long, String> menuNameById,
            String trimmedSearch,
            String cleanIdSearch) {

        if (trimmedSearch == null || trimmedSearch.isBlank()) {
            return true;
        }

        // 1. ID (supports "5", "#5", "135", etc.)
        if (m.getId() != null && String.valueOf(m.getId()).contains(cleanIdSearch)) {
            return true;
        }

        // 2. Menu Name
        if (m.getMenuName() != null && m.getMenuName().toLowerCase().contains(trimmedSearch)) {
            return true;
        }

        // 3. Route Path
        if (m.getMenuPath() != null && m.getMenuPath().toLowerCase().contains(trimmedSearch)) {
            return true;
        }

        // 4. Parent Menu Name
        if (m.getParentId() != null) {
            String parentName = menuNameById.get(m.getParentId());
            if (parentName != null && parentName.toLowerCase().contains(trimmedSearch)) {
                return true;
            }
        }

        // 5. Menu Type (matches DB "MAIN"/"CHILD" and UI "MENU"/"SUBMENU")
        if (m.getMenuType() != null) {
            String dbType = m.getMenuType().toLowerCase();
            String uiType = "MAIN".equalsIgnoreCase(dbType) ? "menu" : "submenu";
            if (dbType.contains(trimmedSearch) || uiType.contains(trimmedSearch)) {
                return true;
            }
        }

        // 6. Sequence Number
        if (m.getSeq() != null && String.valueOf(m.getSeq()).contains(trimmedSearch)) {
            return true;
        }

        // 7. Status (matches DB "A"/"I" and UI "Active"/"Inactive")
        if (m.getStatus() != null) {
            String dbStatus = m.getStatus().toLowerCase();
            String uiStatus = "A".equalsIgnoreCase(dbStatus) ? "active" : "inactive";
            if (dbStatus.contains(trimmedSearch) || uiStatus.contains(trimmedSearch)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public MenuListResponseDTO getParentMenus() {

        List<MenuItemDTO> items = menuRepository
                .findByApplicationOrderBySeqAsc(APP_NAME)
                .stream()
                .filter(m -> "MAIN".equalsIgnoreCase(m.getMenuType()))
                .filter(m -> "A".equalsIgnoreCase(m.getStatus()) || "I".equalsIgnoreCase(m.getStatus()))
                .map(m -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(m.getId());
                    dto.setName(m.getMenuName());
                    dto.setPath(m.getMenuPath());
                    dto.setStatus(m.getStatus());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);

        return response;
    }

    @Override
    public UpdateResponseDTO createMenu(
            CreateMenuRequestDTO request) {

        Menu menu = new Menu();

        menu.setMenuName(request.getMenuName());
        menu.setMenuPath(request.getMenuPath());
        menu.setApplication(APP_NAME);
        menu.setParentId(request.getParentId());
        menu.setMenuType(mapMenuType(request.getMenuType()));
        menu.setMenuFor("EMPLOYEE");
        menu.setSeq(request.getSeq());

        String mapped = mapStatus(request.getStatus());
        menu.setStatus(mapped != null ? mapped : "A");

        menuRepository.save(menu);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);

        return response;
    }

    @Override
    public UpdateResponseDTO updateMenu(
            Long menuId,
            UpdateMenuRequestDTO request) {

        Menu menu = menuRepository.findById(menuId)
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

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            menu.setStatus(mapStatus(request.getStatus()));
        }

        menuRepository.save(menu);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);

        return response;
    }

    public UpdateResponseDTO toggleMenuStatus(Long menuId) {
        Menu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new RuntimeException("Menu not found"));

        boolean isCurrentlyActive = "A".equalsIgnoreCase(menu.getStatus());
        menu.setStatus(isCurrentlyActive ? "I" : "A");

        menuRepository.save(menu);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);

        return response;
    }

    private String mapStatus(String status) {

        if (status == null || status.isBlank()) {
            return null;
        }

        String trimmed = status.trim().toUpperCase();

        if ("ACTIVE".equals(trimmed) || "A".equals(trimmed) || "TRUE".equals(trimmed)) {
            return "A";
        }

        if ("INACTIVE".equals(trimmed) || "I".equals(trimmed) || "FALSE".equals(trimmed)) {
            return "I";
        }

        return trimmed;
    }

    private String mapMenuType(String menuType) {

        if (menuType == null || menuType.isBlank()) {
            return null;
        }

        String trimmed = menuType.trim().toUpperCase();

        if ("MENU".equals(trimmed) || "MAIN".equals(trimmed)) {
            return "MAIN";
        }

        if ("SUBMENU".equals(trimmed) || "CHILD".equals(trimmed)) {
            return "CHILD";
        }

        return trimmed;
    }
}
