package com.suguna.weighment_api_service.offline.dtos;

import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OfflineScheduleCustomerLineDTO {

    private String customerCode;

    private String customerName;

    private String vehicleNo;

    private BigDecimal weight;

    private Integer quantity;
}
