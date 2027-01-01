package com.suguna.weighment_api_service.repository;

import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;
import com.suguna.weighment_api_service.integration.oracle.LiftingScheduleSqlClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public class OracleBirdsLiftingScheduleRepository implements ScheduleRepository {

    private final LiftingScheduleSqlClient scheduleSqlClient;

    public OracleBirdsLiftingScheduleRepository(LiftingScheduleSqlClient scheduleSqlClient) {
        this.scheduleSqlClient = scheduleSqlClient;
    }

    @Override
    public List<LiftingSchedule> findBySupervisorIdAndStatusIn(
            String supervisorId,
            Set<ScheduleStatus> statuses,
            ScheduleListFilter listFilter,
            boolean includeAllStatuses) {
        return scheduleSqlClient.listSchedules(supervisorId, statuses, listFilter, includeAllStatuses);
    }

    @Override
    public List<LiftingSchedule> findByVehicleNo(String compactVehicleNo, ScheduleListFilter listFilter) {
        return scheduleSqlClient.listSchedulesByVehicle(compactVehicleNo, listFilter);
    }

    @Override
    public Optional<LiftingSchedule> findByScheduleIdAndSupervisorId(String scheduleId, String supervisorId) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleDetails(supervisorId, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleDetailsForVehicle(compactVehicleNo, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findForActionByScheduleIdAndSupervisorId(String scheduleId, String supervisorId) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleForAction(supervisorId, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findForActionByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleForActionByVehicle(compactVehicleNo, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findForDcByScheduleIdAndSupervisorId(String scheduleId, String supervisorId) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleForDc(supervisorId, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findForDcByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleForDcByVehicle(compactVehicleNo, scheduleId));
    }

    @Override
    public Optional<LiftingSchedule> findForDcByScheduleId(String scheduleId) {
        return Optional.ofNullable(scheduleSqlClient.getScheduleForPublicDc(scheduleId));
    }

    @Override
    public LiftingSchedule save(LiftingSchedule schedule) {
        throw new UnsupportedOperationException("Schedule persistence is handled via Oracle SQL/package operations");
    }

    @Override
    public void markDownloaded(String supervisorId, String scheduleId, MarkScheduleDownloadedRequest request) {
        scheduleSqlClient.markScheduleDownloaded(supervisorId, scheduleId, request);
    }

    @Override
    public void markDownloadedByVehicle(
            String compactVehicleNo, String updatedBy, String scheduleId, MarkScheduleDownloadedRequest request) {
        scheduleSqlClient.markScheduleDownloadedByVehicle(compactVehicleNo, updatedBy, scheduleId, request);
    }

    @Override
    public void start(String supervisorId, String scheduleId, StartScheduleRequest request) {
        scheduleSqlClient.startSchedule(supervisorId, scheduleId, request);
    }

    @Override
    public void updateVehicle(
            String supervisorId,
            String scheduleId,
            String vehicleNumber,
            String driverName,
            String driverMobile,
            String vehicleType,
            String updatedBy) {
        scheduleSqlClient.updateVehicleDetails(
                supervisorId, scheduleId, vehicleNumber, driverName, driverMobile, vehicleType, updatedBy);
    }
}
