package com.suguna.weighment_api_service.admin.dtos.responses;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ModuleDropdownDTO {

    private Long moduleId;
    private String code;
    private String name;
    private Integer displayOrder;
}
