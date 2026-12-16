package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.constants.ErrorCodes;
import com.suguna.weighment_api_service.exception.BusinessValidationException;
import com.suguna.weighment_api_service.integration.oracle.RetailRetailerOtpResolution;

public final class RetailRetailerOtpValidation {

    private RetailRetailerOtpValidation() {}

    /**
     * Retail customer OTP is always required. A missing code, an expired code, or a mismatch fails.
     */
    public static void validate(RetailRetailerOtpResolution resolution, String retailerOtp) {
        if (resolution == null || !resolution.configured()) {
            throw new BusinessValidationException(ErrorCodes.INVALID_RETAILER_OTP, "Retailer OTP is required");
        }
        if (resolution.expired()) {
            throw new BusinessValidationException(ErrorCodes.OTP_EXPIRED, "Retailer OTP has expired");
        }
        String entered = retailerOtp == null ? "" : retailerOtp.trim();
        if (entered.isEmpty() || resolution.expectedCode() == null || !resolution.expectedCode().equals(entered)) {
            throw new BusinessValidationException(ErrorCodes.INVALID_RETAILER_OTP, "Invalid retailer OTP");
        }
    }
}
