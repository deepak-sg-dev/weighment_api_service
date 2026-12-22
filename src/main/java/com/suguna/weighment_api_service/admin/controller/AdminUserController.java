package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.CreateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateUserRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserListResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@Tag(
        name = "Admin Users",
        description = "User accounts and access control APIs"
)
public class AdminUserController {

    @Autowired
    @Qualifier("onlineUserService")
    private UserService onlineUserService;

    @Autowired
    @Qualifier("offlineUserService")
    private UserService offlineUserService;

    private UserService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineUserService : onlineUserService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<UserListResponseDTO>> getUsers(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String userType,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) String status) {

        return Response.success(
                "Users fetched successfully",
                resolveService(dbMode).getUsers(page, limit, search, userType, roleId, status)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserListItemDTO>> getUserById(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long id) {

        return Response.success(
                "User details fetched successfully",
                resolveService(dbMode).getUserById(id)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<String>> createUser(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody CreateUserRequestDTO request) {

        resolveService(dbMode).createUser(request);

        return Response.success(
                "User created successfully",
                "SUCCESS"
        );
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> updateUser(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long id,
            @RequestBody UpdateUserRequestDTO request) {

        resolveService(dbMode).updateUser(id, request);

        return Response.success(
                "User updated successfully",
                "SUCCESS"
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> toggleUserStatus(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long id) {

        resolveService(dbMode).deactivateUser(id);

        return Response.success(
                "User status updated successfully",
                "SUCCESS"
        );
    }
}
