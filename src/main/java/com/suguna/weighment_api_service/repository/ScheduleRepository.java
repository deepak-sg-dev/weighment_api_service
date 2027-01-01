package com.suguna.weighment_api_service.repository;

import com.suguna.weighment_api_service.constants.ScheduleStatus;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.MarkScheduleDownloadedRequest;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleListFilter;
import com.suguna.weighment_api_service.dto.weighment.schedule.StartScheduleRequest;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ScheduleRepository {

    List<LiftingSchedule> findBySupervisorIdAndStatusIn(
            String supervisorId,
            Set<ScheduleStatus> statuses,
            ScheduleListFilter listFilter,
            boolean includeAllStatuses);

    List<LiftingSchedule> findByVehicleNo(String compactVehicleNo, ScheduleListFilter listFilter);

    Optional<LiftingSchedule> findByScheduleIdAndSupervisorId(String scheduleId, String supervisorId);

    Optional<LiftingSchedule> findByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo);

    /** Lighter read for start/download (no GPS join). */
    Optional<LiftingSchedule> findForActionByScheduleIdAndSupervisorId(String scheduleId, String supervisorId);

    Optional<LiftingSchedule> findForActionByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo);

    /** DC print: farmer/customer columns, no GPS view / weighment vehicle subqueries. */
    Optional<LiftingSchedule> findForDcByScheduleIdAndSupervisorId(String scheduleId, String supervisorId);

    Optional<LiftingSchedule> findForDcByScheduleIdAndVehicleNo(String scheduleId, String compactVehicleNo);

    /** Public DC PDF lookup by schedule id only. */
    Optional<LiftingSchedule> findForDcByScheduleId(String scheduleId);

    LiftingSchedule save(LiftingSchedule schedule);

    void markDownloaded(String supervisorId, String scheduleId, MarkScheduleDownloadedRequest request);

    void markDownloadedByVehicle(
            String compactVehicleNo, String updatedBy, String scheduleId, MarkScheduleDownloadedRequest request);

    void start(String supervisorId, String scheduleId, StartScheduleRequest request);

    void updateVehicle(
            String supervisorId,
            String scheduleId,
            String vehicleNumber,
            String driverName,
            String driverMobile,
            String vehicleType,
            String updatedBy);
}
