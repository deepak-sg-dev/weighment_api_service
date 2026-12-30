package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView;
import com.suguna.weighment_api_service.dto.weighment.schedule.PartyContactDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleBranchDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleCustomerDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDcDocumentDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDcRegisteredOfficeDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleFarmSummaryDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSupervisorDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleVehicleDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcLineDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcTotalsDto;
import com.suguna.weighment_api_service.service.ScheduleDcDocumentService.DcPrintBundle;
import com.suguna.weighment_api_service.service.ScheduleDcDocumentService.DcPrintExtras;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DcPdfModelMapperTest {

    private final DcPdfModelMapper mapper = new DcPdfModelMapper("v1.0.0");

    @Test
    void liftingSlipUsesRefIdAsSlipNoAndCustomerParty() {
        DcPdfView view = mapper.toRetailLifting(liftingBundle());
        assertEquals("48231", view.getSlipNo());
        assertEquals("SFL - RETAIL - MAHARASTRA", view.getCustomerName());
        assertEquals("234436", view.getCustomerCode());
        assertEquals("ARAVIND RAMCHANDRA BARAVKAR", view.getFarmerName());
        assertEquals("150 KG", view.getFeedStock());
        assertEquals("testing remarks for lifting", view.getRemark());
        assertEquals("0", view.getErrorAckCount());
        assertEquals("1", view.getBleDisconnects());
        assertEquals("88.84 KG", view.getNetWeight());
        assertEquals(3, view.getLines().size());
        assertEquals("23.12", view.getLines().get(0).getWeight());
    }

    @Test
    void deliverySlipUsesShopCustomerAndCategoryColumns() {
        DcPdfView view = mapper.toRetailDelivery(deliveryBundle());
        assertEquals("48231", view.getSlipNo());
        assertEquals("211409243", view.getDeliveryId());
        assertEquals("ROYAL CHICKEN SHOP PUNE", view.getDeliveryCustomerName());
        assertEquals("675751", view.getDeliveryCustomerCode());
        assertEquals("0 Bags", view.getFeedStock());
        assertEquals("Normal", view.getLines().get(0).getCategory());
        assertEquals("-", view.getLines().get(0).getDifference());
        assertTrue(view.getVehicleInOut().contains("/"));
    }

    @Test
    void breederSlipUsesTraderAndRefIdAsServerDcNo() {
        WeighmentDcResponse dc = WeighmentDcResponse.builder()
                .scheduleId("381035")
                .refId("345942")
                .saleType("BRCULLS")
                .scheduledAt("2026-11-06T08:00:00+05:30")
                .scaleNo("HS-211127")
                .birdStockNos(426)
                .feedStock(0.0)
                .customer(ScheduleCustomerDto.builder().code("523597").name("PRASANTAKALITA").build())
                .farmer(farmerBreeder())
                .supervisor(supervisorBreeder())
                .vehicle(vehicle("AS14AC5458", "SAHANUR"))
                .weighmentStartedAt("2026-11-06T02:47:00+05:30")
                .weighmentCompletedAt("2026-11-06T05:33:00+05:30")
                .print(ScheduleDcDocumentDto.builder()
                        .slipNo("345942")
                        .regionCompany("AS-SUGUNA FOODS PRIVATE LIMITED")
                        .breedStrain("SUNBRO 205DF")
                        .hsnCode("01059400")
                        .taxRatePercent(java.math.BigDecimal.ZERO)
                        .build())
                .lines(List.of(
                        line(1, 20, 22.05, 1.10, null, "Normal"),
                        line(2, 15, 10.80, 0.72, null, "Lame"),
                        line(3, 0, 0.00, 0.00, null, "Replacement")))
                .totals(WeighmentDcTotalsDto.builder()
                        .totalBirds(35)
                        .netWeightKg(32.85)
                        .averageBirdWeightKg(0.94)
                        .build())
                .build();
        DcPdfView view = mapper.toBreederLifting(new DcPrintBundle(
                dc, new DcPrintExtras("okay", 2, 0, null, null), "7086248340"));
        assertEquals("523597-PRASANTAKALITA", view.getTraderLabel());
        assertEquals("345942", view.getServerDcNo());
        assertEquals("381035", view.getDeviceDcNo());
        assertEquals("06-11-26", view.getScheduledAt());
        assertEquals("06-11-26 (02:47)", view.getStartAt());
        assertEquals("15", view.getLameBirds());
        assertEquals("10.80", view.getLameWeight());
        assertEquals("20", view.getNetBirds());
        assertEquals("22.05", view.getNetWeight());
        assertEquals("7086248340", view.getTraderMobile());
        assertEquals("1", view.getLines().get(0).getSequence());
        assertEquals("0 Bags", view.getFeedStock());
    }

    @Test
    void registeredOfficeKeepsPhoneAndEmailOnSeparateTightLines() {
        WeighmentDcResponse dc = WeighmentDcResponse.builder()
                .scheduleId("4747482")
                .saleType("RETAIL")
                .print(ScheduleDcDocumentDto.builder()
                        .registeredOffice(ScheduleDcRegisteredOfficeDto.builder()
                                .name("SUGUNA FOODS PRIVATE LIMITED")
                                .address("1057,Jaya Enclave,6th Floor,Avinashi Road,Coimbatore-641018.")
                                .phone("+91 422 4073000")
                                .fax("+91 422 4073333")
                                .cinNo("U01222TZ1994PTC004951")
                                .pan("AADCS0655F")
                                .email("corporate@sugunafoods.com")
                                .website("www.sugunafoods.com")
                                .customerCareNo("1800 103 43 43")
                                .text("Registered office:SUGUNA FOODS PRIVATE LIMITED,1057. Ph No:+91 422 4073000 Email:corporate@sugunafoods.com")
                                .build())
                        .build())
                .lines(List.of())
                .build();
        DcPdfView view = mapper.toRetailDelivery(
                new DcPrintBundle(dc, new DcPrintExtras(null, null, null, null, null)));
        assertEquals(
                "Registered office:SUGUNA FOODS PRIVATE LIMITED,1057,Jaya Enclave,6th Floor,Avinashi Road,Coimbatore-641018.",
                view.getRegisteredOfficeLine1());
        assertTrue(view.getRegisteredOfficeLine2().startsWith("Ph No:"));
        assertTrue(view.getRegisteredOfficeLine3().startsWith("Email:"));
        assertFalse(view.getRegisteredOfficeLine1().contains("Ph No:"));
        assertFalse(view.getRegisteredOfficeLine1().contains("Email:"));
    }

    @Test
    void missingPrintValuesBecomeDash() {
        WeighmentDcResponse dc = WeighmentDcResponse.builder()
                .scheduleId("4747482")
                .saleType("RETAIL")
                .print(ScheduleDcDocumentDto.empty())
                .lines(List.of())
                .build();
        DcPdfView view = mapper.toRetailLifting(
                new DcPrintBundle(dc, new DcPrintExtras(null, null, null, null, null)));
        assertEquals("-", view.getSlipNo());
        assertEquals("-", view.getVehicleNo());
        assertEquals("-", view.getRemark());
        assertEquals("0", view.getErrorAckCount());
    }

    private static DcPrintBundle liftingBundle() {
        WeighmentDcResponse dc = WeighmentDcResponse.builder()
                .scheduleId("4747482")
                .refId("48231")
                .saleType("RETAIL")
                .scheduledAt("2026-10-27T16:36:15+05:30")
                .birdType("BROILER")
                .scaleType("HANGING")
                .plannedQuantityKg(105.0)
                .branch(ScheduleBranchDto.builder()
                        .name("M47:INDAPUR BROILER BRANCH-MH")
                        .address("330/2A,Patil Buliding")
                        .city("Indapur")
                        .state("Maharashtra")
                        .postalCode("413106")
                        .build())
                .customer(ScheduleCustomerDto.builder()
                        .name("SFL - RETAIL - MAHARASTRA")
                        .code("234436")
                        .location("MR1:PUNE RETAIL")
                        .address("MR1:PUNE RETAIL, Gut no 281/9")
                        .city("Pune")
                        .state("Maharashtra")
                        .postalCode("411028")
                        .build())
                .farmer(farmer())
                .farm(farm())
                .supervisor(supervisor())
                .vehicle(vehicle("-", "-"))
                .weighmentStartedAt("2026-11-16T10:51:00+05:30")
                .weighmentCompletedAt("2026-11-16T10:52:00+05:30")
                .feedStock(150.0)
                .birdStockNos(0)
                .print(ScheduleDcDocumentDto.builder()
                        .slipNo("48231")
                        .regionCompany("MH-SUGUNA FOODS PRIVATE LIMITED")
                        .breedStrain("SUNBRO 205DF")
                        .hsnCode("01059400")
                        .build())
                .lines(List.of(
                        line(1, 12, 23.12, 1.93, null, "Normal"),
                        line(2, 12, 30.10, 2.51, null, "Normal"),
                        line(3, 12, 35.62, 2.97, null, "Normal")))
                .totals(WeighmentDcTotalsDto.builder()
                        .totalBirds(36)
                        .netWeightKg(88.84)
                        .averageBirdWeightKg(2.47)
                        .build())
                .build();
        return new DcPrintBundle(
                dc,
                new DcPrintExtras(
                        "testing remarks for lifting",
                        0,
                        1,
                        Timestamp.from(Instant.parse("2026-11-16T05:21:00Z")),
                        Timestamp.from(Instant.parse("2026-11-16T05:22:00Z"))));
    }

    private static DcPrintBundle deliveryBundle() {
        WeighmentDcResponse dc = WeighmentDcResponse.builder()
                .scheduleId("4747482")
                .deliveryId("211409243")
                .refId("48231")
                .saleType("RETAIL")
                .documentType(WeighmentDcResponse.TYPE_DELIVERY)
                .orderedQuantityKg(35.0)
                .customer(ScheduleCustomerDto.builder()
                        .name("SFL - RETAIL - MAHARASTRA")
                        .code("234436")
                        .build())
                .deliveryCustomer(ScheduleCustomerDto.builder()
                        .name("ROYAL CHICKEN SHOP PUNE")
                        .code("675751")
                        .address("0057,KONDHWA KHURD, PUNE")
                        .build())
                .supervisor(supervisor())
                .vehicle(vehicle("TN38AB1234", "Manoj"))
                .feedStock(0.0)
                .birdStockNos(0)
                .print(ScheduleDcDocumentDto.builder().slipNo("48231").hsnCode("01059400").build())
                .lines(List.of(line(1, 12, 32.41, 2.70, null, "Normal")))
                .totals(WeighmentDcTotalsDto.builder()
                        .totalBirds(12)
                        .netWeightKg(32.41)
                        .averageBirdWeightKg(2.70)
                        .build())
                .build();
        return new DcPrintBundle(
                dc,
                new DcPrintExtras(
                        null,
                        0,
                        1,
                        Timestamp.from(Instant.parse("2026-11-16T09:50:00Z")),
                        Timestamp.from(Instant.parse("2026-11-16T09:51:00Z"))));
    }

    private static PartyContactDto farmerBreeder() {
        PartyContactDto farmer = new PartyContactDto();
        farmer.setId("F248869");
        farmer.setName("2200");
        return farmer;
    }

    private static ScheduleSupervisorDto supervisorBreeder() {
        ScheduleSupervisorDto supervisor = new ScheduleSupervisorDto();
        supervisor.setCode("120693");
        supervisor.setName("Mr. Sanidul Islam");
        return supervisor;
    }

    private static PartyContactDto farmer() {
        PartyContactDto farmer = new PartyContactDto();
        farmer.setId("F258099");
        farmer.setName("ARAVIND RAMCHANDRA BARAVKAR");
        farmer.setMobile("9767473400");
        return farmer;
    }

    private static ScheduleFarmSummaryDto farm() {
        ScheduleFarmSummaryDto farm = new ScheduleFarmSummaryDto();
        farm.setName("AVINASH PF LONI BHAPKAR");
        return farm;
    }

    private static ScheduleSupervisorDto supervisor() {
        ScheduleSupervisorDto supervisor = new ScheduleSupervisorDto();
        supervisor.setCode("039192");
        supervisor.setName("Mr. Gorakh Anil Anil Madhale");
        return supervisor;
    }

    private static ScheduleVehicleDto vehicle(String number, String driver) {
        ScheduleVehicleDto vehicle = new ScheduleVehicleDto();
        vehicle.setNumber("-".equals(number) ? null : number);
        vehicle.setDriverName("-".equals(driver) ? null : driver);
        return vehicle;
    }

    private static WeighmentDcLineDto line(
            int seq, int birds, double net, double avg, Double diff, String category) {
        return WeighmentDcLineDto.builder()
                .sequence(seq)
                .birdsApplied(birds)
                .net(net)
                .averageBirdWeight(avg)
                .weightDifference(diff)
                .category(category)
                .build();
    }
}
