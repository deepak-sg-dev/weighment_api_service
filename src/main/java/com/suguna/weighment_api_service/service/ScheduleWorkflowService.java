package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.constants.WeighmentWorkflowStep;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleWorkflowDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleWorkflowStepDto;
import com.suguna.weighment_api_service.integration.oracle.AdminCfgSqlClient;
import com.suguna.weighment_api_service.util.ScheduleAdminConfigSupport;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * V2 workflow steps for get-schedule. Step names and sequence stay hardcoded. {@code enabled} follows
 * admin config when a matching flag is present; otherwise the current defaults stay in place.
 */
@Service
public class ScheduleWorkflowService {

    /** RETAIL: trader signature optional at lifting (delivery flow captures shop signatures). */
    private static final List<ScheduleWorkflowStepDto> DEFAULT_LIFTING_RETAIL =
            List.of(
                    step(WeighmentWorkflowStep.GEOFENCING, 1),
                    step(WeighmentWorkflowStep.BLE_SCALE_CONNECTION, 2),
                    step(WeighmentWorkflowStep.OTP_VERIFICATION, 3),
                    step(WeighmentWorkflowStep.QR_VERIFICATION, 4, false),
                    step(WeighmentWorkflowStep.VEHICLE_PHOTO, 5),
                    step(WeighmentWorkflowStep.FARMER_SIGNATURE_PHOTO, 6),
                    step(WeighmentWorkflowStep.LIFTING_SUPERVISOR_SIGNATURE_PHOTO, 7),
                    step(WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO, 8, false),
                    step(WeighmentWorkflowStep.VEHICLE_TIMELINE, 9));

    /** WHOLESALE / LB sales: require trader + lifting supervisor signatures at lifting. */
    private static final List<ScheduleWorkflowStepDto> DEFAULT_LIFTING_WHOLESALE =
            List.of(
                    step(WeighmentWorkflowStep.GEOFENCING, 1),
                    step(WeighmentWorkflowStep.BLE_SCALE_CONNECTION, 2),
                    step(WeighmentWorkflowStep.OTP_VERIFICATION, 3),
                    step(WeighmentWorkflowStep.QR_VERIFICATION, 4, false),
                    step(WeighmentWorkflowStep.VEHICLE_PHOTO, 5),
                    step(WeighmentWorkflowStep.FARMER_SIGNATURE_PHOTO, 6),
                    step(WeighmentWorkflowStep.LIFTING_SUPERVISOR_SIGNATURE_PHOTO, 7),
                    step(WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO, 8),
                    step(WeighmentWorkflowStep.VEHICLE_TIMELINE, 9));

    private static final List<ScheduleWorkflowStepDto> DEFAULT_DELIVERY =
            List.of(
                    step(WeighmentWorkflowStep.GEOFENCING, 1),
                    step(WeighmentWorkflowStep.BLE_SCALE_CONNECTION, 2),
                    step(WeighmentWorkflowStep.OTP_VALIDATION, 3),
                    step(WeighmentWorkflowStep.QR_VALIDATION, 4, false),
                    step(WeighmentWorkflowStep.SHOP_PHOTO, 5),
                    step(WeighmentWorkflowStep.CUSTOMER_SIGNATURE_PHOTO, 6),
                    step(WeighmentWorkflowStep.DELIVERY_SUPERVISOR_SIGNATURE_PHOTO, 7),
                    step(WeighmentWorkflowStep.SHOP_STOCK, 8),
                    step(WeighmentWorkflowStep.VEHICLE_TIMELINE, 9));

    private final AdminCfgSqlClient adminCfgSqlClient;
    private final OracleErpProperties erpProperties;

    public ScheduleWorkflowService(AdminCfgSqlClient adminCfgSqlClient, OracleErpProperties erpProperties) {
        this.adminCfgSqlClient = adminCfgSqlClient;
        this.erpProperties = erpProperties;
    }

    public ScheduleAdminConfigDto loadEffectiveConfig(LiftingSchedule schedule, String saleType) {
        if (schedule == null) {
            return null;
        }
        ScheduleAdminConfigDto config;
        if (isBreederSaleType(saleType)) {
            config = adminCfgSqlClient
                    .findEffective(BreederCullsConstants.APPLICATION, schedule.getBranchId())
                    .or(() -> adminCfgSqlClient.findEffective(
                            erpProperties.getApplicationCode(), schedule.getBranchId()))
                    .orElse(null);
        } else {
            config = adminCfgSqlClient
                    .findEffective(erpProperties.getApplicationCode(), schedule.getBranchId())
                    .orElse(null);
        }
        return ScheduleAdminConfigSupport.applyDerivedFlags(config, isBreederSaleType(saleType));
    }

