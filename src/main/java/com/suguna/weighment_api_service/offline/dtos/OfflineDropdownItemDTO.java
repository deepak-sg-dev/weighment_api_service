package com.suguna.weighment_api_service.offline.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfflineDropdownItemDTO {

    private String code;

    private Long id;

    private String name;

    private String extra;
}
