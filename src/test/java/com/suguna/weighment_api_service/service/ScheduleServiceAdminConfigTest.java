package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleAdminConfigDto;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ScheduleServiceAdminConfigTest {

    @Test
    void weightToleranceLimitFillsMinAndMax() {
        LiftingSchedule schedule = new LiftingSchedule();
        schedule.setToleranceMin(1.8);
        schedule.setToleranceMax(2.4);
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setWeightToleranceLimit(new BigDecimal("30"));

        ScheduleService.applyWeightTolerance(schedule, config);

        assertEquals(30d, schedule.getToleranceMin());
        assertEquals(30d, schedule.getToleranceMax());
    }

    @Test
    void zeroLimitIsKept() {
        LiftingSchedule schedule = new LiftingSchedule();
        schedule.setToleranceMin(1.8);
        schedule.setToleranceMax(2.4);
        ScheduleAdminConfigDto config = new ScheduleAdminConfigDto();
        config.setWeightToleranceLimit(BigDecimal.ZERO);

        ScheduleService.applyWeightTolerance(schedule, config);

        assertEquals(0d, schedule.getToleranceMin());
        assertEquals(0d, schedule.getToleranceMax());
    }

    @Test
    void missingLimitUsesDefault30Percent() {
        LiftingSchedule schedule = new LiftingSchedule();
        schedule.setToleranceMin(1.8);
        schedule.setToleranceMax(2.4);

        ScheduleService.applyWeightTolerance(schedule, new ScheduleAdminConfigDto());
        assertEquals(30d, schedule.getToleranceMin());
        assertEquals(30d, schedule.getToleranceMax());

        schedule.setToleranceMin(5);
        schedule.setToleranceMax(5);
        ScheduleService.applyWeightTolerance(schedule, null);
        assertEquals(30d, schedule.getToleranceMin());
        assertEquals(30d, schedule.getToleranceMax());
    }
}
