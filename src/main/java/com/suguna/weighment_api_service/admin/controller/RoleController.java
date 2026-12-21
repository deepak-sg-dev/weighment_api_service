package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateRoleRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRolePermissionsRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRoleRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CreateRoleResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.services.RoleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/roles")
@Tag(
        name = "Role Management",
        description = "Role and menu permission management APIs"
)
public class RoleController {

    @Autowired
    @Qualifier("onlineRoleService")
    private RoleService onlineService;

    @Autowired
    @Qualifier("offlineRoleService")
    private RoleService offlineService;

    private RoleService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @PostMapping
    public CreateRoleResponseDTO createRole(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody CreateRoleRequestDTO request) {

        return resolveService(dbMode).createRole(request);
    }

    @GetMapping
    public RoleListResponseDTO getRoles(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {

        return resolveService(dbMode).getRoles();
    }

    @GetMapping("/{roleId}")
    public RoleDetailResponseDTO getRole(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long roleId) {

        return resolveService(dbMode).getRole(roleId);
    }

    @PatchMapping("/{roleId}")
    public UpdateResponseDTO updateRole(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long roleId,
            @RequestBody UpdateRoleRequestDTO request) {

        return resolveService(dbMode).updateRole(roleId, request);
    }

    @DeleteMapping("/{roleId}")
    public UpdateResponseDTO toggleRoleStatus(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long roleId) {

        return resolveService(dbMode).toggleRoleStatus(roleId);
    }

    @PatchMapping("/{roleId}/permissions")
    public UpdateResponseDTO updatePermissions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long roleId,
            @RequestBody UpdateRolePermissionsRequestDTO request) {

        return resolveService(dbMode).updatePermissions(roleId, request);
    }
}
