package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.service.ScheduleDcDocumentService.DcPrintBundle;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.integration.oracle.BreederCullsScheduleSqlClient;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import org.springframework.stereotype.Service;

/** Lifting DC for breeder culls. Same print payload as wholesale lifting, with {@code saleType=BRCULLS}. */
@Service
public class BreederCullsDcService {

    private final BreederCullsScheduleSqlClient sqlClient;
    private final ScheduleDcDocumentService scheduleDcDocumentService;
    private final SupervisorModulePermissionService supervisorModulePermissionService;

    public BreederCullsDcService(
            BreederCullsScheduleSqlClient sqlClient,
            ScheduleDcDocumentService scheduleDcDocumentService,
            SupervisorModulePermissionService supervisorModulePermissionService) {
        this.sqlClient = sqlClient;
        this.scheduleDcDocumentService = scheduleDcDocumentService;
        this.supervisorModulePermissionService = supervisorModulePermissionService;
    }

    public WeighmentDcResponse getLiftingDc(AuthenticatedSupervisor supervisor, String scheduleId) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        LiftingSchedule schedule = sqlClient
                .findDetail(supervisor.getSupervisor().getCode(), normalized)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Schedule not found with id: "
                                + normalized
                                + " for supervisor "
                                + supervisor.getSupervisor().getCode()));
        return getLiftingDc(supervisor, schedule);
    }

    public WeighmentDcResponse getLiftingDc(AuthenticatedSupervisor supervisor, LiftingSchedule schedule) {
        if (schedule.getFarmerId() == null || schedule.getFarmerId().isBlank()) {
            schedule.setFarmerId(schedule.getBranchCode());
        }
        if (schedule.getProductName() == null || schedule.getProductName().isBlank()) {
            schedule.setProductName(schedule.getOperationType());
        }
        return scheduleDcDocumentService.getLiftingDc(
                supervisor, schedule, BreederCullsConstants.SALE_TYPE, schedule.getOperationType());
    }

    public DcPrintBundle getLiftingDcPrint(AuthenticatedSupervisor supervisor, String scheduleId) {
        BreederCullsScheduleService.rejectDriver(supervisor);
        supervisorModulePermissionService.requireModule(supervisor, AppModuleCodes.BREEDER_CULLS);
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        LiftingSchedule schedule = sqlClient
                .findDetail(supervisor.getSupervisor().getCode(), normalized)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Schedule not found with id: "
                                + normalized
                                + " for supervisor "
                                + supervisor.getSupervisor().getCode()));
        if (schedule.getFarmerId() == null || schedule.getFarmerId().isBlank()) {
            schedule.setFarmerId(schedule.getBranchCode());
        }
        if (schedule.getProductName() == null || schedule.getProductName().isBlank()) {
            schedule.setProductName(schedule.getOperationType());
        }
        return scheduleDcDocumentService.getLiftingDcPrint(
                supervisor, schedule, BreederCullsConstants.SALE_TYPE, schedule.getOperationType());
    }

    /** Public PDF: load the breeder schedule by id with no supervisor token. */
    public DcPrintBundle getLiftingDcPrintPublic(String scheduleId) {
        if (scheduleId == null || scheduleId.isBlank()) {
            throw new BadRequestException("scheduleId is required");
        }
        String normalized = ScheduleIdSupport.normalize(scheduleId);
        LiftingSchedule schedule = sqlClient
                .findDetailPublic(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with id: " + normalized));
        if (schedule.getFarmerId() == null || schedule.getFarmerId().isBlank()) {
            schedule.setFarmerId(schedule.getBranchCode());
        }
        if (schedule.getProductName() == null || schedule.getProductName().isBlank()) {
            schedule.setProductName(schedule.getOperationType());
        }
        return scheduleDcDocumentService.getLiftingDcPrint(
                null, schedule, BreederCullsConstants.SALE_TYPE, schedule.getOperationType());
    }
}
