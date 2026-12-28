package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDetailResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListStatusFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSummaryDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.integration.oracle.AdminCfgSqlClient;
import com.suguna.weighment_api_service.integration.oracle.BreederCullsScheduleSqlClient;
import com.suguna.weighment_api_service.integration.oracle.ScheduleOtpSqlClient;
import com.suguna.weighment_api_service.mapper.BreederCullsScheduleMapper;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class BreederCullsScheduleService {

    static final double DEFAULT_WEIGHT_TOLERANCE_PERCENT = 30d;

    private final BreederCullsScheduleSqlClient sqlClient;
    private final AdminCfgSqlClient adminCfgSqlClient;
    private final OracleErpProperties erpProperties;
    private final BreederCullsDcService breederCullsDcService;
    private final SupervisorModulePermissionService supervisorModulePermissionService;
    private final ScheduleWorkflowService scheduleWorkflowService;

    public BreederCullsScheduleService(
            BreederCullsScheduleSqlClient sqlClient,
            AdminCfgSqlClient adminCfgSqlClient,
            OracleErpProperties erpProperties,
            BreederCullsDcService breederCullsDcService,
            SupervisorModulePermissionService supervisorModulePermissionService,
            ScheduleWorkflowService scheduleWorkflowService) {
        this.sqlClient = sqlClient;
        this.adminCfgSqlClient = adminCfgSqlClient;
        this.erpProperties = erpProperties;
        this.breederCullsDcService = breederCullsDcService;
        this.supervisorModulePermissionService = supervisorModulePermissionService;
        this.scheduleWorkflowService = scheduleWorkflowService;
    }

    public ScheduleListResponse listSchedules(
            AuthenticatedSupervisor supervisor, String statusCsv, Integer lookbackDays, String scheduleIdsCsv) {
        ScheduleListFilter listFilter;
        try {
            listFilter = ScheduleListFilter.fromQuery(lookbackDays, scheduleIdsCsv);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
        return listSchedules(supervisor, statusCsv, lookbackDays, listFilter);
    }

    public ScheduleListResponse listSchedules(
            AuthenticatedSupervisor supervisor,
            String statusCsv,
            Integer lookbackDays,
            ScheduleListFilter listFilter) {
        rejectDriver(supervisor);
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        ScheduleListStatusFilter statusFilter = ScheduleListStatusFilter.fromQuery(statusCsv);
        if (!statusFilter.isValid()) {
            throw new BadRequestException(
                    "Invalid status filter. Allowed: all, pending, downloaded, in_progress, completed "
                            + "(comma-separated for multiple tabs)");
        }
        if (lookbackDays != null && (lookbackDays < 0 || lookbackDays > 366)) {
            throw new BadRequestException("lookbackDays must be between 0 and 366");
        }
        ScheduleListFilter filter = listFilter == null ? ScheduleListFilter.none() : listFilter;

        List<LiftingSchedule> schedules = sqlClient.listSchedules(
                supervisor.getSupervisor().getCode(),
                statusFilter.statuses(),
                filter,
                statusFilter.isIncludeAll());
        List<ScheduleSummaryDto> summaries = schedules.stream()
                .map(schedule -> BreederCullsScheduleMapper.toSummary(schedule, supervisor.getSupervisor()))
                .filter(summary -> filter.deliveryStatus() == null
                        || (summary.getDeliveryStatus() != null
                                && filter.deliveryStatus().equalsIgnoreCase(summary.getDeliveryStatus().trim())))
                .toList();
        return ScheduleListResponse.success(summaries);
    }

    public ScheduleDetailResponse getScheduleDetails(AuthenticatedSupervisor supervisor, String scheduleId) {
        rejectDriver(supervisor);
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        LiftingSchedule schedule = requireDetail(supervisor, scheduleId);
        ScheduleAdminConfigDto adminConfig = applyAdminConfig(schedule);
        ScheduleOtpSqlClient.ScheduleOtpRow otpRow = sqlClient
                .findOtpContext(supervisor.getSupervisor().getCode(), schedule.getScheduleId())
                .orElse(null);
        var workflow = scheduleWorkflowService.resolveForBreeder(schedule, adminConfig);
        boolean farmerOtpRequired = scheduleWorkflowService.isFarmerOtpRequired(
                BreederCullsConstants.SALE_TYPE, adminConfig);
        boolean traderOtpRequired = scheduleWorkflowService.isTraderOtpRequired(
                BreederCullsConstants.SALE_TYPE, adminConfig);
        var detail = BreederCullsScheduleMapper.toDetail(
                schedule,
                supervisor.getSupervisor(),
                otpRow,
                workflow,
                farmerOtpRequired,
                traderOtpRequired);
        if (adminConfig != null && detail.getRules() != null) {
            detail.getRules().setConfig(adminConfig);
        }
        WeighmentDcResponse dc = breederCullsDcService.getLiftingDc(supervisor, schedule);
        detail.setDc(dc);
        return ScheduleDetailResponse.success(detail);
    }

    public LiftingSchedule requireDetail(AuthenticatedSupervisor supervisor, String scheduleId) {
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        return sqlClient
                .findDetail(supervisor.getSupervisor().getCode(), normalized)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Schedule not found with id: "
                                + normalized
                                + " for supervisor "
                                + supervisor.getSupervisor().getCode()));
    }

    public LiftingSchedule requireAction(AuthenticatedSupervisor supervisor, String scheduleId) {
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        return sqlClient
                .findForAction(supervisor.getSupervisor().getCode(), normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", normalized));
    }

    private ScheduleAdminConfigDto applyAdminConfig(LiftingSchedule schedule) {
        ScheduleAdminConfigDto config =
                scheduleWorkflowService.loadEffectiveConfig(schedule, BreederCullsConstants.SALE_TYPE);
        if (config != null && config.getGpsVarianceLimit() != null) {
            schedule.setGeofenceRadiusMeters(config.getGpsVarianceLimit().intValue());
        }
        double limit = config == null || config.getWeightToleranceLimit() == null
                ? DEFAULT_WEIGHT_TOLERANCE_PERCENT
                : config.getWeightToleranceLimit().doubleValue();
        schedule.setToleranceMin(limit);
        schedule.setToleranceMax(limit);
        return config;
    }

    static void rejectDriver(AuthenticatedSupervisor supervisor) {
        if (supervisor.isDriver()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Driver login cannot view breeder culls schedules.");
        }
    }
}
