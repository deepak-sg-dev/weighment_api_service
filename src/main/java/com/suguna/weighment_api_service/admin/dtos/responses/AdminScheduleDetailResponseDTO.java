package com.suguna.weighment_api_service.admin.dtos.responses;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdminScheduleDetailResponseDTO {
    private String scheduleNo;
    private Long branchId;
    private String branchCode;
    private String branchName;
    private String supervisorId;
    private String supervisorName;
    private String traderId;
    private String traderName;
    private String depot;
    private String vehicleNo;
    private String pickupDate;
    private String liftingStatus;
    private String deliveryStatus;
    private String breed;
    private String saleType;
    private String scaleType;
    private String source;
    private Double plannedQuantity;
    private String farmerCode;
    private String farmerName;
    private String startedAt;
    private List<RetailDeliveryOrderDTO> deliveryOrders;

    @Data
    @Builder
    public static class RetailDeliveryOrderDTO {
        private Long lineId;
        private String customerCode;
        private String customerName;
        private Double quantity;
        private Double weight;
        private String deliveryStatus;
    }
}
