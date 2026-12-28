package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.config.ApiV2Properties;
import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.constants.ErrorCode;
import com.suguna.weighment_api_service.constants.ErrorCodes;
import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.constants.WeighmentWorkflowStep;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.common.WeighmentImageUploadResponse;
import com.suguna.weighment_api_service.dto.common.WeighmentImageUploadResponse.UploadedImage;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest.WeighmentEntry;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentResponse;
import com.suguna.weighment_api_service.dto.transaction.WeighmentSubmissionDetailResponse;
import com.suguna.weighment_api_service.dto.transaction.WeighmentSubmissionHistoryResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.PartyOtpStatusDto;
import com.suguna.weighment_api_service.dto.weighment.otp.PartyType;
import com.suguna.weighment_api_service.dto.weighment.otp.ResendPartyOtpRequest;
import com.suguna.weighment_api_service.dto.weighment.otp.ResendPartyOtpResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.ScheduleOtpStatusResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.VerifyPartyOtpRequest;
import com.suguna.weighment_api_service.dto.weighment.otp.VerifyPartyOtpResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleActionResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleVehicleDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.VehiclePhotoUploadResponse;
import com.suguna.weighment_api_service.exception.ApiException;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.exception.BusinessValidationException;
import com.suguna.weighment_api_service.exception.ConflictException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.integration.oracle.BreederCullsScheduleSqlClient;
import com.suguna.weighment_api_service.integration.oracle.ScheduleOtpSqlClient.ScheduleOtpRow;
import com.suguna.weighment_api_service.integration.oracle.TransactionSqlClient;
import com.suguna.weighment_api_service.integration.oracle.TransactionSqlClient.SubmissionHeaderSnapshot;
import com.suguna.weighment_api_service.integration.oracle.WeighmentDetailSqlClient;
import com.suguna.weighment_api_service.integration.oracle.WeighmentDetailSqlClient.StoredWeighmentDetailLine;
import com.suguna.weighment_api_service.integration.oracle.WeighmentImageRefSqlClient.WeighmentImageRefInsert;
import com.suguna.weighment_api_service.mapper.WeighmentSubmissionMapper;
import com.suguna.weighment_api_service.repository.TransactionRepository;
import com.suguna.weighment_api_service.repository.WeighmentImageRefRepository;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.storage.WeighmentImageCategory;
import com.suguna.weighment_api_service.storage.WeighmentImageDomain;
import com.suguna.weighment_api_service.storage.WeighmentImageStorageService;
import com.suguna.weighment_api_service.util.LiveReadingValidation;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import com.suguna.weighment_api_service.util.VehicleTypeSupport;
import com.suguna.weighment_api_service.util.WeighmentEntryCategory;
import com.suguna.weighment_api_service.util.WeighmentSubmitKeys;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class BreederCullsLiftingService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private static final DateTimeFormatter ISO_INSTANT = DateTimeFormatter.ISO_INSTANT;

    private final BreederCullsScheduleService scheduleService;
    private final BreederCullsScheduleSqlClient sqlClient;
    private final TransactionRepository transactionRepository;
    private final TransactionSqlClient transactionSqlClient;
    private final WeighmentDetailSqlClient weighmentDetailSqlClient;
    private final WeighmentSubmissionMapper submissionMapper;
    private final WeighmentImageStorageService imageStorageService;
    private final WeighmentImageRefRepository weighmentImageRefRepository;
    private final OtpResendTracker otpResendTracker;
    private final ApiV2Properties apiV2Properties;
    private final OracleErpProperties erpProperties;
    private final ScheduleWorkflowService scheduleWorkflowService;

    public BreederCullsLiftingService(
            BreederCullsScheduleService scheduleService,
            BreederCullsScheduleSqlClient sqlClient,
            TransactionRepository transactionRepository,
            TransactionSqlClient transactionSqlClient,
            WeighmentDetailSqlClient weighmentDetailSqlClient,
            WeighmentSubmissionMapper submissionMapper,
            WeighmentImageStorageService imageStorageService,
            WeighmentImageRefRepository weighmentImageRefRepository,
            OtpResendTracker otpResendTracker,
            ApiV2Properties apiV2Properties,
            OracleErpProperties erpProperties,
            ScheduleWorkflowService scheduleWorkflowService) {
        this.scheduleService = scheduleService;
        this.sqlClient = sqlClient;
        this.transactionRepository = transactionRepository;
        this.transactionSqlClient = transactionSqlClient;
        this.weighmentDetailSqlClient = weighmentDetailSqlClient;
        this.submissionMapper = submissionMapper;
        this.imageStorageService = imageStorageService;
        this.weighmentImageRefRepository = weighmentImageRefRepository;
        this.otpResendTracker = otpResendTracker;
        this.apiV2Properties = apiV2Properties;
        this.erpProperties = erpProperties;
        this.scheduleWorkflowService = scheduleWorkflowService;
    }

    public ScheduleActionResponse markDownloaded(
            AuthenticatedSupervisor supervisor, String scheduleId, MarkScheduleDownloadedRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = scheduleService.requireAction(supervisor, scheduleId);
        ensureNotClosed(schedule);
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        sqlClient.markDownloaded(supervisor.getSupervisor().getCode(), normalized, request);
        return ScheduleActionResponse.success(
                normalized, ScheduleStatus.DOWNLOADED.name(), "Schedule marked as downloaded");
    }

    public ScheduleActionResponse startSchedule(
            AuthenticatedSupervisor supervisor, String scheduleId, StartScheduleRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = scheduleService.requireAction(supervisor, scheduleId);
        ensureNotClosed(schedule);
        if (schedule.getStatus() == ScheduleStatus.COMPLETED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is already completed");
        }
        sqlClient.start(supervisor.getSupervisor().getCode(), scheduleId, request);
        return ScheduleActionResponse.success(
                ScheduleIdSupport.normalize(scheduleId),
                ScheduleStatus.IN_PROGRESS.name(),
                "Schedule started");
    }

    public ScheduleOtpStatusResponse getOtpStatus(AuthenticatedSupervisor supervisor, String scheduleId) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        LiftingSchedule schedule = scheduleService.requireAction(supervisor, scheduleId);
        ScheduleOtpRow row = requireOtpRow(supervisor, scheduleId);
        var config = scheduleWorkflowService.loadEffectiveConfig(schedule, BreederCullsConstants.SALE_TYPE);
        boolean farmerOtpRequired =
                scheduleWorkflowService.isFarmerOtpRequired(BreederCullsConstants.SALE_TYPE, config);
        boolean traderOtpRequired =
                scheduleWorkflowService.isTraderOtpRequired(BreederCullsConstants.SALE_TYPE, config);
        return ScheduleOtpStatusResponse.builder()
                .success(true)
                .scheduleId(ScheduleIdSupport.normalize(scheduleId))
                .farmer(PartyOtpStatusDto.builder()
                        .required(farmerOtpRequired && row.isFarmerOtpRequired())
                        .mobile(row.farmerMobile())
                        .build())
                .trader(PartyOtpStatusDto.builder()
                        .required(traderOtpRequired && row.isTraderOtpRequired())
                        .mobile(null)
                        .build())
                .build();
    }

    public VerifyPartyOtpResponse verifyPartyOtp(
            AuthenticatedSupervisor supervisor, String scheduleId, VerifyPartyOtpRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = scheduleService.requireAction(supervisor, scheduleId);
        PartyType partyType = request.getPartyType();
        if (partyType == PartyType.CUSTOMER) {
            throw new BadRequestException("CUSTOMER OTP is not used for breeder culls lifting");
        }
        var config = scheduleWorkflowService.loadEffectiveConfig(schedule, BreederCullsConstants.SALE_TYPE);
        boolean partyOtpRequired = partyType == PartyType.TRADER
                ? scheduleWorkflowService.isTraderOtpRequired(BreederCullsConstants.SALE_TYPE, config)
                : scheduleWorkflowService.isFarmerOtpRequired(BreederCullsConstants.SALE_TYPE, config);
        if (!partyOtpRequired) {
            return VerifyPartyOtpResponse.builder()
                    .success(true)
                    .scheduleId(ScheduleIdSupport.normalize(scheduleId))
                    .partyType(partyType)
                    .message(partyType.name().toLowerCase(Locale.ROOT) + " OTP is not required")
                    .build();
        }
        ScheduleOtpRow row = requireOtpRow(supervisor, scheduleId);
        boolean configured = partyType == PartyType.FARMER ? row.isFarmerOtpRequired() : row.isTraderOtpRequired();
        if (!configured) {
            return VerifyPartyOtpResponse.builder()
                    .success(true)
                    .scheduleId(ScheduleIdSupport.normalize(scheduleId))
                    .partyType(partyType)
                    .message(partyType.name().toLowerCase(Locale.ROOT) + " OTP is not configured")
                    .build();
        }
        boolean verified = partyType == PartyType.FARMER
                ? row.farmerOtpMatches(request.getOtp())
                : row.traderOtpMatches(request.getOtp());
        if (!verified) {
            throw new BusinessValidationException(
                    partyType == PartyType.FARMER ? ErrorCodes.INVALID_FARMER_OTP : ErrorCodes.INVALID_TRADER_OTP,
                    partyType == PartyType.FARMER ? "Invalid farmer OTP" : "Invalid trader OTP");
        }
        return VerifyPartyOtpResponse.builder()
                .success(true)
                .scheduleId(ScheduleIdSupport.normalize(scheduleId))
                .partyType(partyType)
                .message(partyType.name().toLowerCase(Locale.ROOT) + " OTP verified")
                .build();
    }

    public ResendPartyOtpResponse resendPartyOtp(AuthenticatedSupervisor supervisor, ResendPartyOtpRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        String scheduleId = ScheduleIdSupport.normalize(request.getScheduleId());
        scheduleService.requireAction(supervisor, scheduleId);
        PartyType partyType = request.getPartyType();
        if (partyType == PartyType.CUSTOMER) {
            throw new BadRequestException("CUSTOMER OTP is not used for breeder culls lifting");
        }
        String newOtp = String.format(Locale.ROOT, "%05d", OTP_RANDOM.nextInt(100_000));
        sqlClient.replacePartyOtp(supervisor.getSupervisor().getCode(), scheduleId, partyType, newOtp);
        int count = otpResendTracker.recordResend(scheduleId, partyType, null);
        Instant sent = Instant.now();
        return ResendPartyOtpResponse.builder()
                .success(true)
                .message("OTP sent")
                .scheduleId(scheduleId)
                .partyType(partyType)
                .sentAt(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(sent.atOffset(ZoneOffset.ofHoursMinutes(5, 30))))
                .expiresInSeconds(apiV2Properties.getOtpExpiresSeconds())
                .resendCount(count)
                .maxResends(apiV2Properties.getOtpResendMax())
                .nextResendAfterSeconds(apiV2Properties.getOtpResendCooldownSeconds())
                .build();
    }

    public UpdateScheduleVehicleResponse updateVehicle(
            AuthenticatedSupervisor supervisor, String scheduleId, UpdateScheduleVehicleRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        LiftingSchedule schedule = scheduleService.requireAction(supervisor, scheduleId);
        ensureNotClosed(schedule);
        UpdateScheduleVehicleRequest.VehiclePayload vehicle = request.getVehicle();
        String plate = VehicleRegistrationSupport.normalizeOrNull(vehicle.getNumber());
        if (plate == null) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED, "vehicle number is required (ERP placeholder '-' is not stored)");
        }
        String vehicleTypeCode = VehicleTypeSupport.toStorageCode(vehicle.getVehicleType());
        if (vehicle.getVehicleType() != null && !vehicle.getVehicleType().isBlank() && vehicleTypeCode == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "vehicle type must be P (PRIMARY) or S (SECONDARY)");
        }
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        sqlClient.updateVehicle(
                supervisor.getSupervisor().getCode(),
                normalized,
                plate,
                vehicle.getDriverName().trim(),
                vehicle.getDriverMobile().trim(),
                supervisor.getSupervisor().getCode());
        ScheduleVehicleDto dto = new ScheduleVehicleDto();
        dto.setNumber(plate);
        dto.setDriverName(vehicle.getDriverName().trim());
        dto.setDriverMobile(vehicle.getDriverMobile().trim());
        dto.setVehicleType(VehicleTypeSupport.toApiLabel(vehicleTypeCode));
        return UpdateScheduleVehicleResponse.builder()
                .success(true)
                .message("Vehicle updated")
                .scheduleId(normalized)
                .vehicle(dto)
                .updatedAt(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                        Instant.now().atOffset(ZoneOffset.ofHoursMinutes(5, 30))))
                .build();
    }

    public VehiclePhotoUploadResponse uploadVehiclePhotos(
            AuthenticatedSupervisor supervisor, String scheduleId, List<MultipartFile> photos, Instant capturedAt) {
        WeighmentImageUploadResponse uploaded =
                uploadImages(supervisor, scheduleId, WeighmentImageCategory.VEHICLE, photos, capturedAt);
        return VehiclePhotoUploadResponse.builder()
                .success(uploaded.isSuccess())
                .scheduleId(uploaded.getScheduleId())
                .photos(uploaded.getPhotos() == null
                        ? List.of()
                        : uploaded.getPhotos().stream()
                                .map(item -> VehiclePhotoUploadResponse.VehiclePhotoInfo.builder()
                                        .fileKey(item.getFileKey())
                                        .uploadedAt(item.getUploadedAt())
                                        .build())
                                .toList())
                .photo(uploaded.getPhoto() == null
                        ? null
                        : VehiclePhotoUploadResponse.VehiclePhotoInfo.builder()
                                .fileKey(uploaded.getPhoto().getFileKey())
                                .uploadedAt(uploaded.getPhoto().getUploadedAt())
                                .build())
                .build();
    }

    @Transactional
    public WeighmentImageUploadResponse uploadImages(
            AuthenticatedSupervisor supervisor,
            String scheduleId,
            WeighmentImageCategory category,
            List<MultipartFile> photos,
            Instant capturedAt) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        if (photos == null || photos.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "At least one photo is required");
        }
        if (category == null || category.defaultDomain() != WeighmentImageDomain.LIFTING) {
            throw new BadRequestException("Only lifting image categories are valid for breeder culls");
        }
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        scheduleService.requireAction(supervisor, normalized);
        List<WeighmentImageStorageService.StoredWeighmentImage> stored = imageStorageService.storeScheduleImages(
                photos, WeighmentImageDomain.LIFTING, BreederCullsConstants.SALE_TYPE, normalized, category.kind(), null);
        String uploadedBy = trimUploadedBy(supervisor.getSupervisor().getCode());
        for (WeighmentImageStorageService.StoredWeighmentImage item : stored) {
            weighmentImageRefRepository.save(new WeighmentImageRefInsert(
                    erpProperties.getWeighmentImageRefApplicationCode(),
                    normalized,
                    null,
                    WeighmentImageDomain.LIFTING.name(),
                    BreederCullsConstants.SALE_TYPE,
                    category.name(),
                    item.relativeFileKey(),
                    capturedAt,
                    uploadedBy));
        }
        String uploadedAt = Instant.now().atOffset(ZoneOffset.UTC).format(ISO_INSTANT);
        List<UploadedImage> uploaded = stored.stream()
                .map(item -> UploadedImage.builder()
                        .fileKey(item.relativeFileKey())
                        .uploadedAt(uploadedAt)
                        .build())
                .toList();
        return WeighmentImageUploadResponse.builder()
                .success(true)
                .scheduleId(normalized)
                .category(category.name())
                .domain(WeighmentImageDomain.LIFTING.folderName())
                .capturedAt(capturedAt != null ? capturedAt.atOffset(ZoneOffset.UTC).format(ISO_INSTANT) : null)
                .photo(uploaded.isEmpty() ? null : uploaded.get(0))
                .photos(uploaded)
                .build();
    }

    @Transactional
    public SubmitCompletedWeighmentResponse submitCompletedWeighment(
            AuthenticatedSupervisor supervisor, SubmitCompletedWeighmentRequest request) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        validateDevice(supervisor, request.getDeviceId());
        validateSupervisor(supervisor, request.getSupervisorId());
        String scheduleId = WeighmentSubmitKeys.normalizeScheduleId(request.getScheduleId());
        String supervisorCode = supervisor.getSupervisor().getCode();
        LiftingSchedule schedule = scheduleService.requireDetail(supervisor, scheduleId);
        if (schedule.getStatus() == ScheduleStatus.COMPLETED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is already completed");
        }
        validateWeighmentEntries(request.getWeighmentEntries());
        validateTotals(request.getTotals());
        if (request.getFarmValidation() == null) {
            throw new BusinessValidationException(ErrorCodes.VALIDATION_PENDING, "Farm validation evidence is required");
        }
        if (scheduleWorkflowService.isFarmerOtpRequired(
                        BreederCullsConstants.SALE_TYPE,
                        scheduleWorkflowService.loadEffectiveConfig(schedule, BreederCullsConstants.SALE_TYPE))
                && !Boolean.TRUE.equals(request.getFarmValidation().getFarmerOtpVerified())) {
            throw new BusinessValidationException(
                    ErrorCodes.VALIDATION_PENDING, "Farmer OTP verification must be completed before submission");
        }
        if (scheduleWorkflowService.isLiftingStepEnabled(
                        schedule, BreederCullsConstants.SALE_TYPE, WeighmentWorkflowStep.GEOFENCING)
                && !Boolean.TRUE.equals(request.getFarmValidation().getGeofencePassed())) {
            throw new BusinessValidationException(
                    ErrorCodes.BUSINESS_VALIDATION_FAILED, "Geofence validation failed");
        }
        if (request.getSaleType() == null || request.getSaleType().isBlank()) {
            request.setSaleType(BreederCullsConstants.SALE_TYPE);
        }
        if (request.effectiveBirdType() == null && schedule.getOperationType() != null) {
            request.setBirdType(schedule.getOperationType());
        }

        var existing = transactionSqlClient.findByScheduleId(scheduleId, supervisorCode);
        String transactionKey = WeighmentSubmitKeys.transactionKey(scheduleId);
        if (existing.isPresent() && transactionSqlClient.hasWeighmentDetailLines(transactionKey)) {
            sqlClient.markLiftingCompleted(supervisorCode, scheduleId);
            return existing.get().toResponse(scheduleId);
        }
        SubmitCompletedWeighmentResponse response = transactionRepository.submitCompleted(supervisorCode, request);
        sqlClient.markLiftingCompleted(supervisorCode, scheduleId);
        return response;
    }

    public WeighmentSubmissionDetailResponse getSubmissionDetail(
            AuthenticatedSupervisor supervisor, String scheduleId) {
        SubmissionLoad load = loadSubmission(supervisor, scheduleId);
        return submissionMapper.toDetailResponse(load.scheduleId(), load.header(), load.lines());
    }

    public WeighmentSubmissionHistoryResponse getSubmissionHistory(
            AuthenticatedSupervisor supervisor, String scheduleId) {
        SubmissionLoad load = loadSubmission(supervisor, scheduleId);
        return submissionMapper.toHistoryResponse(load.scheduleId(), load.header(), load.lines());
    }

    private SubmissionLoad loadSubmission(AuthenticatedSupervisor supervisor, String scheduleId) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        String supervisorCode = supervisor.getSupervisor().getCode();
        String normalized = WeighmentSubmitKeys.normalizeScheduleId(scheduleId);
        scheduleService.requireDetail(supervisor, normalized);
        SubmissionHeaderSnapshot header = transactionSqlClient
                .findSubmissionHeader(normalized, supervisorCode)
                .orElseThrow(() -> new ResourceNotFoundException("Weighment submission", normalized));
        List<StoredWeighmentDetailLine> lines =
                weighmentDetailSqlClient.listLiftingCompleteLines(WeighmentSubmitKeys.transactionKey(normalized));
        if (lines.isEmpty()) {
            throw new ResourceNotFoundException("Weighment submission lines", normalized);
        }
        return new SubmissionLoad(normalized, header, lines);
    }

    private ScheduleOtpRow requireOtpRow(AuthenticatedSupervisor supervisor, String scheduleId) {
        return sqlClient
                .findOtpContext(supervisor.getSupervisor().getCode(), ScheduleIdSupport.normalize(scheduleId))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", scheduleId));
    }

    private void validateWeighmentEntries(List<WeighmentEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        for (WeighmentEntry entry : entries) {
            WeighmentEntryCategory.validateIfPresent(entry.getSequence(), entry.getCategory());
            if (apiV2Properties.isLiveReadingsRequired()
                    || entry.getLiveReadings() != null
                    || entry.getLiveReadingsAverage() != null) {
                LiveReadingValidation.validateEntry(
                        entry.getSequence(), entry.getLiveReadings(), entry.getLiveReadingsAverage());
            }
        }
    }

    private static void validateTotals(SubmitCompletedWeighmentRequest.WeighmentTotals totals) {
        if (totals == null) {
            throw new BusinessValidationException(ErrorCodes.VALIDATION_PENDING, "Weighment totals are required");
        }
        if (totals.getTotalBirds() == null || totals.getTotalCagesOrBatches() == null) {
            throw new BusinessValidationException(
                    ErrorCodes.VALIDATION_PENDING, "totals.totalBirds and totals.totalCagesOrBatches are required");
        }
        if (totals.getTotalGross() == null || totals.getTotalNet() == null || totals.getTotalTare() == null) {
            throw new BusinessValidationException(
                    ErrorCodes.VALIDATION_PENDING, "totals totalGross, totalNet, and totalTare are required");
        }
    }

    private void validateDevice(AuthenticatedSupervisor supervisor, String deviceId) {
        if (deviceId == null || !supervisor.getDeviceId().equals(deviceId.trim())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "deviceId does not match authenticated session");
        }
    }

    private void validateSupervisor(AuthenticatedSupervisor supervisor, String supervisorId) {
        if (supervisorId == null || supervisorId.isBlank()) {
            return;
        }
        String code = supervisor.getSupervisor().getCode();
        String id = supervisor.getSupervisor().getId();
        if (!supervisorId.trim().equals(code) && !supervisorId.trim().equals(id)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "supervisorId does not match authenticated session");
        }
    }

    private static void ensureNotClosed(LiftingSchedule schedule) {
        if (schedule.getStatus() == ScheduleStatus.CLOSED) {
            throw new ConflictException(ErrorCode.SCHEDULE_CLOSED, "Schedule is closed");
        }
    }

    private static String trimUploadedBy(String supervisorCode) {
        if (supervisorCode == null) {
            return null;
        }
        String trimmed = supervisorCode.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }

    private record SubmissionLoad(
            String scheduleId, SubmissionHeaderSnapshot header, List<StoredWeighmentDetailLine> lines) {}
}
