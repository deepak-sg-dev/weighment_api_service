package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.BranchAccessDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PermissionResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.UserContextResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.UserContextService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/user-context")
@Tag(
        name = "User Context & Permissions",
        description = "User context, role and permission APIs"
)
public class UserContextController {

    @Autowired
    @Qualifier("onlineUserContextService")
    private UserContextService onlineService;

    @Autowired
    @Qualifier("offlineUserContextService")
    private UserContextService offlineService;

    private UserContextService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @GetMapping("/permissions/{userId}")
    public ResponseEntity<ApiResponse<PermissionResponseDTO>> getPermissions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId) {

        return Response.success(
                "Permissions fetched successfully",
                resolveService(dbMode).getPermissions(userId)
        );
    }

    @GetMapping("/me/{userId}")
    public ResponseEntity<ApiResponse<UserContextResponseDTO>> getUserContext(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId) {

        return Response.success(
                "User context fetched successfully",
                resolveService(dbMode).getUserContext(userId)
        );
    }

    @GetMapping("/branches/{userId}")
    public ResponseEntity<ApiResponse<List<BranchAccessDTO>>> getBranches(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId) {

        return Response.success(
                "Branches fetched successfully",
                resolveService(dbMode).getAccessibleBranches(userId)
        );
    }
}
