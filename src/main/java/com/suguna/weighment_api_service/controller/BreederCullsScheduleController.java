package com.suguna.weighment_api_service.controller;

import com.suguna.weighment_api_service.dto.common.WeighmentImageUploadResponse;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentResponse;
import com.suguna.weighment_api_service.dto.transaction.WeighmentSubmissionDetailResponse;
import com.suguna.weighment_api_service.dto.transaction.WeighmentSubmissionHistoryResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.ResendPartyOtpRequest;
import com.suguna.weighment_api_service.dto.weighment.otp.ResendPartyOtpResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.ScheduleOtpStatusResponse;
import com.suguna.weighment_api_service.dto.weighment.otp.VerifyPartyOtpRequest;
import com.suguna.weighment_api_service.dto.weighment.otp.VerifyPartyOtpResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleActionResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDetailResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListResponse;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.VehiclePhotoUploadResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.service.BreederCullsDcService;
import com.suguna.weighment_api_service.service.BreederCullsLiftingService;
import com.suguna.weighment_api_service.service.BreederCullsScheduleService;
import com.suguna.weighment_api_service.service.DcPdfFile;
import com.suguna.weighment_api_service.service.DcPdfService;
import com.suguna.weighment_api_service.storage.WeighmentImageCategory;
import com.suguna.weighment_api_service.util.MultipartPhotos;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/weighment/breeder-culls")
@Tag(name = "Breeder Culls Lifting", description = "Breeder culls wholesale lifting list, detail and farm weighment")
public class BreederCullsScheduleController {

    private final BreederCullsScheduleService scheduleService;
    private final BreederCullsLiftingService liftingService;
    private final BreederCullsDcService dcService;
    private final DcPdfService dcPdfService;

    public BreederCullsScheduleController(
            BreederCullsScheduleService scheduleService,
            BreederCullsLiftingService liftingService,
            BreederCullsDcService dcService,
            DcPdfService dcPdfService) {
        this.scheduleService = scheduleService;
        this.liftingService = liftingService;
        this.dcService = dcService;
        this.dcPdfService = dcPdfService;
    }

    @GetMapping("/schedules")
    public ResponseEntity<ScheduleListResponse> listSchedules(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer lookbackDays,
            @RequestParam(required = false) String scheduleIds,
            @RequestParam(required = false) String scheduleNo,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String deliveryStatus,
            @RequestParam(required = false) String farmCode,
            @RequestParam(required = false) String vehicleNo,
            @RequestParam(required = false) String birdType,
            @RequestParam(required = false) String q) {
        ScheduleListFilter listFilter;
        try {
            listFilter = ScheduleListFilter.fromQuery(
                    lookbackDays,
                    scheduleIds,
                    null,
                    scheduleNo,
                    fromDate,
                    toDate,
                    deliveryStatus,
                    farmCode,
                    vehicleNo,
                    birdType,
                    q);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
        return ResponseEntity.ok(scheduleService.listSchedules(supervisor, status, lookbackDays, listFilter));
    }

    @GetMapping("/schedules/detail")
    public ResponseEntity<ScheduleDetailResponse> getScheduleDetail(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return ResponseEntity.ok(scheduleService.getScheduleDetails(supervisor, scheduleId));
    }

    /** Same lifting DC payload as {@code GET /weighment/schedules/dc}, with {@code saleType=BRCULLS}. */
    @GetMapping("/schedules/dc")
    public ResponseEntity<WeighmentDcResponse> getLiftingDcByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return ResponseEntity.ok(dcService.getLiftingDc(supervisor, scheduleId));
    }

    @GetMapping("/schedules/{scheduleId}/dc")
    public ResponseEntity<WeighmentDcResponse> getLiftingDc(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @PathVariable String scheduleId) {
        return ResponseEntity.ok(dcService.getLiftingDc(supervisor, scheduleId));
    }

    @GetMapping(value = "/schedules/dc/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getLiftingDcPdfByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return pdfResponse(dcPdfService.breederLiftingPdf(supervisor, scheduleId));
    }

    @GetMapping(value = "/schedules/{scheduleId}/dc/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getLiftingDcPdf(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @PathVariable String scheduleId) {
        return pdfResponse(dcPdfService.breederLiftingPdf(supervisor, scheduleId));
    }

    private static ResponseEntity<byte[]> pdfResponse(DcPdfFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.fileName() + "\"")
                .body(file.content());
    }

    @PostMapping("/schedules/download")
    public ResponseEntity<ScheduleActionResponse> markDownloaded(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody MarkScheduleDownloadedRequest request) {
        return ResponseEntity.ok(liftingService.markDownloaded(supervisor, scheduleId, request));
    }

    @PostMapping("/schedules/start")
    public ResponseEntity<ScheduleActionResponse> startSchedule(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody StartScheduleRequest request) {
        return ResponseEntity.ok(liftingService.startSchedule(supervisor, scheduleId, request));
    }

    @GetMapping("/schedules/otp")
    public ResponseEntity<ScheduleOtpStatusResponse> getOtpStatus(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return ResponseEntity.ok(liftingService.getOtpStatus(supervisor, scheduleId));
    }

    @PostMapping("/schedules/otp/verify")
    public ResponseEntity<VerifyPartyOtpResponse> verifyPartyOtp(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody VerifyPartyOtpRequest request) {
        return ResponseEntity.ok(liftingService.verifyPartyOtp(supervisor, scheduleId, request));
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<ResendPartyOtpResponse> resendPartyOtp(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @Valid @RequestBody ResendPartyOtpRequest request) {
        return ResponseEntity.ok(liftingService.resendPartyOtp(supervisor, request));
    }

    @RequestMapping(value = "/schedules/vehicle", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<UpdateScheduleVehicleResponse> updateVehicle(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody UpdateScheduleVehicleRequest request) {
        return ResponseEntity.ok(liftingService.updateVehicle(supervisor, scheduleId, request));
    }

    @PostMapping(value = "/schedules/vehicle-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehiclePhotoUploadResponse> uploadVehiclePhoto(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            @RequestParam(value = "photos", required = false) MultipartFile[] photos,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant capturedAt) {
        return ResponseEntity.ok(liftingService.uploadVehiclePhotos(
                supervisor, scheduleId, MultipartPhotos.resolve(photo, photos), capturedAt));
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WeighmentImageUploadResponse> uploadImages(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @RequestParam String category,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            @RequestParam(value = "photos", required = false) MultipartFile[] photos,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant capturedAt) {
        return ResponseEntity.ok(liftingService.uploadImages(
                supervisor,
                scheduleId,
                WeighmentImageCategory.parse(category),
                MultipartPhotos.resolve(photo, photos),
                capturedAt));
    }

    @PostMapping("/transactions")
    public ResponseEntity<SubmitCompletedWeighmentResponse> submitCompletedWeighment(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @Valid @RequestBody SubmitCompletedWeighmentRequest request) {
        return ResponseEntity.ok(liftingService.submitCompletedWeighment(supervisor, request));
    }

    @GetMapping("/transactions/detail")
    public ResponseEntity<WeighmentSubmissionDetailResponse> getSubmissionDetail(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return ResponseEntity.ok(liftingService.getSubmissionDetail(supervisor, scheduleId));
    }

    @GetMapping("/transactions/history")
    public ResponseEntity<WeighmentSubmissionHistoryResponse> getSubmissionHistory(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @RequestParam String scheduleId) {
        return ResponseEntity.ok(liftingService.getSubmissionHistory(supervisor, scheduleId));
    }
}
