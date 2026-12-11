package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_birds_lifting_order")
@Getter
@Setter
public class OfflineBirdsLiftingOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "off_indentid")
    private String offIndentId;

    @Column(name = "erpindentid")
    private String erpIndentId;

    @Column(name = "branchcode")
    private String branchCode;

    @Column(name = "branchid")
    private Long branchId;

    @Column(name = "customercode")
    private String customerCode;

    @Column(name = "cus_name")
    private String cusName;

    @Column(name = "farmercode")
    private String farmerCode;

    @Column(name = "driver")
    private String driver;

    @Column(name = "vehicleno")
    private String vehicleNo;

    @Column(name = "vehicletype")
    private String vehicleType;

    @Column(name = "ordernumber")
    private Long orderNumber;

    @Column(name = "order_request_date")
    private LocalDateTime orderRequestDate;

    @Column(name = "di_creation_date")
    private LocalDateTime diCreationDate;

    @Column(name = "no_of_kgs")
    private BigDecimal noOfKgs;

    @Column(name = "no_of_birds")
    private Integer noOfBirds;

    @Column(name = "tolerancepercent")
    private BigDecimal tolerancePercent;

    @Column(name = "mobileuserempid")
    private String mobileUserEmpId;

    @Column(name = "creation_date")
    private LocalDateTime creationDate;

    @Column(name = "posted_flag")
    private String postedFlag;

    @Column(name = "posted_date")
    private LocalDateTime postedDate;

    @Column(name = "message")
    private String message;

    @Column(name = "regioncode")
    private String regionCode;

    @Column(name = "application")
    private String application;

    @Column(name = "cus_location")
    private String cusLocation;

    @Column(name = "farmername")
    private String farmerName;

    @Column(name = "farmer_mobile_no")
    private String farmerMobileNo;

    @Column(name = "trader_otp")
    private String traderOtp;

    @Column(name = "mobile_order_no")
    private Long mobileOrderNo;

    @Column(name = "source")
    private String source;

    @Column(name = "farmer_otp")
    private String farmerOtp;

    @Column(name = "ordertype")
    private String orderType;

    @Column(name = "body_wt")
    private BigDecimal bodyWt;

    @Column(name = "avg_wt_low")
    private BigDecimal avgWtLow;

    @Column(name = "avg_wt_high")
    private BigDecimal avgWtHigh;

    @Column(name = "breed")
    private String breed;

    @Column(name = "weighment_type")
    private String weighmentType;

    @Column(name = "download_flag")
    private String downloadFlag;

    @Column(name = "downloaded_date")
    private LocalDateTime downloadedDate;

    @Column(name = "started_date")
    private LocalDateTime startedDate;

    @Column(name = "lifting_status")
    private String liftingStatus;

    @Column(name = "delivery_status")
    private String deliveryStatus;

    @Column(name = "driver_mobile")
    private String driverMobile;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
