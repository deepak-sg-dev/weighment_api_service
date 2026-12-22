package com.suguna.weighment_api_service.admin.dtos.responses;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MenuItemDTO {

    private Long id;

    private String name;

    private String path;

    private Long parentId;

    private String parentMenuName;

    private Long seq;

    private String status;

    private String menuType;
}
