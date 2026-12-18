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

        List<MenuItemDTO> items = allMenus.stream()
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
                    dto.setId(m.getId());
                    dto.setName(m.getMenuName());
                    dto.setPath(m.getMenuPath());
                    dto.setParentId(m.getParentId());
                    dto.setParentMenuName(
                            m.getParentId() != null ? menuNameById.get(m.getParentId()) : null
                    );
                    dto.setSeq(m.getSeq());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);

        return response;
    }

    @Override
    public MenuListResponseDTO getParentMenus() {

        List<MenuItemDTO> items = menuRepository
                .findByApplicationAndMenuTypeAndStatusOrderBySeqAsc(
                        APP_NAME,
                        "MAIN",
                        "A")
                .stream()
                .map(m -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(m.getId());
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
        menu.setStatus(mapStatus(request.getStatus()));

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

        if (request.getStatus() != null) {
            menu.setStatus(mapStatus(request.getStatus()));
        }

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
