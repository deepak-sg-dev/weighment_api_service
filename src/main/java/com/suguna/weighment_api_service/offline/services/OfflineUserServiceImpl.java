package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserSummaryDTO;
import com.suguna.weighment_api_service.admin.services.UserService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineRole;
import com.suguna.weighment_api_service.offline.entity.OfflineUser;
import com.suguna.weighment_api_service.offline.repository.OfflineRoleRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service("offlineUserService")
@ConditionalOnOfflineEnabled
public class OfflineUserServiceImpl implements UserService {

    private static final String APP_NAME = "WMT_APP";

    @Autowired
    private OfflineUserRepository userRepository;

    @Autowired
    private OfflineRoleRepository roleRepository;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public UserListResponseDTO getUsers(
            Integer page,
            Integer limit,
            String search,
            String userType,
            Long roleId,
            String status) {

        List<OfflineUser> allUsers =
                userRepository.findByApplicationOrderByTempIdDesc(APP_NAME);

        // 1. Summary cards across all WMT_APP users
        UserSummaryDTO summary = new UserSummaryDTO();
        summary.setTotalUsers(allUsers.size());
        summary.setActiveUsers(
                allUsers.stream()
                        .filter(u -> "A".equalsIgnoreCase(u.getStatus()))
                        .count());
        summary.setEmployeesAndStaff(
                allUsers.stream()
                        .filter(u -> u.getUserType() != null &&
                                (u.getUserType().equalsIgnoreCase("EMPLOYEE")
                                        || u.getUserType().equalsIgnoreCase("STAFF")
                                        || u.getUserType().equalsIgnoreCase("ADMIN")))
                        .count());
        summary.setPartnersAndCustomers(
                allUsers.stream()
                        .filter(u -> u.getUserType() != null &&
                                (u.getUserType().equalsIgnoreCase("PARTNER")
                                        || u.getUserType().equalsIgnoreCase("CUSTOMER")))
                        .count());

        // 2. Map role names in bulk (supporting both synced id and unsynced tempId)
        Map<Long, String> roleMap = roleRepository.findAll()
                .stream()
                .collect(Collectors.toMap(
                        r -> r.getId() != null ? r.getId() : r.getTempId(),
                        OfflineRole::getRoleName,
                        (a, b) -> a));

        // 3. Apply search, userType, roleId, and status filters
        String searchLower = (search != null && !search.isBlank())
                ? search.trim().toLowerCase()
                : null;

        List<UserListItemDTO> filtered = allUsers.stream()
                .filter(u -> userType == null || userType.isBlank()
                        || "ALL".equalsIgnoreCase(userType)
                        || userType.equalsIgnoreCase(u.getUserType()))
                .filter(u -> roleId == null
                        || roleId.equals(u.getRoleId()))
                .filter(u -> {
                    if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
                        return true;
                    }
                    if ("ACTIVE".equalsIgnoreCase(status) || "A".equalsIgnoreCase(status)) {
                        return "A".equalsIgnoreCase(u.getStatus());
                    }
                    if ("INACTIVE".equalsIgnoreCase(status) || "I".equalsIgnoreCase(status)) {
                        return "I".equalsIgnoreCase(u.getStatus());
                    }
                    return status.equalsIgnoreCase(u.getStatus());
                })
                .filter(u -> {
                    if (searchLower == null) {
                        return true;
                    }
                    boolean matchUser = u.getUserName() != null
                            && u.getUserName().toLowerCase().contains(searchLower);
                    boolean matchName = u.getName() != null
                            && u.getName().toLowerCase().contains(searchLower);
                    boolean matchEmail = u.getEmail() != null
                            && u.getEmail().toLowerCase().contains(searchLower);
                    boolean matchMobile = u.getMobile() != null
                            && String.valueOf(u.getMobile()).contains(searchLower);
                    return matchUser || matchName || matchEmail || matchMobile;
                })
                .map(u -> mapToDto(u, roleMap.get(u.getRoleId())))
                .toList();

        // 4. Paginate results
        long total = filtered.size();
        int fromIndex = Math.min((page - 1) * limit, filtered.size());
        int toIndex = Math.min(fromIndex + limit, filtered.size());
        List<UserListItemDTO> pagedItems = filtered.subList(fromIndex, toIndex);

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(page);
        pagination.setLimit(limit);
        pagination.setTotal(total);

