package com.suguna.weighment_api_service.admin.dtos.requests;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaveSupervisorModulesRequestDTO {

    private String supervisorId;
    private Long deviceId;
    private List<String> modules;
    private Long updatedBy;
}
