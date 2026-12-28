package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleActionResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDetailResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListStatusFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleOrderDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSummaryDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.exception.ConflictException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDeliveryDto;
import com.suguna.weighment_api_service.integration.oracle.AdminCfgSqlClient;
import com.suguna.weighment_api_service.integration.oracle.BreederCullsScheduleSqlClient;
import com.suguna.weighment_api_service.mapper.BreederCullsScheduleMapper;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDetailDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.integration.oracle.ScheduleOtpSqlClient;
import com.suguna.weighment_api_service.mapper.ScheduleMapper;
import com.suguna.weighment_api_service.repository.ScheduleRepository;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Service
public class ScheduleService {

    private static final Executor DETAIL_IO = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "schedule-detail");
        thread.setDaemon(true);
        return thread;
    });

    private final ScheduleRepository scheduleRepository;
    private final ScheduleRetailEnrichmentService retailEnrichmentService;
    private final ScheduleDcDocumentService scheduleDcDocumentService;
    private final ScheduleOtpSqlClient scheduleOtpSqlClient;
    private final ScheduleWorkflowService scheduleWorkflowService;
    private final AdminCfgSqlClient adminCfgSqlClient;
    private final OracleErpProperties erpProperties;
    private final SupervisorModulePermissionService supervisorModulePermissionService;
    private final BreederCullsScheduleSqlClient breederCullsScheduleSqlClient;

    public ScheduleService(
            ScheduleRepository scheduleRepository,
            ScheduleRetailEnrichmentService retailEnrichmentService,
            ScheduleDcDocumentService scheduleDcDocumentService,
            ScheduleOtpSqlClient scheduleOtpSqlClient,
            ScheduleWorkflowService scheduleWorkflowService,
            AdminCfgSqlClient adminCfgSqlClient,
            OracleErpProperties erpProperties,
            SupervisorModulePermissionService supervisorModulePermissionService,
            BreederCullsScheduleSqlClient breederCullsScheduleSqlClient) {
        this.scheduleRepository = scheduleRepository;
        this.retailEnrichmentService = retailEnrichmentService;
        this.scheduleDcDocumentService = scheduleDcDocumentService;
        this.scheduleOtpSqlClient = scheduleOtpSqlClient;
        this.scheduleWorkflowService = scheduleWorkflowService;
        this.adminCfgSqlClient = adminCfgSqlClient;
        this.erpProperties = erpProperties;
        this.supervisorModulePermissionService = supervisorModulePermissionService;
        this.breederCullsScheduleSqlClient = breederCullsScheduleSqlClient;
    }

    public ScheduleListResponse getAssignedSchedules(
            AuthenticatedSupervisor supervisor, String statusCsv, Integer lookbackDays, String scheduleIdsCsv) {
        ScheduleListFilter listFilter;
        try {
            listFilter = ScheduleListFilter.fromQuery(lookbackDays, scheduleIdsCsv);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
        return getAssignedSchedules(supervisor, statusCsv, lookbackDays, listFilter);
    }

    public ScheduleListResponse getAssignedSchedules(
            AuthenticatedSupervisor supervisor,
            String statusCsv,
            Integer lookbackDays,
            ScheduleListFilter listFilter) {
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
        if (!supervisor.isDriver()) {
            requireRequestedScheduleType(supervisor, filter);
        }

        String supervisorCode = supervisor.getSupervisor().getCode();
        List<LiftingSchedule> schedules;
        if (supervisor.isDriver()) {
            String plate = requireDriverVehicleNo(supervisor);
            schedules = scheduleRepository.findByVehicleNo(plate, filter);
        } else {
            schedules = scheduleRepository.findBySupervisorIdAndStatusIn(
                    supervisorCode, statusFilter.statuses(), filter, statusFilter.isIncludeAll());
            schedules = schedules.stream()
                    .filter(schedule -> supervisorModulePermissionService.allowsSchedule(supervisor, schedule))
                    .filter(schedule -> matchesRequestedSaleType(filter, schedule))
                    .toList();
        }

        List<String> retailScheduleIds = schedules.stream()
                .filter(retailEnrichmentService::isRetail)
                .map(LiftingSchedule::getScheduleId)
                .toList();
        String retailScopeCode = supervisor.isDriver()
                ? schedules.stream()
                        .map(LiftingSchedule::getSupervisorId)
                        .filter(code -> code != null && !code.isBlank())
                        .findFirst()
                        .orElse(supervisorCode)
                : supervisorCode;
        var retailOrdersBySchedule =
                retailEnrichmentService.loadListOrdersBatch(retailScopeCode, retailScheduleIds);

        List<ScheduleSummaryDto> summaries = schedules.stream()
                .map(schedule -> {
                    String saleType = retailEnrichmentService.resolveSaleType(schedule.getOrderSource());
                    var orders = "RETAIL".equals(saleType)
                            ? retailOrdersBySchedule.getOrDefault(
                                    ScheduleIdSupport.normalize(schedule.getScheduleId()), List.of())
                            : List.<ScheduleOrderDto>of();
                    String deliveryStatus = resolveScheduleDeliveryStatus(
                            schedule,
                            saleType,
                            retailEnrichmentService.aggregateDeliveryStatusFromOrders(orders, saleType));
                    return ScheduleMapper.toSummary(
                            schedule, supervisor.getSupervisor(), saleType, orders, deliveryStatus);
                })
                .toList();
        if (!supervisor.isDriver() && filter.includeAllScheduleTypes()) {
            summaries = mergeBreederSummaries(supervisor, statusFilter, filter, summaries);
        }
        summaries = summaries.stream()
                .filter(summary -> matchesDeliveryStatus(filter, summary.getDeliveryStatus()))
                .toList();
        return ScheduleListResponse.success(summaries);
    }

    public ScheduleDetailResponse getScheduleDetails(AuthenticatedSupervisor supervisor, String scheduleId) {
        LiftingSchedule schedule = loadSchedule(supervisor, scheduleId);
        String liftingSupervisor =
                schedule.getSupervisorId() != null && !schedule.getSupervisorId().isBlank()
                        ? schedule.getSupervisorId()
                        : supervisor.getSupervisor().getCode();
        String saleType = retailEnrichmentService.resolveSaleType(schedule.getOrderSource());
        ScheduleAdminConfigDto adminConfig = applyAdminConfig(schedule, saleType);
        CompletableFuture<List<ScheduleDeliveryDto>> deliveriesF = CompletableFuture.supplyAsync(
                () -> retailEnrichmentService.loadDetailDeliveries(liftingSupervisor, schedule, adminConfig),
                DETAIL_IO);
        CompletableFuture<Optional<ScheduleOtpSqlClient.ScheduleOtpRow>> otpF = CompletableFuture.supplyAsync(
                () -> scheduleOtpSqlClient.findOtpContext(liftingSupervisor, schedule.getScheduleId()),
                DETAIL_IO);
        CompletableFuture<WeighmentDcResponse> dcF = CompletableFuture.supplyAsync(
                () -> scheduleDcDocumentService.getLiftingDc(supervisor, schedule), DETAIL_IO);
        List<ScheduleDeliveryDto> deliveries = join(deliveriesF);
        String deliveryStatus = resolveScheduleDeliveryStatus(
                schedule, saleType, retailEnrichmentService.resolveDeliveryStatus(deliveries, saleType));
        ScheduleDetailDto detail = ScheduleMapper.toDetail(
                schedule, saleType, deliveries, deliveryStatus, supervisor.getSupervisor());
        if (adminConfig != null) {
            detail.getRules().setConfig(adminConfig);
        }
        var workflow = supervisor.isDriver()
                ? scheduleWorkflowService.resolveForDriver(adminConfig)
                : scheduleWorkflowService.resolveForSaleType(saleType, schedule, adminConfig);
        boolean farmerOtpRequired = scheduleWorkflowService.isFarmerOtpRequired(saleType, adminConfig);
        boolean traderOtpRequired = scheduleWorkflowService.isTraderOtpRequired(saleType, adminConfig);
        join(otpF).ifPresent(row -> detail.setOtp(
                ScheduleMapper.toOtpDetail(row, farmerOtpRequired, traderOtpRequired)));
        if (detail.getOtp() == null && "RETAIL".equals(saleType)) {
            detail.setOtp(ScheduleMapper.emptyOtpDetail());
        }
        detail.setWorkflow(workflow);
        detail.setDc(join(dcF));
        return ScheduleDetailResponse.success(detail);
    }

    public ScheduleActionResponse markDownloaded(
            AuthenticatedSupervisor supervisor,
            String scheduleId,
            MarkScheduleDownloadedRequest request) {
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = loadScheduleForMutation(supervisor, scheduleId);
        ensureNotClosed(schedule);
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        if (supervisor.isDriver()) {
            String plate = requireDriverVehicleNo(supervisor);
            String updatedBy =
                    schedule.getSupervisorId() != null && !schedule.getSupervisorId().isBlank()
                            ? schedule.getSupervisorId()
                            : plate;
            scheduleRepository.markDownloadedByVehicle(plate, updatedBy, normalizedScheduleId, request);
        } else {
            scheduleRepository.markDownloaded(supervisor.getSupervisor().getCode(), scheduleId, request);
        }
        return ScheduleActionResponse.success(
                normalizedScheduleId, ScheduleStatus.DOWNLOADED.name(), "Schedule marked as downloaded");
    }

    public ScheduleActionResponse startSchedule(
            AuthenticatedSupervisor supervisor,
            String scheduleId,
            StartScheduleRequest request) {
        rejectDriverMutation(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = loadScheduleForMutation(supervisor, scheduleId);
        ensureNotClosed(schedule);

        if (schedule.getStatus() == ScheduleStatus.COMPLETED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is already completed");
        }

        scheduleRepository.start(supervisor.getSupervisor().getCode(), scheduleId, request);
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        return ScheduleActionResponse.success(
                normalizedScheduleId, ScheduleStatus.IN_PROGRESS.name(), "Schedule started");
    }

    /**
     * Fills {@code rules.config} from {@code SUG_MAI_ADMIN_CFG}. When a value is present,
     * {@code GPS_VARIANCE_LIMIT} replaces {@code farm.geofenceRadiusMeters}.
     * {@code WEIGHT_TOLERANCE_LIMIT} is the only farm-lifting tolerance (percent). A null limit
     * uses {@link #DEFAULT_WEIGHT_TOLERANCE_PERCENT}. Lifting {@code TOLERANCEPERCENT} and
     * {@code AVG_WT_LOW} / {@code AVG_WT_HIGH} are not used.
     */
    private ScheduleAdminConfigDto applyAdminConfig(LiftingSchedule schedule, String saleType) {
        ScheduleAdminConfigDto config = scheduleWorkflowService.loadEffectiveConfig(schedule, saleType);
        if (config != null && config.getGpsVarianceLimit() != null) {
            schedule.setGeofenceRadiusMeters(config.getGpsVarianceLimit().intValue());
        }
        applyWeightTolerance(schedule, config);
        return config;
    }

    /** Farm lifting tolerance percent when {@code SUG_MAI_ADMIN_CFG.WEIGHT_TOLERANCE_LIMIT} is null. */
    static final double DEFAULT_WEIGHT_TOLERANCE_PERCENT = 30d;

    /**
     * Symmetric percent band from admin config only. A stored {@code 0} is kept. A missing limit
     * becomes {@link #DEFAULT_WEIGHT_TOLERANCE_PERCENT}.
     */
    static void applyWeightTolerance(LiftingSchedule schedule, ScheduleAdminConfigDto config) {
        double limit = config == null || config.getWeightToleranceLimit() == null
                ? DEFAULT_WEIGHT_TOLERANCE_PERCENT
                : config.getWeightToleranceLimit().doubleValue();
        schedule.setToleranceMin(limit);
        schedule.setToleranceMax(limit);
    }

    private void requireRequestedScheduleType(AuthenticatedSupervisor supervisor, ScheduleListFilter filter) {
        if (filter.requestsRetailOnly()) {
            supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.RETAIL_BROILER);
        } else if (filter.requestsWholesaleOnly()) {
            supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.WHOLESALE_BROILER);
        }
    }

    private boolean matchesRequestedSaleType(ScheduleListFilter filter, LiftingSchedule schedule) {
        if (filter.requestsRetailOnly()) {
            return retailEnrichmentService.isRetail(schedule);
        }
        if (filter.requestsWholesaleOnly()) {
            return !retailEnrichmentService.isRetail(schedule);
        }
        return true;
    }

    private List<ScheduleSummaryDto> mergeBreederSummaries(
            AuthenticatedSupervisor supervisor,
            ScheduleListStatusFilter statusFilter,
            ScheduleListFilter filter,
            List<ScheduleSummaryDto> current) {
        if (!supervisorModulePermissionService.hasModule(supervisor, AppModuleCodes.BREEDER_CULLS)) {
            return current;
        }
        List<ScheduleSummaryDto> merged = new java.util.ArrayList<>(current);
        breederCullsScheduleSqlClient
                .listSchedules(
                        supervisor.getSupervisor().getCode(),
                        statusFilter.statuses(),
                        filter,
                        statusFilter.isIncludeAll())
                .stream()
                .map(schedule -> BreederCullsScheduleMapper.toSummary(schedule, supervisor.getSupervisor()))
                .forEach(merged::add);
        return merged;
    }

    private static boolean matchesDeliveryStatus(ScheduleListFilter filter, String deliveryStatus) {
        if (filter.deliveryStatus() == null) {
            return true;
        }
        return deliveryStatus != null && filter.deliveryStatus().equalsIgnoreCase(deliveryStatus.trim());
    }

    private LiftingSchedule loadSchedule(AuthenticatedSupervisor supervisor, String scheduleId) {
        return loadSchedule(supervisor, scheduleId, false);
    }

    private LiftingSchedule loadScheduleForMutation(AuthenticatedSupervisor supervisor, String scheduleId) {
        return loadSchedule(supervisor, scheduleId, true);
    }

    private LiftingSchedule loadSchedule(
            AuthenticatedSupervisor supervisor, String scheduleId, boolean lightweight) {
        String normalizedScheduleId = ScheduleIdSupport.normalize(scheduleId);
        if (supervisor.isDriver()) {
            String plate = requireDriverVehicleNo(supervisor);
            return scheduleRepository
                    .findByScheduleIdAndVehicleNo(normalizedScheduleId, plate)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Schedule not found with id: "
                                    + normalizedScheduleId
                                    + " for vehicle "
                                    + plate));
        }
        String supervisorCode = supervisor.getSupervisor().getCode();
        var found = lightweight
                ? scheduleRepository.findForActionByScheduleIdAndSupervisorId(normalizedScheduleId, supervisorCode)
                : scheduleRepository.findByScheduleIdAndSupervisorId(normalizedScheduleId, supervisorCode);
        LiftingSchedule schedule = found.orElseThrow(() -> new ResourceNotFoundException(
                "Schedule not found with id: "
                        + normalizedScheduleId
                        + " for supervisor "
                        + supervisorCode
                        + ". For ids containing '/' (e.g. 211342644/1.1), call GET /weighment/schedules/detail?scheduleId=... "
                        + "instead of a path segment, or URL-encode the slash as %2F."));
        supervisorModulePermissionService.requireScheduleAccess(supervisor, schedule);
        return schedule;
    }

    private static void rejectDriverMutation(AuthenticatedSupervisor supervisor) {
        if (supervisor.isDriver()) {
            throw new ApiException(
                    ErrorCode.FORBIDDEN, "Driver login can only view delivery schedules.");
        }
    }

    private static String requireDriverVehicleNo(AuthenticatedSupervisor supervisor) {
        String plate = VehicleRegistrationSupport.normalizeOrNull(supervisor.getVehicleNo());
        if (plate == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Driver token is missing vehicleNo. Login again.");
        }
        return plate;
    }

    private void validateDevice(AuthenticatedSupervisor supervisor, String deviceId) {
        if (!supervisor.getDeviceId().equals(deviceId.trim())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "deviceId does not match authenticated session");
        }
    }

    private void ensureNotClosed(LiftingSchedule schedule) {
        if (schedule.getStatus() == ScheduleStatus.CLOSED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is closed");
        }
    }

    /**
     * Wholesale: optional {@code lifting_order.delivery_status} when set, else {@code NOT_APPLICABLE}.
     * Retail: aggregate from shop orders only — do not use {@code lifting_order.delivery_status}
     * (ERP may store unrelated values). Cap at {@code PENDING} until lifting is in progress.
     */
    private static String resolveScheduleDeliveryStatus(
            LiftingSchedule schedule, String saleType, String retailAggregated) {
        if (!"RETAIL".equals(saleType)) {
            if (schedule.getDeliveryStatus() != null && !schedule.getDeliveryStatus().isBlank()) {
                return schedule.getDeliveryStatus().trim().toUpperCase(Locale.ROOT);
            }
            return retailAggregated;
        }
        if (!liftingAllowsRetailDeliveryProgress(schedule)) {
            return "PENDING";
        }
        return retailAggregated;
    }

    private static boolean liftingAllowsRetailDeliveryProgress(LiftingSchedule schedule) {
        if (schedule.getLiftingStatus() != null && !schedule.getLiftingStatus().isBlank()) {
            String normalized = schedule.getLiftingStatus().trim().toUpperCase(Locale.ROOT);
            return "IN_PROGRESS".equals(normalized) || "COMPLETED".equals(normalized);
        }
        ScheduleStatus status = schedule.getStatus();
        return status == ScheduleStatus.IN_PROGRESS || status == ScheduleStatus.COMPLETED;
    }

    private static <T> T join(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw ex;
        }
    }
}
