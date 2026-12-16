package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.ChangePasswordRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.LoginRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.RefreshTokenRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CurrentUserResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.LoginResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.MenuDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserDTO;
import com.suguna.weighment_api_service.admin.services.AuthService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineMenu;
import com.suguna.weighment_api_service.offline.entity.OfflineRole;
import com.suguna.weighment_api_service.offline.entity.OfflineRoleMenuAccess;
import com.suguna.weighment_api_service.offline.entity.OfflineUser;
import com.suguna.weighment_api_service.offline.repository.OfflineMenuRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRoleMenuAccessRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineRoleRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineUserRepository;
import com.suguna.weighment_api_service.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service("offlineAuthService")
@ConditionalOnOfflineEnabled
public class OfflineAuthServiceImpl implements AuthService {

    @Autowired
    private OfflineUserRepository userRepository;

    @Autowired
    private OfflineRoleRepository roleRepository;

    @Autowired
    private OfflineMenuRepository menuRepository;

    @Autowired
    private OfflineRoleMenuAccessRepository roleMenuAccessRepository;

    @Autowired
    private JwtService jwtService;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    @Transactional("offlineTransactionManager")
    public LoginResponseDTO login(LoginRequestDTO request) {
        OfflineUser user = userRepository
                .findByUserNameAndApplication(request.getUsername(), "WMT_APP")
                .orElseThrow(() -> new RuntimeException("Invalid Credentials"));

        if (!"A".equalsIgnoreCase(user.getStatus())) {
            throw new RuntimeException("Invalid Credentials");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid Credentials");
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        return buildLoginResponse(user);
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public LoginResponseDTO refreshToken(RefreshTokenRequestDTO request) {
        String token = request.getRefreshToken();

        if (token == null || token.isBlank()) {
            throw new RuntimeException("Refresh token is required");
        }

        if (!jwtService.isTokenValid(token)) {
            throw new RuntimeException("Invalid or expired refresh token");
        }

        Long userId = jwtService.extractUserId(token);
        Date tokenIssuedAt = jwtService.extractIssuedAt(token);

        OfflineUser user = userRepository
                .findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!"A".equalsIgnoreCase(user.getStatus())) {
            throw new RuntimeException("User is inactive");
        }

        if (user.getPasswordChangedAt() != null && tokenIssuedAt != null) {
            Date passwordChangedDate = Timestamp.valueOf(user.getPasswordChangedAt());
            if (tokenIssuedAt.before(passwordChangedDate)) {
                throw new RuntimeException("Token invalidated due to password change");
            }
        }

        return buildLoginResponse(user);
    }

    @Override
    @Transactional("offlineTransactionManager")
    public void changePassword(Long userId, ChangePasswordRequestDTO request) {
        OfflineUser user = userRepository
                .findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!"A".equalsIgnoreCase(user.getStatus())) {
            throw new RuntimeException("User is inactive");
        }

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new RuntimeException("Current password is incorrect");
        }

        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            throw new RuntimeException("New password must be at least 6 characters long");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new RuntimeException("New password cannot be the same as the old password");
        }

        LocalDateTime now = LocalDateTime.now();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordChangedAt(now);
        user.setUpdatedAt(now);
        user.setUpdatedBy(userId);

        userRepository.save(user);
    }

    private LoginResponseDTO buildLoginResponse(OfflineUser user) {
        Long effectiveUserId = user.getId() != null ? user.getId() : user.getTempId();

        OfflineRole role = roleRepository
                .findById(user.getRoleId())
                .orElseThrow(() -> new RuntimeException("Role not found"));

        List<OfflineRoleMenuAccess> accesses = role.getId() != null
                ? roleMenuAccessRepository.findByRoleIdAndStatus(role.getId(), "A")
                : roleMenuAccessRepository.findByTempRoleIdAndStatus(role.getTempId(), "A");

        List<String> permissions = new ArrayList<>();

        for (OfflineRoleMenuAccess access : accesses) {
            Long lookupMenuId = access.getMenuId() != null ? access.getMenuId() : access.getTempMenuId();
            if (lookupMenuId == null) {
                continue;
            }

            OfflineMenu menu = menuRepository
                    .findById(lookupMenuId)
                    .orElse(null);

            if (menu == null) {
                continue;
            }

            String module = menu.getMenuName()
                    .trim()
                    .toLowerCase()
                    .replaceAll("[^a-z0-9]+", ".");

            module = module.replaceAll("^\\.|\\.$", "");

            if ("retail".equals(module) || "wholesale".equals(module)) {
                continue;
            }

            if ("Y".equalsIgnoreCase(access.getCanRead())) {
                permissions.add(module + ".read");
            }
            if ("Y".equalsIgnoreCase(access.getCanWrite())) {
                permissions.add(module + ".write");
            }
            if ("Y".equalsIgnoreCase(access.getCanUpdate())) {
                permissions.add(module + ".update");
            }
            if ("Y".equalsIgnoreCase(access.getCanDelete())) {
                permissions.add(module + ".delete");
            }
        }

        UserDTO userDto = new UserDTO();
        userDto.setId(String.valueOf(effectiveUserId));
        userDto.setUserType(user.getUserType());
        userDto.setRole(role.getRoleName());
        userDto.setPermissions(permissions);

        String accessToken = jwtService.generateAdminAccessToken(
                effectiveUserId, user.getUserName(), role.getRoleName());

        String refreshToken = jwtService.generateAdminRefreshToken(
                effectiveUserId, user.getUserName());

        LoginResponseDTO response = new LoginResponseDTO();
        response.setAccessToken(accessToken);
        response.setRefreshToken(refreshToken);
        response.setExpiresIn(28800L);
        response.setUser(userDto);

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public CurrentUserResponseDTO getCurrentUser(Long userId) {
        OfflineUser user = userRepository
                .findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        OfflineRole role = roleRepository
                .findById(user.getRoleId())
                .orElseThrow(() -> new RuntimeException("Role not found"));

        Long effectiveUserId = user.getId() != null ? user.getId() : user.getTempId();
        Long effectiveRoleId = role.getId() != null ? role.getId() : role.getTempId();

        CurrentUserResponseDTO response = new CurrentUserResponseDTO();
        response.setUserId(effectiveUserId);
        response.setUsername(user.getUserName());
        response.setName(user.getName());
        response.setRoleId(effectiveRoleId);
        response.setRoleName(role.getRoleName());
        response.setOrgId(user.getOrgId());
        response.setUserType(user.getUserType());

        if (user.getMobile() != null) {
            response.setMobileNumber(String.valueOf(user.getMobile()));
        }

        response.setStatus(user.getStatus());

        List<OfflineRoleMenuAccess> accesses = role.getId() != null
                ? roleMenuAccessRepository.findByRoleIdAndStatus(role.getId(), "A")
                : roleMenuAccessRepository.findByTempRoleIdAndStatus(role.getTempId(), "A");

        List<MenuDTO> menus = new ArrayList<>();

        for (OfflineRoleMenuAccess access : accesses) {
            Long lookupMenuId = access.getMenuId() != null ? access.getMenuId() : access.getTempMenuId();
            if (lookupMenuId == null) {
                continue;
            }

            OfflineMenu menu = menuRepository
                    .findById(lookupMenuId)
                    .orElse(null);

            if (menu == null) {
                continue;
            }

            MenuDTO menuDto = new MenuDTO();
            menuDto.setId(menu.getId() != null ? menu.getId() : menu.getTempId());
            menuDto.setName(menu.getMenuName());
            menuDto.setPath(menu.getMenuPath());

            menus.add(menuDto);
        }

        response.setMenus(menus);
        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public void logout(Long userId) {
        userRepository
                .findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public void forgotPassword(String username) {
        userRepository
                .findByUserNameAndApplication(username, "WMT_APP")
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
