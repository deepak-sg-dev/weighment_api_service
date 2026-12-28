package com.suguna.weighment_api_service.mapper;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.domain.SupervisorProfile;
import com.suguna.weighment_api_service.dto.weighment.schedule.FarmDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.PartyContactDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.PartyOtpDetailDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.PhotoRequirementDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDetailDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleOtpDetailDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleRulesDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSummaryDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSupervisorDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleVehicleDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleWorkflowDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleWorkflowStepDto;
import com.suguna.weighment_api_service.constants.WeighmentWorkflowStep;
import com.suguna.weighment_api_service.integration.oracle.ScheduleOtpSqlClient;
import java.util.List;

/** Maps breeder culls lifting rows. {@code saleType} is {@code BRCULLS}; delivery fields stay empty. */
public final class BreederCullsScheduleMapper {

    private BreederCullsScheduleMapper() {}

    public static ScheduleSummaryDto toSummary(LiftingSchedule schedule, SupervisorProfile supervisor) {
        ScheduleSummaryDto summary = new ScheduleSummaryDto();
        summary.setScheduleId(schedule.getScheduleId());
        summary.setStatus(ScheduleMapper.mapDownloadStatus(schedule));
        summary.setDownloaded(schedule.isDownloaded());
        summary.setSaleType(BreederCullsConstants.SALE_TYPE);
        summary.setBirdType(birdType(schedule));
        summary.setScheduledAt(ScheduleMapper.formatScheduledAt(schedule.getScheduledAt()));
        summary.setStartedAt(ScheduleMapper.formatOptionalInstant(schedule.getStartedAt()));
        summary.setPlannedQuantity(schedule.getPlannedQuantityKg());
        summary.setScaleType(blankToNull(schedule.getScaleType()));
        summary.setLiftingStatus(ScheduleMapper.resolveLiftingStatus(schedule));
        summary.setDeliveryStatus(null);
        summary.setBranch(ScheduleMapper.toBranch(schedule, supervisor));
        summary.setFarm(ScheduleMapper.toFarmSummary(schedule));
        summary.setCustomer(ScheduleMapper.toCustomer(schedule));
        summary.setOrderCount(0);
        summary.setOrders(List.of());
        return summary;
    }

    public static ScheduleDetailDto toDetail(
            LiftingSchedule schedule,
            SupervisorProfile supervisor,
            ScheduleOtpSqlClient.ScheduleOtpRow otpRow) {
        return toDetail(schedule, supervisor, otpRow, optionalLiftingWorkflow(schedule), false, false);
    }

    public static ScheduleDetailDto toDetail(
            LiftingSchedule schedule,
            SupervisorProfile supervisor,
            ScheduleOtpSqlClient.ScheduleOtpRow otpRow,
            ScheduleWorkflowDto workflow,
            boolean farmerOtpRequired,
            boolean traderOtpRequired) {
        ScheduleVehicleDto vehicle = new ScheduleVehicleDto();
        vehicle.setNumber(schedule.getVehicleNumber());
        vehicle.setDriverName(schedule.getDriverName());
        vehicle.setDriverMobile(schedule.getDriverMobile());

        ScheduleSupervisorDto scheduleSupervisor = new ScheduleSupervisorDto();
        scheduleSupervisor.setCode(supervisor.getCode());
        scheduleSupervisor.setName(supervisor.getName());

        FarmDto farm = new FarmDto();
        farm.setId(schedule.getFarmId());
        farm.setName(schedule.getFarmName());
        farm.setLocation(schedule.getFarmLocation());
        farm.setLatitude(schedule.getFarmLatitude());
        farm.setLongitude(schedule.getFarmLongitude());
        farm.setGeofenceRadiusMeters(schedule.getGeofenceRadiusMeters());

        PartyContactDto farmer = new PartyContactDto();
        farmer.setId(firstNonBlank(schedule.getFarmerId(), schedule.getBranchCode()));
        farmer.setName(schedule.getFarmerName());
        farmer.setMobile(schedule.getFarmerMobile());

        PhotoRequirementDto photoRequirement = new PhotoRequirementDto();
        photoRequirement.setCompletion(false);

        ScheduleRulesDto rules = new ScheduleRulesDto();
        rules.setStandardBirdsPerCage(schedule.getStandardBirdsPerCage());
        rules.setStableDurationMs(schedule.getStableDurationMs());
        rules.setToleranceMin(schedule.getToleranceMin());
        rules.setToleranceMax(schedule.getToleranceMax());
        rules.setCaptureMode(schedule.getCaptureMode());
        rules.setPhotoRequirement(photoRequirement);

        ScheduleDetailDto detail = new ScheduleDetailDto();
        detail.setScheduleId(schedule.getScheduleId());
        detail.setStatus(ScheduleMapper.mapDownloadStatus(schedule));
        detail.setDownloaded(schedule.isDownloaded());
        detail.setSaleType(BreederCullsConstants.SALE_TYPE);
        detail.setBirdType(birdType(schedule));
        detail.setScheduledAt(ScheduleMapper.formatScheduledAt(schedule.getScheduledAt()));
        detail.setStartedAt(ScheduleMapper.formatOptionalInstant(schedule.getStartedAt()));
        detail.setPlannedQuantity(schedule.getPlannedQuantityKg());
        detail.setScaleType(blankToNull(schedule.getScaleType()));
        detail.setLiftingStatus(ScheduleMapper.resolveLiftingStatus(schedule));
        detail.setDeliveryStatus(null);
        detail.setBranch(ScheduleMapper.toBranch(schedule, supervisor));
        detail.setSalesOrderNo(salesOrderNo(schedule.getSalesOrderNo()));
        detail.setDeclaredBodyWeightKg(
                schedule.getDeclaredBodyWeightKg() > 0 ? schedule.getDeclaredBodyWeightKg() : null);
        detail.setVehicle(vehicle);
        detail.setSupervisor(scheduleSupervisor);
        detail.setFarm(farm);
        detail.setFarmer(farmer);
        detail.setCustomer(ScheduleMapper.toCustomer(schedule));
        detail.setRules(rules);
        detail.setDeliveries(List.of());
        detail.setOtp(toOtp(otpRow, farmerOtpRequired, traderOtpRequired));
        detail.setWorkflow(workflow != null ? workflow : optionalLiftingWorkflow(schedule));
        return detail;
    }

