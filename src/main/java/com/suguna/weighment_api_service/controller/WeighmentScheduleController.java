package com.suguna.weighment_api_service.controller;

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
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.UpdateScheduleVehicleResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.VehiclePhotoUploadResponse;
import com.suguna.weighment_api_service.breederculls.BreederCullsListFilter;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.service.BreederCullsScheduleService;
import com.suguna.weighment_api_service.service.DcPdfFile;
import com.suguna.weighment_api_service.service.DcPdfService;
import com.suguna.weighment_api_service.service.ScheduleDcDocumentService;
import com.suguna.weighment_api_service.service.ScheduleOtpService;
import com.suguna.weighment_api_service.service.ScheduleService;
import com.suguna.weighment_api_service.service.ScheduleVehicleService;
import com.suguna.weighment_api_service.service.WeighmentVehiclePhotoService;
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
@RequestMapping("/weighment/schedules")
@Tag(name = "Lifting Schedules", description = "Schedule list, details, download and start")
public class WeighmentScheduleController {

    private final ScheduleService scheduleService;
    private final BreederCullsScheduleService breederCullsScheduleService;
    private final ScheduleDcDocumentService scheduleDcDocumentService;
    private final DcPdfService dcPdfService;
    private final ScheduleOtpService scheduleOtpService;
    private final WeighmentVehiclePhotoService vehiclePhotoService;
    private final ScheduleVehicleService scheduleVehicleService;

    public WeighmentScheduleController(
            ScheduleService scheduleService,
            BreederCullsScheduleService breederCullsScheduleService,
            ScheduleDcDocumentService scheduleDcDocumentService,
            DcPdfService dcPdfService,
            ScheduleOtpService scheduleOtpService,
            WeighmentVehiclePhotoService vehiclePhotoService,
            ScheduleVehicleService scheduleVehicleService) {
        this.scheduleService = scheduleService;
        this.breederCullsScheduleService = breederCullsScheduleService;
        this.scheduleDcDocumentService = scheduleDcDocumentService;
        this.dcPdfService = dcPdfService;
        this.scheduleOtpService = scheduleOtpService;
        this.vehiclePhotoService = vehiclePhotoService;
        this.scheduleVehicleService = scheduleVehicleService;
    }

    @GetMapping
    public ResponseEntity<ScheduleListResponse> listSchedules(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer lookbackDays,
            @RequestParam(required = false) String scheduleIds,
            @RequestParam(required = false) String saleType,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String ordertype,
            @RequestParam(required = false) String scheduleType,
            @RequestParam(required = false) String scheduleNo,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String deliveryStatus,
            @RequestParam(required = false) String farmCode,
            @RequestParam(required = false) String vehicleNo,
            @RequestParam(required = false) String birdType,
            @RequestParam(required = false) String q) {
        ScheduleListFilter listFilter = parseListFilter(
                lookbackDays,
                scheduleIds,
                scheduleType,
                scheduleNo,
                fromDate,
                toDate,
                deliveryStatus,
                farmCode,
                vehicleNo,
                birdType,
                q);
        if (BreederCullsListFilter.matches(saleType, source, ordertype) || listFilter.requestsBreederOnly()) {
            return ResponseEntity.ok(
                    breederCullsScheduleService.listSchedules(supervisor, status, lookbackDays, listFilter));
        }
        return ResponseEntity.ok(
                scheduleService.getAssignedSchedules(supervisor, status, lookbackDays, listFilter));
    }

    private static ScheduleListFilter parseListFilter(
            Integer lookbackDays,
            String scheduleIds,
            String scheduleType,
            String scheduleNo,
            String fromDate,
            String toDate,
            String deliveryStatus,
            String farmCode,
            String vehicleNo,
            String birdType,
            String q) {
        try {
            return ScheduleListFilter.fromQuery(
                    lookbackDays,
                    scheduleIds,
                    scheduleType,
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
    }

    /** Use for composite schedule ids (e.g. {@code 211342644/1.1}) — slashes cannot be extra path segments. */
    @GetMapping("/detail")
    public ResponseEntity<ScheduleDetailResponse> getScheduleDetail(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId) {
        return ResponseEntity.ok(scheduleService.getScheduleDetails(supervisor, scheduleId));
    }

    @GetMapping("/{scheduleId}")
    public ResponseEntity<ScheduleDetailResponse> getSchedule(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId) {
        return ResponseEntity.ok(scheduleService.getScheduleDetails(supervisor, scheduleId));
    }

    /** Use for composite schedule ids (e.g. {@code 211342644/1.1}). */
    @GetMapping("/dc")
    public ResponseEntity<WeighmentDcResponse> getLiftingDcByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId) {
        return ResponseEntity.ok(scheduleDcDocumentService.getLiftingDc(supervisor, scheduleId));
    }

    @GetMapping("/{scheduleId}/dc")
    public ResponseEntity<WeighmentDcResponse> getLiftingDc(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId) {
        return ResponseEntity.ok(scheduleDcDocumentService.getLiftingDc(supervisor, scheduleId));
    }

    /** Use for composite schedule ids (e.g. {@code 211342644/1.1}). */
    @GetMapping(value = "/dc/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getLiftingDcPdfByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId) {
        return pdfResponse(dcPdfService.liftingPdf(supervisor, scheduleId));
    }

    @GetMapping(value = "/{scheduleId}/dc/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getLiftingDcPdf(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId) {
        return pdfResponse(dcPdfService.liftingPdf(supervisor, scheduleId));
    }

    private static ResponseEntity<byte[]> pdfResponse(DcPdfFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.fileName() + "\"")
                .body(file.content());
    }

