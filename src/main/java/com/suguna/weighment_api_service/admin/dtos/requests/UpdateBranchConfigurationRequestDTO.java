package com.suguna.weighment_api_service.admin.dtos.requests;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class UpdateBranchConfigurationRequestDTO {

    private Boolean manualScheduleAllowed;
    private Boolean lameBirdsEnabled;
    private String operatingStyle;
    private String defaultUnit;
    private Boolean scheduleWeightLimitEnabled;
    private Integer limitingHours;
    private Integer normalBirdExcessAllowedPercent;
    private Integer weakBirdExcessAllowedPercent;

    private Boolean allowManualWeighment;
    private Boolean lockAvgWeight;
    private Boolean scaleIntegrationEnabled;
    private String scaleConnectionType;
    private String scaleProtocol;
    private Boolean autoCaptureStableWeight;
    private BigDecimal minWeightThreshold;
    private String weightToleranceType;
    private BigDecimal weightToleranceLimit;
    private Long birdCountTolerance;
    private BigDecimal crateTareTolerance;
    private Boolean enforceToleranceApproval;
    private Boolean dcSigningRequired;
    private Boolean otpEnabled;
    private Boolean farmerOtpEnabled;
    private Boolean traderOtpEnabled;
    private Boolean customerOtpEnabled;
    private Boolean geolocationCaptureRequired;
    private Boolean vehiclePhotoRequired;
    private Boolean farmPhotoRequired;
    private Boolean shopPhotoRequired;
    private Boolean farmerSignatureRequired;
    private Boolean liftingSupervisorSignatureRequired;
    private Boolean traderSignatureRequired;
    private Boolean customerSignatureRequired;
    private Boolean deliverySupervisorSignatureRequired;
    private Boolean farmStockCaptureRequired;
    private Boolean shopStockCaptureRequired;
    private Boolean toleranceCaptureRequired;
    private String dcPrintingStyle;
    private String nxinfoPassword;
    private String salesHeadPwd;
    private Boolean gpsMandatory;
    private BigDecimal gpsVarianceLimit;
    private String remarks;
    private Long updatedBy;
}
