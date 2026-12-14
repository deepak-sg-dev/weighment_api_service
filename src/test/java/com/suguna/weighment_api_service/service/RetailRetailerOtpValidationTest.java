package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.suguna.weighment_api_service.constants.ErrorCodes;
import com.suguna.weighment_api_service.exception.BusinessValidationException;
import com.suguna.weighment_api_service.integration.oracle.RetailRetailerOtpResolution;
import org.junit.jupiter.api.Test;

class RetailRetailerOtpValidationTest {

    @Test
    void missingCodeIsRejected() {
        BusinessValidationException ex = assertThrows(
                BusinessValidationException.class,
                () -> RetailRetailerOtpValidation.validate(RetailRetailerOtpResolution.notConfigured(), "12345"));
        assertEquals(ErrorCodes.INVALID_RETAILER_OTP, ex.getErrorCode());
    }

    @Test
    void matchingCodePasses() {
        assertDoesNotThrow(() -> RetailRetailerOtpValidation.validate(
                RetailRetailerOtpResolution.active("12345"), " 12345 "));
    }
}
