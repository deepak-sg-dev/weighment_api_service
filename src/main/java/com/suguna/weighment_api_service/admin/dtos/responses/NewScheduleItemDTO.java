package com.suguna.weighment_api_service.admin.dtos.responses;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NewScheduleItemDTO {

    private String scheduleNo;
    private String branchName;

    // Retail-specific fields
    private String customerNameInternal;
    private String customerNameExternal;
    private String deliveryStatus;

    // Wholesale-specific fields
    private String traderCode;
    private String traderName;

    // Common fields
    private String vehicleNo;
    private String date;
    private String liftingStatus;
    private String breed;
    private Double quantity;
    private Double weight;
    private String supervisorName;
}
