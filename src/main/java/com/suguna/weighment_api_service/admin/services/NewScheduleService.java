package com.suguna.weighment_api_service.admin.services;

import com.suguna.weighment_api_service.admin.dtos.responses.AdminScheduleDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.NewScheduleListResponseDTO;

public interface NewScheduleService {

    NewScheduleListResponseDTO getSchedules(
            Integer page,
            Integer limit,
            String search,
            Long branchId,
            String supervisorId,
            String traderId,
            String depot,
            String vehicleId,
            String pickupDate,
            String status,
            String source);

    AdminScheduleDetailResponseDTO getScheduleDetail(String scheduleNo);
}