    @PostMapping("/download")
    public ResponseEntity<ScheduleActionResponse> markDownloadedByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody MarkScheduleDownloadedRequest request) {
        return ResponseEntity.ok(scheduleService.markDownloaded(supervisor, scheduleId, request));
    }

    @PostMapping("/start")
    public ResponseEntity<ScheduleActionResponse> startScheduleByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody StartScheduleRequest request) {
        return ResponseEntity.ok(scheduleService.startSchedule(supervisor, scheduleId, request));
    }

    @GetMapping("/otp")
    public ResponseEntity<ScheduleOtpStatusResponse> getOtpStatusByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId) {
        return ResponseEntity.ok(scheduleOtpService.getOtpStatus(supervisor, scheduleId));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<VerifyPartyOtpResponse> verifyPartyOtpByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody VerifyPartyOtpRequest request) {
        return ResponseEntity.ok(scheduleOtpService.verifyPartyOtp(supervisor, scheduleId, request));
    }

    @PostMapping("/{scheduleId}/download")
    public ResponseEntity<ScheduleActionResponse> markDownloaded(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId,
            @Valid @RequestBody MarkScheduleDownloadedRequest request) {
        return ResponseEntity.ok(scheduleService.markDownloaded(supervisor, scheduleId, request));
    }

    /**
     * Use when schedule id contains {@code /} (e.g. {@code 211342644/1.1}) — same as download/start query style.
     * POST is accepted for mobile clients that do not send PATCH (spec uses PATCH).
     */
    @RequestMapping(value = "/vehicle", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<UpdateScheduleVehicleResponse> updateVehicleByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @Valid @RequestBody UpdateScheduleVehicleRequest request) {
        return ResponseEntity.ok(scheduleVehicleService.updateVehicle(supervisor, scheduleId, request));
    }

    @RequestMapping(value = "/{scheduleId}/vehicle", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<UpdateScheduleVehicleResponse> updateVehicle(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId,
            @Valid @RequestBody UpdateScheduleVehicleRequest request) {
        return ResponseEntity.ok(scheduleVehicleService.updateVehicle(supervisor, scheduleId, request));
    }

    @PostMapping("/{scheduleId}/start")
    public ResponseEntity<ScheduleActionResponse> startSchedule(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId,
            @Valid @RequestBody StartScheduleRequest request) {
        return ResponseEntity.ok(scheduleService.startSchedule(supervisor, scheduleId, request));
    }

    @GetMapping("/{scheduleId}/otp")
    public ResponseEntity<ScheduleOtpStatusResponse> getOtpStatus(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor, @PathVariable String scheduleId) {
        return ResponseEntity.ok(scheduleOtpService.getOtpStatus(supervisor, scheduleId));
    }

    @PostMapping("/{scheduleId}/otp/verify")
    public ResponseEntity<VerifyPartyOtpResponse> verifyPartyOtp(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId,
            @Valid @RequestBody VerifyPartyOtpRequest request) {
        return ResponseEntity.ok(scheduleOtpService.verifyPartyOtp(supervisor, scheduleId, request));
    }

    @PostMapping(value = "/vehicle-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehiclePhotoUploadResponse> uploadVehiclePhotoByQuery(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @RequestParam String scheduleId,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            @RequestParam(value = "photos", required = false) MultipartFile[] photos,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant capturedAt) {
        return ResponseEntity.ok(vehiclePhotoService.uploadVehiclePhotos(
                supervisor, scheduleId, MultipartPhotos.resolve(photo, photos), capturedAt));
    }

    @PostMapping(value = "/{scheduleId}/vehicle-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehiclePhotoUploadResponse> uploadVehiclePhoto(
            @AuthenticationPrincipal AuthenticatedSupervisor supervisor,
            @PathVariable String scheduleId,
            @RequestParam(value = "photo", required = false) MultipartFile photo,
            @RequestParam(value = "photos", required = false) MultipartFile[] photos,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant capturedAt) {
        return ResponseEntity.ok(vehiclePhotoService.uploadVehiclePhotos(
                supervisor, scheduleId, MultipartPhotos.resolve(photo, photos), capturedAt));
    }
}
