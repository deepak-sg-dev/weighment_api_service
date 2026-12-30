package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_admin_cfg")
public class OfflineAdminConfig {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "application", length = 32, nullable = false)
    private String application;

    @Column(name = "source", length = 32)
    private String source;

    @Column(name = "region_id")
    private Long regionId;

    @Column(name = "branch_id")
    private Long branchId;

    @Column(name = "operating_style", length = 32)
    private String operatingStyle;

    @Column(name = "default_unit", length = 16)
    private String defaultUnit;

    @Column(name = "allow_lame_birds", length = 1)
    private String allowLameBirds;

    @Column(name = "allow_manual_weighment", length = 1)
    private String allowManualWeighment;

    @Column(name = "lock_avg_weight", length = 1)
    private String lockAvgWeight;

    @Column(name = "scale_integration_enabled", length = 1)
    private String scaleIntegrationEnabled;

    @Column(name = "scale_connection_type", length = 32)
    private String scaleConnectionType;

    @Column(name = "scale_protocol", length = 64)
    private String scaleProtocol;

    @Column(name = "auto_capture_stable_weight", length = 1)
    private String autoCaptureStableWeight;

    @Column(name = "min_weight_threshold", precision = 12, scale = 3)
    private BigDecimal minWeightThreshold;

    @Column(name = "weight_tolerance_type", length = 16)
    private String weightToleranceType;

    @Column(name = "weight_tolerance_limit", precision = 12, scale = 4)
    private BigDecimal weightToleranceLimit;

    @Column(name = "bird_count_tolerance")
    private Long birdCountTolerance;

    @Column(name = "crate_tare_tolerance", precision = 12, scale = 4)
    private BigDecimal crateTareTolerance;

    @Column(name = "enforce_tolerance_approval", length = 1)
    private String enforceToleranceApproval;

    @Column(name = "dc_signing_required", length = 1)
    private String dcSigningRequired;

    @Column(name = "otp_enabled", length = 1)
    private String otpEnabled;

    @Column(name = "farmer_otp", length = 1)
    private String farmerOtp;

    @Column(name = "trader_otp", length = 1)
    private String traderOtp;

    @Column(name = "cust_otp", length = 1)
    private String custOtp;

    @Column(name = "geo_capture", length = 1)
    private String geoCapture;

    @Column(name = "veh_photo", length = 1)
    private String vehPhoto;

    @Column(name = "farm_photo", length = 1)
    private String farmPhoto;

    @Column(name = "shop_photo", length = 1)
    private String shopPhoto;

    @Column(name = "farmer_sign", length = 1)
    private String farmerSign;

    @Column(name = "lift_sup_sign", length = 1)
    private String liftSupSign;

    @Column(name = "trader_sign", length = 1)
    private String traderSign;

    @Column(name = "cust_sign", length = 1)
    private String custSign;

    @Column(name = "dlv_sup_sign", length = 1)
    private String dlvSupSign;

    @Column(name = "farm_stock", length = 1)
    private String farmStock;

    @Column(name = "shop_stock", length = 1)
    private String shopStock;

    @Column(name = "tol_capture", length = 1)
    private String tolCapture;

    @Column(name = "dc_printing_style", length = 64)
    private String dcPrintingStyle;

    @Column(name = "nxinfo_password_hash", length = 128)
    private String nxinfoPasswordHash;

    @Column(name = "sales_head_pwd_hash", length = 128)
    private String salesHeadPwdHash;

    @Column(name = "gps_mandatory", length = 1)
    private String gpsMandatory;

    @Column(name = "gps_variance_limit", precision = 10, scale = 2)
    private BigDecimal gpsVarianceLimit;

    @Column(name = "manual_scheduling", length = 1)
    private String manualScheduling;

    @Column(name = "schedule_limiting_hours")
    private Integer scheduleLimitingHours;

    @Column(name = "active", length = 1, nullable = false)
    private String active;

    @Column(name = "remarks", length = 512)
    private String remarks;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "ref_source", length = 50)
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}

