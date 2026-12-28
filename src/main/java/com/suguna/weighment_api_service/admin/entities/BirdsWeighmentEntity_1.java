package com.suguna.weighment_api_service.admin.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "SUG_MAI_BIRDS_WEIGHMENT")
@Getter
@NoArgsConstructor
public class BirdsWeighmentEntity_1 {

    @Id
    @Column(name = "REF_ID")
    private Long refId;

    @Column(name = "SCHEDULE_NO")
    private String scheduleNo;

    @Column(name = "FARM_NAME")
    private String farmName;

    @Column(name = "FARM_CODE")
    private String farmCode;

    @Column(name = "CUSTOMER_CODE")
    private String customerCode;

    @Column(name = "CUSTOMER_NAME")
    private String customerName;

    @Column(name = "WM_SUPERVISOR_CODE")
    private String wmSupervisorCode;

    @Column(name = "WM_SUPERVISOR_NAME")
    private String wmSupervisorName;

    @Column(name = "DC_DATE")
    private LocalDateTime dcDate;

    @Column(name = "WM_START_TIME")
    private LocalDateTime wmStartTime;

    @Column(name = "WM_END_TIME")
    private LocalDateTime wmEndTime;

    @Column(name = "VEHICLE_NO")
    private String vehicleNo;

    @Column(name = "BIRD_TYPE")
    private String birdType;

    @Column(name = "NET_WT")
    private BigDecimal netWt;

    @Column(name = "NO_OF_BIRDS")
    private Integer noOfBirds;

    @Column(name = "AVG_WT")
    private BigDecimal avgWeight;

    @Column(name = "FEED_STOCK_BAGS")
    private BigDecimal feedStockBags;

    @Column(name = "BRANCH_CODE")
    private String branchCode;

    @Column(name = "STATUS")
    private String status;
}
