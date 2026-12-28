package com.suguna.weighment_api_service.offline.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateOfflineScheduleRequestDTO {

    private String orderCategory;

    private Long branchId;

    private String branchCode;

    private String supervisorEmpCode;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy")
    private LocalDate scheduleDate;

    private String internalCustomerCode;

    private String internalCustomerName;

    private String farmerCode;

    private String farmerName;

    private String birdType;

    private List<OfflineScheduleCustomerLineDTO> customers;

    private BigDecimal totalWeight;

    private Integer totalQuantity;

    private Long customerId;   // Optional: Trader ID
    private String depot;      // Optional: Trader Depot

}
