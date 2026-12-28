package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_birds_weighment")
@Getter
@Setter
public class OfflineBirdsWeighment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "off_scheduleno")
    private String offScheduleNo;

    @Column(name = "trans_id")
    private Long transId;

    @Column(name = "dc_date")
    private LocalDateTime dcDate;

    @Column(name = "branch_code")
    private String branchCode;

    @Column(name = "branch_name")
    private String branchName;

    @Column(name = "farm_code")
    private String farmCode;

    @Column(name = "farm_name")
    private String farmName;

    @Column(name = "batch_id")
    private Long batchId;

    @Column(name = "customer_code")
    private String customerCode;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_location")
    private String customerLocation;

    @Column(name = "vehicle_type")
    private String vehicleType;

    @Column(name = "vehicle_no")
    private String vehicleNo;

    @Column(name = "dirver_name")
    private String driverName;

    @Column(name = "vehicle_intime")
    private LocalDateTime vehicleInTime;

    @Column(name = "vehicle_outtime")
    private LocalDateTime vehicleOutTime;

    @Column(name = "wm_start_time")
    private LocalDateTime wmStartTime;

    @Column(name = "wm_end_time")
    private LocalDateTime wmEndTime;

    @Column(name = "wm_supervisor_code")
    private String wmSupervisorCode;

    @Column(name = "wm_supervisor_name")
    private String wmSupervisorName;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "no_of_cages")
    private Integer noOfCages;

    @Column(name = "empty_wt")
    private BigDecimal emptyWt;

    @Column(name = "gross_wt")
    private BigDecimal grossWt;

    @Column(name = "net_wt")
    private BigDecimal netWt;

    @Column(name = "no_of_birds")
    private Integer noOfBirds;

    @Column(name = "avg_wt")
    private BigDecimal avgWt;

    @Column(name = "manual_dc_no")
    private String manualDcNo;

    @Column(name = "scale_no")
    private String scaleNo;

    @Column(name = "bird_type")
    private String birdType;

    @Column(name = "bird_stock_nos")
    private Integer birdStockNos;

    @Column(name = "feed_stock_bags")
    private Integer feedStockBags;

    @Column(name = "creation_date")
    private LocalDateTime creationDate;

    @Column(name = "order_number")
    private String orderNumber;

    @Column(name = "order_date")
    private LocalDateTime orderDate;

    @Column(name = "ordered_qty")
    private BigDecimal orderedQty;

    @Column(name = "farm_bird_stock")
    private Integer farmBirdStock;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_date")
    private LocalDateTime updatedDate;

    @Column(name = "status")
    private String status;

    @Column(name = "order_header_id")
    private Long orderHeaderId;

    @Column(name = "order_line_id")
    private Long orderLineId;

    @Column(name = "remarks")
    private String remarks;

    @Column(name = "vehicle_load_type")
    private String vehicleLoadType;

    @Column(name = "selling_price")
    private BigDecimal sellingPrice;

    @Column(name = "source")
    private String source;

    @Column(name = "ref_id")
    private Long refId;

    @Column(name = "p_farm_stock")
    private Integer pFarmStock;

    @Column(name = "schedule_no")
    private Long scheduleNo;

    @Column(name = "excess_qty")
    private BigDecimal excessQty;

    @Column(name = "excess_remarks")
    private String excessRemarks;

    @Column(name = "latitude")
    private BigDecimal latitude;

    @Column(name = "longitude")
    private BigDecimal longitude;

    @Column(name = "final_price")
    private String finalPrice;

    @Column(name = "errorcount")
    private Integer errorCount;

    @Column(name = "abortcount")
    private Integer abortCount;

    @Column(name = "npick_status")
    private String npickStatus;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
