package com.suguna.weighment_api_service.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView;
import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView.DcPdfLineView;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

class DcPdfTemplateRenderTest {

    @Test
    void retailTemplatesRenderSlipNoAndPdfBytes() {
        TemplateEngine engine = engine();
        HtmlToPdfRenderer renderer = new HtmlToPdfRenderer();

        String liftingHtml = engine.process("dc/retail-lifting-dc", context(liftingView()));
        assertTrue(liftingHtml.contains("Customer Details"));
        assertTrue(liftingHtml.contains("Slip No"));
        assertTrue(liftingHtml.contains("48231"));
        assertTrue(liftingHtml.contains("Farmer"));
        byte[] liftingPdf = renderer.render(liftingHtml);
        assertTrue(liftingPdf.length > 100);
        assertTrue(new String(liftingPdf, 0, 4, StandardCharsets.ISO_8859_1).startsWith("%PDF"));

        String deliveryHtml = engine.process("dc/retail-delivery-dc", context(deliveryView()));
        assertTrue(deliveryHtml.contains("Delivery Customer Details"));
        assertTrue(deliveryHtml.contains("Delivery ID"));
        assertTrue(deliveryHtml.contains("Category"));
        assertTrue(deliveryHtml.contains("48231"));
        byte[] deliveryPdf = renderer.render(deliveryHtml);
        assertTrue(new String(deliveryPdf, 0, 4, StandardCharsets.ISO_8859_1).startsWith("%PDF"));

        String breederHtml = engine.process("dc/breeder-cull-lifting-dc", context(breederView()));
        assertTrue(breederHtml.contains("Trader :"));
        assertTrue(breederHtml.contains("Server DC No."));
        assertTrue(breederHtml.contains("345942"));
        assertTrue(breederHtml.contains("Lame Bird Weighments"));
        assertTrue(breederHtml.contains("class=\"nob\""));
        assertTrue(breederHtml.indexOf("Trader") < breederHtml.indexOf("Registered office"));
        byte[] breederPdf = renderer.render(breederHtml);
        assertTrue(new String(breederPdf, 0, 4, StandardCharsets.ISO_8859_1).startsWith("%PDF"));
    }

    private static Context context(DcPdfView view) {
        Context context = new Context(Locale.ENGLISH);
        context.setVariable("dc", view);
        return context;
    }

    private static TemplateEngine engine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private static DcPdfView liftingView() {
        DcPdfView view = baseView();
        view.setBranchName("M47:INDAPUR BROILER BRANCH-MH");
        view.setFarmerName("ARAVIND RAMCHANDRA BARAVKAR");
        view.setFarmerId("F258099");
        view.setFarmSite("AVINASH PF LONI BHAPKAR");
        view.setPlannedQty("105");
        DcPdfLineView line = new DcPdfLineView();
        line.setSequence("1.");
        line.setBirds("12");
        line.setWeight("23.12");
        line.setAverageWeight("1.93");
        view.setLines(List.of(line));
        return view;
    }

    private static DcPdfView deliveryView() {
        DcPdfView view = baseView();
        view.setDeliveryId("211409243");
        view.setDeliveryCustomerName("ROYAL CHICKEN SHOP PUNE");
        view.setDeliveryCustomerCode("675751");
        view.setDeliveryCustomerAddress("0057,KONDHWA KHURD, PUNE");
        view.setOrderQty("35");
        DcPdfLineView line = new DcPdfLineView();
        line.setSequence("1.");
        line.setBirds("12");
        line.setWeight("32.41");
        line.setAverageWeight("2.70");
        line.setDifference("-");
        line.setCategory("Normal");
        view.setLines(List.of(line));
        return view;
    }

    private static DcPdfView breederView() {
        DcPdfView view = baseView();
        view.setBranchName("Z09:PATHSALA-BR-AS");
        view.setBranchAddress("Pathsala, Barpeta");
        view.setBranchCityLine("Assam");
        view.setBranchPhone("-");
        view.setBranchGstNo("-");
        view.setTraderLabel("523597-PRASANTAKALITA");
        view.setTraderGstNo("-");
        view.setFarmerLabel("F248869-2200");
        view.setSupervisorName("Mr. Sanidul Islam");
        view.setBreedStrain("SUNBRO 205DF");
        view.setScheduleErpNo("381035");
        view.setScheduledAt("06-11-26");
        view.setDeviceDcNo("381035");
        view.setServerDcNo("345942");
        view.setScaleNo("HS-211127");
        view.setVehicleNo("AS14AC5458");
        view.setDriverName("SAHANUR");
        view.setStartAt("06-11-26 (02:47)");
        view.setEndAt("06-11-26 (05:33)");
        view.setPlaceOfSupply("-");
        view.setFeedStock("0 Bags");
        view.setBirdStock("426 Nos");
        view.setLameBirds("155");
        view.setLameWeight("130.80");
        view.setReplacementBirds("0");
        view.setReplacementWeight("0.00");
        view.setNetBirds("1335");
        view.setNetWeight("1550.30");
        view.setAvgWeight("1.16");
        view.setTraderMobile("7086248340");
        view.setFarmerSignName("F248869-2200");
        view.setSupervisorSignName("120693-Mr. Sanidul Islam");
        DcPdfLineView line = new DcPdfLineView();
        line.setSequence("1");
        line.setBirds("20");
        line.setWeight("22.05");
        view.setLines(List.of(line));
        return view;
    }

    private static DcPdfView baseView() {
        DcPdfView view = new DcPdfView();
        view.setRegionCompany("MH-SUGUNA FOODS PRIVATE LIMITED");
        view.setCustomerName("SFL - RETAIL - MAHARASTRA");
        view.setCustomerCode("234436");
        view.setCustomerLocation("MR1:PUNE RETAIL");
        view.setCustomerAddress("Pune");
        view.setCustomerCityLine("Pune, Maharashtra, 411028");
        view.setSupervisorCode("039192");
        view.setSupervisorName("Mr. Gorakh Anil Anil Madhale");
        view.setScheduleNo("4747482");
        view.setScheduledAt("2026-10-27T16:36:15+05:30");
        view.setScaleType("HANGING");
        view.setScaleNo("-");
        view.setVehicleNo("-");
        view.setVehicleInOut("10.51 AM/10.52 AM");
        view.setBirdType("BROILER");
        view.setDriverName("-");
        view.setSlipNo("48231");
        view.setLotNo("-");
        view.setHsnCode("01059400");
        view.setTaxRate("-");
        view.setStartAt("16-11-26  (10.51 AM)");
        view.setEndAt("16-11-26  (10.52 AM)");
        view.setFeedStock("150 KG");
        view.setBirdStock("0 Nos");
        view.setTotalBirds("12");
        view.setTotalWeight("23.12");
        view.setNetWeight("23.12 KG");
        view.setAvgWeight("1.93 KG");
        view.setRemark("-");
        view.setErrorAckCount("0");
        view.setBleDisconnects("1");
        view.setBankDetails("-");
        view.setBankBranch("-");
        view.setBankAccountNo("-");
        view.setBankIfsc("-");
        view.setRegisteredOfficeLine1("Registered office:SUGUNA FOODS PRIVATE LIMITED");
        view.setRegisteredOfficeLine2("Ph No:+91 422 4073000");
        view.setRegisteredOfficeLine3("Email:corporate@sugunafoods.com");
        view.setAppVersion("v1.0.0");
        view.setBreedStrain("SUNBRO 205DF");
        view.setFarmerMobile("9767473400");
        view.setBranchAddress("Indapur");
        view.setBranchCityLine("Indapur, Maharashtra, 413106");
        return view;
    }
}
