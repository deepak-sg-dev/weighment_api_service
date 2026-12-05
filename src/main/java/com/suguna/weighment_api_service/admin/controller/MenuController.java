package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateMenuRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.services.MenuService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/menus")
@Tag(
        name = "Menu Management",
        description = "Menu management APIs"
)
public class MenuController {

    @Autowired
    @Qualifier("onlineAdminMenuService")
    private MenuService onlineService;

    @Autowired
    @Qualifier("offlineAdminMenuService")
    private MenuService offlineService;

    private MenuService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @GetMapping
    public MenuListResponseDTO getMenus(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String menuType) {

        return resolveService(dbMode).getMenus(
                search,
                status,
                menuType);
    }

    @GetMapping("/parents")
    public MenuListResponseDTO getParentMenus(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {

        return resolveService(dbMode).getParentMenus();
    }

    @PostMapping
    public UpdateResponseDTO createMenu(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody CreateMenuRequestDTO request) {

        return resolveService(dbMode).createMenu(request);
    }

    @PatchMapping("/{menuId}")
    public UpdateResponseDTO updateMenu(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long menuId,
            @RequestBody UpdateMenuRequestDTO request) {

        return resolveService(dbMode).updateMenu(
                menuId,
                request);
    }
}
