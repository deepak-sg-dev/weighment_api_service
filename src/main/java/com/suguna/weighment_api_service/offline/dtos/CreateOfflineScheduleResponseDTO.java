package com.suguna.weighment_api_service.offline.dtos;

import java.math.BigDecimal;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class CreateOfflineScheduleResponseDTO {

    private Long tempId;

    private String offIndentId;

    private String orderCategory;

    private String branchCode;

    private String supervisorEmpCode;

    private String scheduleDate;

    private Integer customerCount;

    private BigDecimal totalWeight;

    private Integer totalQuantity;

    private String status;
}
