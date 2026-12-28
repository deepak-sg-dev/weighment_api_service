package com.suguna.weighment_api_service.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import org.junit.jupiter.api.Test;

class ScheduleAdminConfigSupportTest {

    @Test
    void nullConfigStaysNull() {
        assertNull(ScheduleAdminConfigSupport.applyDerivedFlags(null));
    }

    @Test
    void legacyFlagsFillSplitValuesWhenSplitIsMissing() {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setOtpEnabled(false);
        config.setGpsMandatory(true);
        config.setDcSigningRequired(false);

        ScheduleAdminConfigSupport.applyDerivedFlags(config);

        assertEquals(Boolean.FALSE, config.getFarmerOtpEnabled());
        assertEquals(Boolean.FALSE, config.getTraderOtpEnabled());
        assertEquals(Boolean.FALSE, config.getCustomerOtpEnabled());
        assertEquals(Boolean.TRUE, config.getGeolocationCaptureRequired());
        assertEquals(Boolean.FALSE, config.getFarmerSignatureRequired());
        assertNull(config.getTraderSignatureRequired());
        assertEquals(Boolean.FALSE, config.getCustomerSignatureRequired());
    }

    @Test
    void splitFlagWinsOverLegacyFlag() {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setOtpEnabled(true);
        config.setFarmerOtpEnabled(false);
        config.setTraderOtpEnabled(true);

        ScheduleAdminConfigSupport.applyDerivedFlags(config);

        assertEquals(Boolean.FALSE, config.getFarmerOtpEnabled());
        assertEquals(Boolean.TRUE, config.getTraderOtpEnabled());
        assertEquals(Boolean.TRUE, config.getCustomerOtpEnabled());
    }

    @Test
    void breederDoesNotInheritLegacyOtpEnabled() {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setOtpEnabled(true);

        ScheduleAdminConfigSupport.applyDerivedFlags(config, true);

        assertNull(config.getFarmerOtpEnabled());
        assertNull(config.getTraderOtpEnabled());
    }

    @Test
    void missingLegacyFlagsLeaveSplitNull() {
        ScheduleAdminConfigDto config = ScheduleAdminConfigSupport.applyDerivedFlags(new ScheduleAdminConfigDto());
        assertNull(config.getFarmerOtpEnabled());
        assertNull(config.getGeolocationCaptureRequired());
        assertNull(config.getFarmerSignatureRequired());
    }
}
