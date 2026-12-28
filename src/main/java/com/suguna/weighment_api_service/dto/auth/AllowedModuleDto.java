package com.suguna.weighment_api_service.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class AllowedModuleDto {

    private Long moduleId;
    private String code;
    private String name;
    private Integer displayOrder;
}
