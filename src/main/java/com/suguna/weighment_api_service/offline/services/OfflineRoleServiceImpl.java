package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateRoleRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.RoleMenuDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRolePermissionsRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRoleRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CreateRoleResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleListItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RoleListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RolePermissionDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UpdateResponseDTO;
import com.suguna.weighment_api_service.admin.services.RoleService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineMenu;
import com.suguna.weighment_api_service.offline.entity.OfflineRole;
import com.suguna.weighment_api_service.offline.entity.OfflineRoleMenuAccess;
import com.suguna.weighment_api_service.offline.repository.OfflineMenuRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRoleMenuAccessRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRoleRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineRoleService")
@ConditionalOnOfflineEnabled
public class OfflineRoleServiceImpl implements RoleService {

    @Autowired
    private OfflineRoleRepository roleRepository;

    @Autowired
    private OfflineRoleMenuAccessRepository roleMenuAccessRepository;

    @Autowired
    private OfflineMenuRepository menuRepository;

    @Override
    @Transactional("offlineTransactionManager")
    public CreateRoleResponseDTO createRole(CreateRoleRequestDTO request) {

        OfflineRole role = new OfflineRole();
        role.setApplication("WMT_APP");
        role.setRoleName(request.getRoleName());
        role.setRoleDesc(request.getRoleDescription());
        role.setRoleFor(request.getRoleFor());
        role.setStatus("A");
        role.setRefSource("OFFLINE");
        role.setCreatedAt(LocalDateTime.now());
        role.setUpdatedAt(LocalDateTime.now());

        OfflineRole savedRole = roleRepository.save(role);

        if (request.getMenus() != null) {
            for (RoleMenuDTO menu : request.getMenus()) {
                OfflineRoleMenuAccess access = new OfflineRoleMenuAccess();
                access.setTempRoleId(savedRole.getTempId());
                access.setTempMenuId(menu.getMenuId());
                access.setCanRead(Boolean.TRUE.equals(menu.getCanRead()) ? "Y" : "N");
                access.setCanWrite(Boolean.TRUE.equals(menu.getCanWrite()) ? "Y" : "N");
                access.setCanUpdate(Boolean.TRUE.equals(menu.getCanUpdate()) ? "Y" : "N");
                access.setCanDelete(Boolean.TRUE.equals(menu.getCanDelete()) ? "Y" : "N");
                access.setStatus("A");
                access.setRefSource("OFFLINE");
                access.setCreatedAt(LocalDateTime.now());
                access.setUpdatedAt(LocalDateTime.now());

                roleMenuAccessRepository.save(access);
            }
        }

        CreateRoleResponseDTO response = new CreateRoleResponseDTO();
        response.setRoleId(savedRole.getTempId());
        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public RoleListResponseDTO getRoles() {

        List<RoleListItemDTO> items = roleRepository
                .findByApplicationAndStatus("WMT_APP", "A")
                .stream()
                .map(role -> {
                    RoleListItemDTO dto = new RoleListItemDTO();
                    dto.setId(role.getId() != null ? role.getId() : role.getTempId());
                    dto.setRoleName(role.getRoleName());
                    dto.setRoleDescription(role.getRoleDesc());
                    dto.setRoleFor(role.getRoleFor());
                    dto.setApplication(role.getApplication());
                    dto.setStatus(role.getStatus());
                    return dto;
                })
                .toList();

        RoleListResponseDTO response = new RoleListResponseDTO();
        response.setItems(items);
        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public MenuListResponseDTO getMenus() {

        List<MenuItemDTO> items = menuRepository
                .findByApplicationAndStatus("WMT_APP", "A")
                .stream()
                .filter(menu -> !"Menu".equalsIgnoreCase(menu.getMenuName())
                        && !"Retail".equalsIgnoreCase(menu.getMenuName())
                        && !"Wholesale".equalsIgnoreCase(menu.getMenuName()))
                .map(menu -> {
                    MenuItemDTO dto = new MenuItemDTO();
                    dto.setId(menu.getId() != null ? menu.getId() : menu.getTempId());
                    dto.setName(menu.getMenuName());
                    dto.setPath(menu.getMenuPath());
                    return dto;
                })
                .toList();

        MenuListResponseDTO response = new MenuListResponseDTO();
        response.setItems(items);
        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public RoleDetailResponseDTO getRole(Long roleId) {

        OfflineRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new RuntimeException("Role not found"));

        List<OfflineRoleMenuAccess> accesses = roleMenuAccessRepository.findByRoleId(roleId);

        List<RolePermissionDTO> menus = accesses.stream()
                .map(access -> {
                    Long lookupMenuId = access.getMenuId() != null ? access.getMenuId() : access.getTempMenuId();
                    if (lookupMenuId == null) {
                        return null;
                    }
                    OfflineMenu menu = menuRepository.findById(lookupMenuId).orElse(null);
                    if (menu == null) {
                        return null;
                    }

                    RolePermissionDTO dto = new RolePermissionDTO();
                    dto.setMenuId(menu.getId() != null ? menu.getId() : menu.getTempId());
                    dto.setMenuName(menu.getMenuName());
                    dto.setCanRead("Y".equalsIgnoreCase(access.getCanRead()));
                    dto.setCanWrite("Y".equalsIgnoreCase(access.getCanWrite()));
                    dto.setCanUpdate("Y".equalsIgnoreCase(access.getCanUpdate()));
                    dto.setCanDelete("Y".equalsIgnoreCase(access.getCanDelete()));
                    return dto;
                })
                .filter(Objects::nonNull)
                .toList();

        RoleDetailResponseDTO response = new RoleDetailResponseDTO();
        response.setId(role.getId() != null ? role.getId() : role.getTempId());
        response.setRoleName(role.getRoleName());
        response.setRoleDescription(role.getRoleDesc());
        response.setRoleFor(role.getRoleFor());
        response.setStatus(role.getStatus());
        response.setMenus(menus);

        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateRole(Long roleId, UpdateRoleRequestDTO request) {

        OfflineRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new RuntimeException("Role not found"));

        if (request.getRoleName() != null) {
            role.setRoleName(request.getRoleName());
        }
        if (request.getRoleDescription() != null) {
            role.setRoleDesc(request.getRoleDescription());
        }
        if (request.getRoleFor() != null) {
            role.setRoleFor(request.getRoleFor());
        }
        if (request.getStatus() != null) {
            role.setStatus(mapStatus(request.getStatus()));
        }

        role.setUpdatedAt(LocalDateTime.now());
        roleRepository.save(role);

        UpdateResponseDTO response = new UpdateResponseDTO();
        response.setUpdated(true);
        return response;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updatePermissions(Long roleId, UpdateRolePermissionsRequestDTO request) {

        roleRepository.findById(roleId)
                .orElseThrow(() -> new RuntimeException("Role not found"));

        List<OfflineRoleMenuAccess> existing = roleMenuAccessRepository.findByRoleId(roleId);
        roleMenuAccessRepository.deleteAll(existing);

        if (request.getMenus() != null) {
            for (RoleMenuDTO menu : request.getMenus()) {
                OfflineRoleMenuAccess access = new OfflineRoleMenuAccess();
                access.setTempRoleId(roleId);
                access.setTempMenuId(menu.getMenuId());
                access.setCanRead(Boolean.TRUE.equals(menu.getCanRead()) ? "Y" : "N");
                access.setCanWrite(Boolean.TRUE.equals(menu.getCanWrite()) ? "Y" : "N");
                access.setCanUpdate(Boolean.TRUE.equals(menu.getCanUpdate()) ? "Y" : "N");
                access.setCanDelete(Boolean.TRUE.equals(menu.getCanDelete()) ? "Y" : "N");
                access.setStatus("A");
                access.setRefSource("OFFLINE");
                access.setCreatedAt(LocalDateTime.now());
                access.setUpdatedAt(LocalDateTime.now());

                roleMenuAccessRepository.save(access);
            }
        }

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
}
