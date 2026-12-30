package com.suguna.weighment_api_service.dto.weighment.schedule;

import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** Branch → region → company values from {@code SUG_MAI_ADMIN_CFG}. */
@Getter
@Setter
public class ScheduleAdminConfigDto {

    private String weightToleranceType;
    private BigDecimal weightToleranceLimit;
    private Long birdCountTolerance;
    private BigDecimal crateTareTolerance;
    private Boolean enforceToleranceApproval;
    private Boolean gpsMandatory;
    private BigDecimal gpsVarianceLimit;
    /** Legacy read-only master. Split OTP columns take priority when present. */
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
    private String operatingStyle;
    private String defaultUnit;
    private Boolean allowLameBirds;
    private Boolean allowManualWeighment;
    private Boolean lockAvgWeight;
    private Boolean scaleIntegrationEnabled;
    private String scaleConnectionType;
    private String scaleProtocol;
    private Boolean autoCaptureStableWeight;
    private BigDecimal minWeightThreshold;
    private Boolean dcSigningRequired;
    private String dcPrintingStyle;
    private Boolean manualScheduling;
    private Integer scheduleLimitingHours;
}
