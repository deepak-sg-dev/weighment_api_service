package com.suguna.weighment_api_service.admin.services;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListResponseDTO;

public interface UserService {

    UserListResponseDTO getUsers(
            Integer page,
            Integer limit,
            String search,
            String userType,
            Long roleId,
            String status);

    UserListItemDTO getUserById(Long id);

    void createUser(CreateUserRequestDTO request);

    void updateUser(Long id, UpdateUserRequestDTO request);

    default void deactivateUser(Long id) {
        UserListItemDTO current = getUserById(id);
        boolean isCurrentlyActive = "ACTIVE".equalsIgnoreCase(current.getStatus())
                || "A".equalsIgnoreCase(current.getStatus());

        UpdateUserRequestDTO req = new UpdateUserRequestDTO();
        req.setActive(!isCurrentlyActive);
        updateUser(id, req);
    }
}
