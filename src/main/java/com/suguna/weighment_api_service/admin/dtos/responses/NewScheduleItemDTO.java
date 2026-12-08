package com.suguna.weighment_api_service.admin.dtos.responses;

import lombok.Data;

@Data
public class NewScheduleItemDTO {

    private String scheduleNo;
    private String branchName;
    private String customerNameInternal;
    private String customerNameExternal;
    private String vehicleNo;
    private String date;
    private String liftingStatus;
    private String deliveryStatus;
    private String breed;
    private Double quantity;
    private Double weight;
    private String supervisorName;
}