    public ScheduleWorkflowDto resolveForSchedule(String scheduleId) {
        return resolveForSaleType(null);
    }

    public ScheduleWorkflowDto resolveForSaleType(String saleType) {
        return resolveForSaleType(saleType, null, null);
    }

    public ScheduleWorkflowDto resolveForSaleType(
            String saleType, LiftingSchedule schedule, ScheduleAdminConfigDto config) {
        if (isBreederSaleType(saleType)) {
            return resolveForBreeder(schedule, config);
        }
        List<ScheduleWorkflowStepDto> lifting =
                isWholesaleSaleType(saleType) ? copy(DEFAULT_LIFTING_WHOLESALE) : copy(DEFAULT_LIFTING_RETAIL);
        return ScheduleWorkflowDto.builder()
                .lifting(applyConfig(lifting, saleType, true, config))
                .delivery(applyConfig(copy(DEFAULT_DELIVERY), saleType, false, config))
                .build();
    }

    public ScheduleWorkflowDto resolveForBreeder(LiftingSchedule schedule, ScheduleAdminConfigDto config) {
        boolean hasFarmGps = schedule != null
                && (schedule.getFarmLatitude() != 0D || schedule.getFarmLongitude() != 0D);
        List<ScheduleWorkflowStepDto> lifting = List.of(
                step(WeighmentWorkflowStep.GEOFENCING, 1, hasFarmGps),
                step(WeighmentWorkflowStep.BLE_SCALE_CONNECTION, 2, true),
                step(WeighmentWorkflowStep.OTP_VERIFICATION, 3, false),
                step(WeighmentWorkflowStep.QR_VERIFICATION, 4, false),
                step(WeighmentWorkflowStep.VEHICLE_PHOTO, 5, false),
                step(WeighmentWorkflowStep.FARMER_SIGNATURE_PHOTO, 6, false),
                step(WeighmentWorkflowStep.LIFTING_SUPERVISOR_SIGNATURE_PHOTO, 7, false),
                step(WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO, 8, false),
                step(WeighmentWorkflowStep.VEHICLE_TIMELINE, 9, true));
        return ScheduleWorkflowDto.builder()
                .lifting(applyConfig(copy(lifting), BreederCullsConstants.SALE_TYPE, true, config))
                .delivery(List.of())
                .build();
    }

    /** Driver app: vehicle photo plus delivery steps (no farm lifting). */
    public ScheduleWorkflowDto resolveForDriver() {
        return resolveForDriver(null);
    }

    public ScheduleWorkflowDto resolveForDriver(ScheduleAdminConfigDto config) {
        List<ScheduleWorkflowStepDto> delivery = new ArrayList<>();
        delivery.add(step(WeighmentWorkflowStep.VEHICLE_PHOTO, 1));
        for (ScheduleWorkflowStepDto s : copy(DEFAULT_DELIVERY)) {
            delivery.add(ScheduleWorkflowStepDto.builder()
                    .step(s.getStep())
                    .sequence(s.getSequence() + 1)
                    .enabled(s.isEnabled())
                    .build());
        }
        return ScheduleWorkflowDto.builder()
                .lifting(List.of())
                .delivery(applyConfig(delivery, "RETAIL", false, config))
                .build();
    }

    public boolean isLiftingStepEnabled(String scheduleId, WeighmentWorkflowStep step) {
        return isEnabled(resolveForSchedule(scheduleId).getLifting(), step);
    }

    public boolean isLiftingStepEnabled(String saleType, String scheduleId, WeighmentWorkflowStep step) {
        return isEnabled(resolveForSaleType(saleType).getLifting(), step);
    }

    public boolean isLiftingStepEnabled(
            LiftingSchedule schedule, String saleType, WeighmentWorkflowStep step) {
        ScheduleAdminConfigDto config = loadEffectiveConfig(schedule, saleType);
        return isEnabled(resolveForSaleType(saleType, schedule, config).getLifting(), step);
    }

    public boolean isDeliveryStepEnabled(String scheduleId, WeighmentWorkflowStep step) {
        return isEnabled(resolveForSchedule(scheduleId).getDelivery(), step);
    }

    public boolean isDeliveryStepEnabled(
            LiftingSchedule schedule, WeighmentWorkflowStep step) {
        ScheduleAdminConfigDto config = loadEffectiveConfig(schedule, "RETAIL");
        return isEnabled(resolveForSaleType("RETAIL", schedule, config).getDelivery(), step);
    }

    public boolean isFarmStockCaptureRequired(String saleType, ScheduleAdminConfigDto config) {
        if (saleType == null || !"RETAIL".equalsIgnoreCase(saleType.trim())) {
            return false;
        }
        if (config != null && config.getFarmStockCaptureRequired() != null) {
            return config.getFarmStockCaptureRequired();
        }
        return true;
    }

