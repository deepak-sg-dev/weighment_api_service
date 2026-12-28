package com.suguna.weighment_api_service.util;

import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;

/**
 * Fills split capture flags from the current single admin columns when the new columns are null.
 * Breeder OTP stays optional unless {@code FARMER_OTP} / {@code TRADER_OTP} are set on the breeder row.
 * Trader signature stays null so retail and wholesale can keep their current defaults.
 */
public final class ScheduleAdminConfigSupport {

    private ScheduleAdminConfigSupport() {}

    public static ScheduleAdminConfigDto applyDerivedFlags(ScheduleAdminConfigDto config) {
        return applyDerivedFlags(config, false);
    }

    public static ScheduleAdminConfigDto applyDerivedFlags(ScheduleAdminConfigDto config, boolean breeder) {
        if (config == null) {
            return null;
        }
        if (!breeder) {
            config.setFarmerOtpEnabled(first(config.getFarmerOtpEnabled(), config.getOtpEnabled()));
            config.setTraderOtpEnabled(first(config.getTraderOtpEnabled(), config.getOtpEnabled()));
            config.setCustomerOtpEnabled(first(config.getCustomerOtpEnabled(), config.getOtpEnabled()));
        }
        config.setGeolocationCaptureRequired(
                first(config.getGeolocationCaptureRequired(), config.getGpsMandatory()));
        config.setFarmerSignatureRequired(
                first(config.getFarmerSignatureRequired(), config.getDcSigningRequired()));
        config.setLiftingSupervisorSignatureRequired(
                first(config.getLiftingSupervisorSignatureRequired(), config.getDcSigningRequired()));
        config.setCustomerSignatureRequired(
                first(config.getCustomerSignatureRequired(), config.getDcSigningRequired()));
        config.setDeliverySupervisorSignatureRequired(
                first(config.getDeliverySupervisorSignatureRequired(), config.getDcSigningRequired()));
        return config;
    }

    public static Boolean first(Boolean preferred, Boolean fallback) {
        return preferred != null ? preferred : fallback;
    }

    public static boolean anyTrue(Boolean first, Boolean second) {
        return Boolean.TRUE.equals(first) || Boolean.TRUE.equals(second);
    }
}
