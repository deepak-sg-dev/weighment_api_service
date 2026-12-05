package com.suguna.weighment_api_service.admin.dtos.requests;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdateUserRequestDTO {
    private String username;
    private String name;
    private String mobile;
    private String email;
    private String application;
    private String userType;
    private Long roleId;
    private Object branchId;
    private List<Object> branchIds;
    private String password;
    private Boolean active;
}