    public boolean isFarmerOtpRequired(String saleType, ScheduleAdminConfigDto config) {
        if (config != null && config.getFarmerOtpEnabled() != null) {
            return config.getFarmerOtpEnabled();
        }
        return !isBreederSaleType(saleType);
    }

    public boolean isTraderOtpRequired(String saleType, ScheduleAdminConfigDto config) {
        if (config != null && config.getTraderOtpEnabled() != null) {
            return config.getTraderOtpEnabled();
        }
        return !isBreederSaleType(saleType);
    }

    private static List<ScheduleWorkflowStepDto> applyConfig(
            List<ScheduleWorkflowStepDto> steps,
            String saleType,
            boolean lifting,
            ScheduleAdminConfigDto config) {
        if (config == null) {
            return steps;
        }
        List<ScheduleWorkflowStepDto> applied = new ArrayList<>();
        for (ScheduleWorkflowStepDto step : steps) {
            applied.add(ScheduleWorkflowStepDto.builder()
                    .step(step.getStep())
                    .sequence(step.getSequence())
                    .enabled(resolveEnabled(step, saleType, lifting, config))
                    .build());
        }
        return applied;
    }

    private static boolean resolveEnabled(
            ScheduleWorkflowStepDto step, String saleType, boolean lifting, ScheduleAdminConfigDto config) {
        WeighmentWorkflowStep workflowStep;
        try {
            workflowStep = WeighmentWorkflowStep.valueOf(step.getStep());
        } catch (IllegalArgumentException ex) {
            return step.isEnabled();
        }
        Boolean flag = switch (workflowStep) {
            case GEOFENCING -> config.getGeolocationCaptureRequired();
            case OTP_VERIFICATION -> liftingOtpFlag(config);
            case OTP_VALIDATION -> config.getCustomerOtpEnabled();
            case VEHICLE_PHOTO -> lifting ? config.getVehiclePhotoRequired() : Boolean.valueOf(step.isEnabled());
            case SHOP_PHOTO -> config.getShopPhotoRequired();
            case FARMER_SIGNATURE_PHOTO -> config.getFarmerSignatureRequired();
            case LIFTING_SUPERVISOR_SIGNATURE_PHOTO -> config.getLiftingSupervisorSignatureRequired();
            case TRADER_SIGNATURE_PHOTO -> config.getTraderSignatureRequired();
            case CUSTOMER_SIGNATURE_PHOTO -> config.getCustomerSignatureRequired();
            case DELIVERY_SUPERVISOR_SIGNATURE_PHOTO -> config.getDeliverySupervisorSignatureRequired();
            case SHOP_STOCK -> config.getShopStockCaptureRequired();
            default -> null;
        };
        return flag == null ? step.isEnabled() : flag;
    }

    private static Boolean liftingOtpFlag(ScheduleAdminConfigDto config) {
        if (config.getFarmerOtpEnabled() == null && config.getTraderOtpEnabled() == null) {
            return null;
        }
        return ScheduleAdminConfigSupport.anyTrue(config.getFarmerOtpEnabled(), config.getTraderOtpEnabled());
    }

    static boolean isEnabled(List<ScheduleWorkflowStepDto> steps, WeighmentWorkflowStep step) {
        if (steps == null) {
            return true;
        }
        return steps.stream()
                .filter(s -> step.name().equals(s.getStep()))
                .findFirst()
                .map(ScheduleWorkflowStepDto::isEnabled)
                .orElse(true);
    }

    private static List<ScheduleWorkflowStepDto> copy(List<ScheduleWorkflowStepDto> source) {
        return source.stream()
                .map(s -> ScheduleWorkflowStepDto.builder()
                        .step(s.getStep())
                        .sequence(s.getSequence())
                        .enabled(s.isEnabled())
                        .build())
                .toList();
    }

    private static ScheduleWorkflowStepDto step(WeighmentWorkflowStep step, int sequence) {
        return step(step, sequence, true);
    }

    private static ScheduleWorkflowStepDto step(WeighmentWorkflowStep step, int sequence, boolean enabled) {
        return ScheduleWorkflowStepDto.builder()
                .step(step.name())
                .sequence(sequence)
                .enabled(enabled)
                .build();
    }

    static boolean isWholesaleSaleType(String saleType) {
        if (saleType == null) {
            return false;
        }
        String normalized = saleType.trim().toUpperCase();
        return "WHOLESALE".equals(normalized) || "LB".equals(normalized) || "LB_SALES".equals(normalized);
    }

    static boolean isBreederSaleType(String saleType) {
        return saleType != null && BreederCullsConstants.SALE_TYPE.equalsIgnoreCase(saleType.trim());
    }
}