    static String birdType(LiftingSchedule schedule) {
        return blankToNull(schedule.getOperationType());
    }

    static ScheduleWorkflowDto optionalLiftingWorkflow(LiftingSchedule schedule) {
        boolean hasFarmGps = schedule.getFarmLatitude() != 0D || schedule.getFarmLongitude() != 0D;
        return ScheduleWorkflowDto.builder()
                .lifting(List.of(
                        step(WeighmentWorkflowStep.GEOFENCING, 1, hasFarmGps),
                        step(WeighmentWorkflowStep.BLE_SCALE_CONNECTION, 2, true),
                        step(WeighmentWorkflowStep.OTP_VERIFICATION, 3, false),
                        step(WeighmentWorkflowStep.QR_VERIFICATION, 4, false),
                        step(WeighmentWorkflowStep.VEHICLE_PHOTO, 5, false),
                        step(WeighmentWorkflowStep.FARMER_SIGNATURE_PHOTO, 6, false),
                        step(WeighmentWorkflowStep.LIFTING_SUPERVISOR_SIGNATURE_PHOTO, 7, false),
                        step(WeighmentWorkflowStep.TRADER_SIGNATURE_PHOTO, 8, false),
                        step(WeighmentWorkflowStep.VEHICLE_TIMELINE, 9, true)))
                .delivery(List.of())
                .build();
    }

    private static ScheduleOtpDetailDto toOtp(
            ScheduleOtpSqlClient.ScheduleOtpRow row, boolean farmerOtpRequired, boolean traderOtpRequired) {
        PartyOtpDetailDto farmer = new PartyOtpDetailDto();
        farmer.setRequired(farmerOtpRequired && row != null && row.isFarmerOtpRequired());
        PartyOtpDetailDto trader = new PartyOtpDetailDto();
        trader.setRequired(traderOtpRequired && row != null && row.isTraderOtpRequired());
        if (row != null) {
            farmer.setMobile(blankToNull(row.farmerMobile()));
            farmer.setOtp(row.farmerOtpValue());
            trader.setOtp(row.traderOtpValue());
        }
        ScheduleOtpDetailDto otp = new ScheduleOtpDetailDto();
        otp.setFarmer(farmer);
        otp.setTrader(trader);
        return otp;
    }

    private static ScheduleWorkflowStepDto step(WeighmentWorkflowStep step, int sequence, boolean enabled) {
        return ScheduleWorkflowStepDto.builder()
                .step(step.name())
                .sequence(sequence)
                .enabled(enabled)
                .build();
    }

    private static String salesOrderNo(Long orderNumber) {
        if (orderNumber == null || orderNumber <= 0) {
            return null;
        }
        return String.valueOf(orderNumber);
    }

    private static String firstNonBlank(String first, String second) {
        String value = blankToNull(first);
        return value != null ? value : blankToNull(second);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
