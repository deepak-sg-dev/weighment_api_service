package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.ChangePasswordRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.ForgotPasswordRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.LoginRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.RefreshTokenRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CurrentUserResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.LoginResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/auth")
@Tag(
        name = "Admin Authentication",
        description = "Admin authentication and user management APIs"
)
public class AdminAuthController {

    @Autowired
    @Qualifier("onlineAuthService")
    private AuthService onlineAuthService;

    @Autowired
    @Qualifier("offlineAuthService")
    private AuthService offlineAuthService;

    private AuthService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineAuthService : onlineAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponseDTO>> login(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody LoginRequestDTO request) {

        return Response.success(
                "Login successful",
                resolveService(dbMode).login(request)
        );
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse<LoginResponseDTO>> refreshToken(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody RefreshTokenRequestDTO request) {

        return Response.success(
                "Token refreshed successfully",
                resolveService(dbMode).refreshToken(request)
        );
    }

    @PostMapping("/change-password/{userId}")
    public ResponseEntity<ApiResponse<String>> changePassword(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId,
            @RequestBody ChangePasswordRequestDTO request) {

        resolveService(dbMode).changePassword(userId, request);

        return Response.success(
                "Password changed successfully",
                "SUCCESS"
        );
    }

    @GetMapping("/current-user/{userId}")
    public ResponseEntity<ApiResponse<CurrentUserResponseDTO>> getCurrentUser(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId) {

        return Response.success(
                "Current user details fetched successfully",
                resolveService(dbMode).getCurrentUser(userId)
        );
    }

    @PostMapping("/logout/{userId}")
    public ResponseEntity<ApiResponse<String>> logout(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long userId) {

        resolveService(dbMode).logout(userId);

        return Response.success(
                "Logout successful",
                "SUCCESS"
        );
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<String>> forgotPassword(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody ForgotPasswordRequestDTO request) {

        resolveService(dbMode).forgotPassword(request.getUsername());

        return Response.success(
                "Password reset request submitted",
                "SUCCESS"
        );
    }
}