        UserListResponseDTO response = new UserListResponseDTO();
        response.setSummary(summary);
        response.setItems(pagedItems);
        response.setPagination(pagination);

        return response;
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public UserListItemDTO getUserById(Long id) {
        OfflineUser user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!APP_NAME.equalsIgnoreCase(user.getApplication())) {
            throw new RuntimeException("User not found");
        }

        String roleName = user.getRoleId() != null
                ? roleRepository.findById(user.getRoleId())
                .map(OfflineRole::getRoleName)
                .orElse(null)
                : null;

        return mapToDto(user, roleName);
    }

    private UserListItemDTO mapToDto(OfflineUser user, String roleName) {
        UserListItemDTO dto = new UserListItemDTO();
        dto.setId(user.getId() != null ? user.getId() : user.getTempId());
        dto.setUserId(user.getUserId());
        dto.setUsername(user.getUserName());
        dto.setName(user.getName());
        dto.setMobile(
                user.getMobile() != null
                        ? String.valueOf(user.getMobile())
                        : null);
        dto.setEmail(user.getEmail());
        dto.setOrgId(user.getOrgId());
        dto.setBranchId(user.getBranchId());
        dto.setUserType(user.getUserType());
        dto.setApplication(user.getApplication());
        dto.setRoleId(user.getRoleId());
        dto.setRoleName(roleName);
        dto.setStatus(
                "A".equalsIgnoreCase(user.getStatus())
                        ? "ACTIVE"
                        : "INACTIVE");
        dto.setLastLoginAt(
                user.getLastLoginAt() != null
                        ? Timestamp.valueOf(user.getLastLoginAt())
                        : null);
        dto.setCreatedAt(
                user.getCreatedAt() != null
                        ? Timestamp.valueOf(user.getCreatedAt())
                        : null);
        return dto;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public void createUser(CreateUserRequestDTO request) {

        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            throw new RuntimeException("Username is required");
        }

        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new RuntimeException("Name is required");
        }

        if (request.getPassword() == null || request.getPassword().trim().isEmpty()) {
            throw new RuntimeException("Password is required");
        }

        if (userRepository.findByUserNameAndApplication(
                request.getUsername().trim(),
                APP_NAME
        ).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        OfflineUser user = new OfflineUser();

        user.setUserName(request.getUsername().trim());
        user.setName(request.getName().trim());

        if (request.getMobile() != null && !request.getMobile().isBlank()) {
            user.setMobile(Long.valueOf(request.getMobile()));
        }

        user.setEmail(request.getEmail());
        user.setApplication(APP_NAME);
        user.setRoleId(request.getRoleId());
        user.setBranchId(
                request.getBranchId() != null
                        ? String.valueOf(request.getBranchId())
                        : null
        );

        user.setPassword(passwordEncoder.encode(request.getPassword()));

        user.setStatus(
                Boolean.TRUE.equals(request.getActive()) ? "A" : "I"
        );
        user.setRefSource("OFFLINE");

        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setPasswordChangedAt(now);

        userRepository.save(user);
    }

    @Override
    @Transactional("offlineTransactionManager")
    public void updateUser(
            Long id,
            UpdateUserRequestDTO request) {

        OfflineUser user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getName() != null) {
            user.setName(request.getName().trim());
        }

        if (request.getMobile() != null
                && !request.getMobile().isBlank()) {
            user.setMobile(Long.valueOf(request.getMobile()));
        }

        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }

        if (request.getRoleId() != null) {
            user.setRoleId(request.getRoleId());
        }

        if (request.getBranchId() != null) {
            user.setBranchId(String.valueOf(request.getBranchId()));
        }

        if (request.getUserType() != null) {
            user.setUserType(request.getUserType());
        }

        if (request.getActive() != null) {
            user.setStatus(
                    Boolean.TRUE.equals(request.getActive())
                            ? "A"
                            : "I"
            );
        }

        if (request.getPassword() != null
                && !request.getPassword().isBlank()) {
            user.setPassword(
                    passwordEncoder.encode(request.getPassword())
            );
            user.setPasswordChangedAt(LocalDateTime.now());
        }

        user.setUpdatedAt(LocalDateTime.now());

        userRepository.save(user);
    }
}
