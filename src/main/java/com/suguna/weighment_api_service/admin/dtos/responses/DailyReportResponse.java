package com.suguna.weighment_api_service.admin.dtos.responses;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyReportResponse {

    private String schCode;
    private String farmerName;
    private String farmCode;
    private String customerName;
    private String customerCode;
    private String supervisorCode;
    private String supervisorName;
    private String dcNumber;
    private String weighmentStartDate;
    private String weighmentStartTime;
    private String weighmentEndTime;
    private String vehicleNo;
    private BigDecimal weightOfBirds;
    private Integer noOfBirds;
    private String birdType;
    private BigDecimal avgWeight;
    private BigDecimal feedStockBag;
    private String branchCode;
    private String schDate;
    private String deliveryStartTime;
    private String deliveryEndTime;
}
