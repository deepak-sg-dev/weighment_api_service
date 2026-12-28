package com.suguna.weighment_api_service.admin.dtos.responses;

import lombok.Data;

@Data
public class AdminLoginResponseDTO {

    private String accessToken;

    private Long expiresIn;

    private UserInfo user;

    @Data
    public static class UserInfo {

        private Long id;

        private String username;

        private String role;
    }
}