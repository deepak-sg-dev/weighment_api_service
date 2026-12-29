package com.suguna.weighment_api_service.admin.dtos.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SupervisorResponseDTO {

    private String supervisorId;

    private String supervisorCode;

    private String name;

    private Long branchId;

    private String branchName;

    private String mobile;

    private Long deviceId;

    private String deviceImei;

    private java.util.List<ModuleDropdownDTO> modules;

    @JsonProperty("nLineId")
    private String nLineId;

    @JsonProperty("nLineId")
    public String getNLineId() {
        return nLineId;
    }

    private String status;
}
