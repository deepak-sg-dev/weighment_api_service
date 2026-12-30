package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.constants.WeighmentWorkflowStep;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleWorkflowDto;
import com.suguna.weighment_api_service.util.ScheduleAdminConfigSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScheduleWorkflowServiceTest {

    private ScheduleWorkflowService workflowService;

    @BeforeEach
    void setUp() {
        workflowService = new ScheduleWorkflowService(null, null);
    }

    @Test
    void nullConfigKeepsRetailDefaults() {
        ScheduleWorkflowDto workflow = workflowService.resolveForSaleType("RETAIL", schedule(), null);

        assertTrue(enabled(workflow, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertTrue(enabled(workflow, true, WeighmentWorkflowStep.GEOFENCING));
        assertFalse(enabled(workflow, true, WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO));
        assertTrue(enabled(workflow, false, WeighmentWorkflowStep.OTP_VALIDATION));
        assertTrue(enabled(workflow, false, WeighmentWorkflowStep.SHOP_STOCK));
    }

    @Test
    void otpDisabledTurnsOffLiftingAndDeliveryOtp() {
        ScheduleAdminConfigDto config = derived(cfg -> cfg.setOtpEnabled(false));
        ScheduleWorkflowDto retail = workflowService.resolveForSaleType("RETAIL", schedule(), config);
        ScheduleWorkflowDto wholesale = workflowService.resolveForSaleType("LB", schedule(), config);

        assertFalse(enabled(retail, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertFalse(enabled(retail, false, WeighmentWorkflowStep.OTP_VALIDATION));
        assertFalse(enabled(wholesale, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertTrue(enabled(wholesale, true, WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO));
        assertFalse(workflowService.isFarmerOtpRequired("RETAIL", config));
        assertFalse(workflowService.isTraderOtpRequired("LB", config));
    }

    @Test
    void farmerAndTraderOtpCanBeEnabledSeparately() {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setFarmerOtpEnabled(false);
        config.setTraderOtpEnabled(true);
        config.setCustomerOtpEnabled(false);
        ScheduleWorkflowDto wholesale = workflowService.resolveForSaleType("WHOLESALE", schedule(), config);

        assertTrue(enabled(wholesale, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertFalse(enabled(wholesale, false, WeighmentWorkflowStep.OTP_VALIDATION));
        assertFalse(workflowService.isFarmerOtpRequired("WHOLESALE", config));
        assertTrue(workflowService.isTraderOtpRequired("WHOLESALE", config));
    }

    @Test
    void gpsAndSigningFlagsDriveEnabledValues() {
        ScheduleAdminConfigDto config = derived(cfg -> {
            cfg.setGpsMandatory(false);
            cfg.setDcSigningRequired(false);
        });
        ScheduleWorkflowDto wholesale = workflowService.resolveForSaleType("WHOLESALE", schedule(), config);

        assertFalse(enabled(wholesale, true, WeighmentWorkflowStep.GEOFENCING));
        assertFalse(enabled(wholesale, true, WeighmentWorkflowStep.FARMER_SIGNATURE_PHOTO));
        assertTrue(enabled(wholesale, true, WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO));
        assertFalse(enabled(wholesale, false, WeighmentWorkflowStep.CUSTOMER_SIGNATURE_PHOTO));
    }

    @Test
    void splitPhotoAndStockFlagsOverrideDefaults() {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setVehiclePhotoRequired(false);
        config.setFarmPhotoRequired(true);
        config.setShopPhotoRequired(false);
        config.setShopStockCaptureRequired(false);
        ScheduleWorkflowDto retail = workflowService.resolveForSaleType("RETAIL", schedule(), config);

        assertFalse(enabled(retail, true, WeighmentWorkflowStep.VEHICLE_PHOTO));
        assertFalse(enabled(retail, false, WeighmentWorkflowStep.SHOP_PHOTO));
        assertFalse(enabled(retail, false, WeighmentWorkflowStep.SHOP_STOCK));
    }

    @Test
    void breederKeepsOptionalOtpUntilFarmerOrTraderOtpIsOn() {
        LiftingSchedule schedule = schedule();
        schedule.setFarmLatitude(11.1);
        schedule.setFarmLongitude(77.2);

        ScheduleWorkflowDto defaults = workflowService.resolveForBreeder(schedule, null);
        assertTrue(enabled(defaults, true, WeighmentWorkflowStep.GEOFENCING));
        assertFalse(enabled(defaults, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertFalse(enabled(defaults, true, WeighmentWorkflowStep.VEHICLE_PHOTO));
        assertFalse(workflowService.isFarmerOtpRequired("BRCULLS", null));
        assertFalse(workflowService.isTraderOtpRequired("BRCULLS", null));

        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setFarmerOtpEnabled(true);
        config.setTraderOtpEnabled(false);
        ScheduleWorkflowDto enabledOtp = workflowService.resolveForBreeder(schedule, config);
        assertTrue(enabled(enabledOtp, true, WeighmentWorkflowStep.OTP_VERIFICATION));
        assertTrue(workflowService.isFarmerOtpRequired("BRCULLS", config));
        assertFalse(workflowService.isTraderOtpRequired("BRCULLS", config));
    }

    @Test
    void farmStockRequiredDefaultsOnForRetail() {
        assertTrue(workflowService.isFarmStockCaptureRequired("RETAIL", null));
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setFarmStockCaptureRequired(false);
        assertFalse(workflowService.isFarmStockCaptureRequired("RETAIL", config));
        assertFalse(workflowService.isFarmStockCaptureRequired("WHOLESALE", null));
    }

    private static LiftingSchedule schedule() {
        LiftingSchedule schedule = new LiftingSchedule();
        schedule.setScheduleId("1001");
        schedule.setBranchId("10");
        return schedule;
    }

    private static ScheduleAdminConfigDto derived(java.util.function.Consumer<ScheduleAdminConfigDto> customizer) {
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        customizer.accept(config);
        return ScheduleAdminConfigSupport.applyDerivedFlags(config);
    }

    private static boolean enabled(ScheduleWorkflowDto workflow, boolean lifting, WeighmentWorkflowStep step) {
        return ScheduleWorkflowService.isEnabled(lifting ? workflow.getLifting() : workflow.getDelivery(), step);
    }
}
