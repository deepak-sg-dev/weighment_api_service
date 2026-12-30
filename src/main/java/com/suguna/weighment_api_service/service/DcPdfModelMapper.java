package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView;
import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView.DcPdfLineView;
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
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DcPdfModelMapper {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SLIP_DATE =
            DateTimeFormatter.ofPattern("dd-MM-yy", Locale.ENGLISH);
    private static final DateTimeFormatter SLIP_TIME =
            DateTimeFormatter.ofPattern("h.mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TRADER_TIME =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final String DASH = "-";

    private final String appVersion;

    public DcPdfModelMapper(@Value("${weighment.dc.app-version:v1.0.0}") String appVersion) {
        this.appVersion = appVersion == null || appVersion.isBlank() ? "v1.0.0" : appVersion.trim();
    }

    public DcPdfView toRetailLifting(DcPrintBundle bundle) {
        DcPdfView view = base(bundle, "KG");
        WeighmentDcResponse dc = bundle.dc();
        ScheduleBranchDto branch = dc.getBranch();
        if (branch != null) {
            view.setBranchName(dash(branch.getName()));
            view.setBranchAddress(dash(branch.getAddress()));
            view.setBranchCityLine(cityLine(branch.getCity(), branch.getState(), branch.getPostalCode()));
        }
        PartyContactDto farmer = dc.getFarmer();
        if (farmer != null) {
            view.setFarmerName(dash(farmer.getName()));
            view.setFarmerId(dash(farmer.getId()));
            view.setFarmerMobile(dash(farmer.getMobile()));
        }
        ScheduleFarmSummaryDto farm = dc.getFarm();
        view.setFarmSite(dash(farm == null ? null : farm.getName()));
        view.setPlannedQty(qty(dc.getPlannedQuantityKg()));
        view.setLines(mapLines(dc.getLines(), false));
        return view;
    }

    public DcPdfView toBreederLifting(DcPrintBundle bundle) {
        DcPdfView view = base(bundle, "Bags");
        WeighmentDcResponse dc = bundle.dc();
        ScheduleBranchDto branch = dc.getBranch();
        if (branch != null) {
            view.setBranchName(dash(branch.getName()));
            view.setBranchAddress(dash(branch.getAddress()));
            view.setBranchCityLine(cityLine(branch.getCity(), branch.getState(), branch.getPostalCode()));
            view.setBranchGstNo(dash(branch.getGstNo()));
        } else {
            view.setBranchName(DASH);
            view.setBranchAddress(DASH);
            view.setBranchCityLine(DASH);
            view.setBranchGstNo(DASH);
        }
        view.setBranchPhone(DASH);
        ScheduleCustomerDto trader = dc.getCustomer();
        view.setTraderLabel(partyLabel(trader == null ? null : trader.getCode(), trader == null ? null : trader.getName()));
        ScheduleDcDocumentDto print = dc.getPrint() == null ? ScheduleDcDocumentDto.empty() : dc.getPrint();
        view.setTraderGstNo(dash(firstNonBlank(print.getTraderGstNo(), trader == null ? null : trader.getGstNo())));
        PartyContactDto farmer = dc.getFarmer();
        view.setFarmerLabel(partyLabel(farmer == null ? null : farmer.getId(), farmer == null ? null : farmer.getName()));
        view.setFarmerName(dash(farmer == null ? null : farmer.getName()));
        view.setFarmerId(dash(farmer == null ? null : farmer.getId()));
        view.setFarmerMobile(dash(farmer == null ? null : farmer.getMobile()));
        view.setScheduleErpNo(dash(dc.getScheduleId()));
        view.setScheduledAt(traderDate(dc.getScheduledAt()));
        view.setDeviceDcNo(dash(dc.getScheduleId()));
        view.setServerDcNo(dash(firstNonBlank(dc.getRefId(), print.getSlipNo())));
        view.setStartAt(traderStartEnd(dc.getWeighmentStartedAt()));
        view.setEndAt(traderStartEnd(dc.getWeighmentCompletedAt()));
        view.setPlaceOfSupply(dash(print.getPlaceOfSupply()));
        if (print.getTaxRatePercent() == null && print.getTaxCode() != null) {
            view.setTaxRate(dash(print.getTaxCode()));
        }
        view.setFeedStock(feedStock(dc.getFeedStock(), "Bags"));
        view.setBirdStock(dc.getBirdStockNos() == null ? DASH : dc.getBirdStockNos() + " Nos");
        view.setLines(mapLines(dc.getLines(), false));
        for (DcPdfLineView line : view.getLines()) {
            if (line.getSequence() != null && line.getSequence().endsWith(".")) {
                line.setSequence(line.getSequence().substring(0, line.getSequence().length() - 1));
            }
        }
        fillCategoryTotals(view, dc);
        view.setTraderSignName(dash(trader == null ? null : trader.getName()));
        view.setFarmerSignName(view.getFarmerLabel());
        ScheduleSupervisorDto supervisor = dc.getSupervisor();
        view.setSupervisorSignName(partyLabel(
                supervisor == null ? null : supervisor.getCode(),
                supervisor == null ? null : supervisor.getName()));
        view.setTraderMobile(dash(bundle.traderMobile()));
        view.setErrorAckCount(count(bundle.extras() == null ? null : bundle.extras().errorCount()));
        view.setBleDisconnects(count(bundle.extras() == null ? null : bundle.extras().abortCount()));
        return view;
    }

    public DcPdfView toRetailDelivery(DcPrintBundle bundle) {
        DcPdfView view = base(bundle, "Bags");
        WeighmentDcResponse dc = bundle.dc();
        ScheduleCustomerDto shop = dc.getDeliveryCustomer();
        if (shop != null) {
            view.setDeliveryCustomerName(dash(shop.getName()));
            view.setDeliveryCustomerCode(dash(shop.getCode()));
            view.setDeliveryCustomerAddress(dash(firstNonBlank(shop.getAddress(), shop.getLocation())));
        }
        view.setDeliveryId(dash(dc.getDeliveryId()));
        view.setOrderQty(qty(dc.getOrderedQuantityKg()));
        view.setLines(mapLines(dc.getLines(), true));
        return view;
    }

    private DcPdfView base(DcPrintBundle bundle, String feedUnit) {
        WeighmentDcResponse dc = bundle.dc();
        DcPrintExtras extras = bundle.extras() == null
                ? new DcPrintExtras(null, null, null, null, null)
                : bundle.extras();
        DcPdfView view = new DcPdfView();
        ScheduleDcDocumentDto print = dc.getPrint() == null ? ScheduleDcDocumentDto.empty() : dc.getPrint();
        view.setRegionCompany(dash(print.getRegionCompany()));
        fillCustomer(view, dc.getCustomer());
        ScheduleSupervisorDto supervisor = dc.getSupervisor();
        view.setSupervisorCode(dash(supervisor == null ? null : supervisor.getCode()));
        view.setSupervisorName(dash(supervisor == null ? null : supervisor.getName()));
        view.setScheduleNo(dash(dc.getScheduleId()));
        view.setScheduledAt(dash(dc.getScheduledAt()));
        view.setScaleType(dash(dc.getScaleType()));
        view.setScaleNo(dash(dc.getScaleNo()));
        ScheduleVehicleDto vehicle = dc.getVehicle();
        view.setVehicleNo(dash(vehicle == null ? null : vehicle.getNumber()));
        view.setDriverName(dash(vehicle == null ? null : vehicle.getDriverName()));
        view.setVehicleInOut(vehicleInOut(extras.vehicleIn(), extras.vehicleOut()));
        view.setBirdType(dash(dc.getBirdType()));
        view.setBreedStrain(dash(print.getBreedStrain()));
        view.setSlipNo(dash(firstNonBlank(dc.getRefId(), print.getSlipNo())));
        view.setLotNo(dash(print.getLotNo()));
        view.setHsnCode(dash(print.getHsnCode()));
        view.setTaxRate(taxRate(print.getTaxRatePercent()));
        view.setStartAt(startEnd(dc.getWeighmentStartedAt()));
        view.setEndAt(startEnd(dc.getWeighmentCompletedAt()));
        view.setFeedStock(feedStock(dc.getFeedStock(), feedUnit));
        view.setBirdStock(dc.getBirdStockNos() == null ? DASH : dc.getBirdStockNos() + " Nos");
        WeighmentDcTotalsDto totals = dc.getTotals();
        view.setTotalBirds(totals == null || totals.getTotalBirds() == null
                ? DASH
                : String.valueOf(totals.getTotalBirds()));
        view.setTotalWeight(weight(totals == null ? null : totals.getNetWeightKg()));
        view.setNetWeight(kg(totals == null ? null : totals.getNetWeightKg()));
        view.setAvgWeight(kg(totals == null ? null : totals.getAverageBirdWeightKg()));
        view.setRemark(dash(extras.remarks()));
        view.setErrorAckCount(count(extras.errorCount()));
        view.setBleDisconnects(count(extras.abortCount()));
        view.setBankDetails(dash(print.getBankDetails()));
        view.setBankBranch(dash(print.getBankBranch()));
        view.setBankAccountNo(dash(print.getBankAccountNo()));
        view.setBankIfsc(dash(print.getBankIfsc()));
        fillOffice(view, print);
        view.setAppVersion(appVersion);
        return view;
    }

    private static void fillCustomer(DcPdfView view, ScheduleCustomerDto customer) {
        if (customer == null) {
            view.setCustomerName(DASH);
            view.setCustomerCode(DASH);
            view.setCustomerLocation(DASH);
            view.setCustomerAddress(DASH);
            view.setCustomerCityLine(DASH);
            return;
        }
        view.setCustomerName(dash(customer.getName()));
        view.setCustomerCode(dash(customer.getCode()));
        view.setCustomerLocation(dash(customer.getLocation()));
        view.setCustomerAddress(dash(customer.getAddress()));
        view.setCustomerCityLine(cityLine(customer.getCity(), customer.getState(), customer.getPostalCode()));
    }

    private static void fillOffice(DcPdfView view, ScheduleDcDocumentDto print) {
        ScheduleDcRegisteredOfficeDto office = print.getRegisteredOffice();
        if (office == null) {
            view.setRegisteredOfficeLine1(dash(print.getCompany()));
            view.setRegisteredOfficeLine2(DASH);
            view.setRegisteredOfficeLine3(DASH);
            return;
        }
        String name = firstNonBlank(office.getName(), print.getCompany());
        String address = officeAddressOnly(office);
        view.setRegisteredOfficeLine1(
                "Registered office:" + (name == null ? "" : name) + (address == null ? "" : "," + address));
        view.setRegisteredOfficeLine2(
                "Ph No:" + dash(office.getPhone())
                        + ",Fax No:" + dash(office.getFax())
                        + ", CIN No:" + dash(firstNonBlank(office.getCinNo(), print.getCinNo()))
                        + ",PAN:" + dash(firstNonBlank(office.getPan(), print.getPanNo())));
        view.setRegisteredOfficeLine3(
                "Email:" + dash(office.getEmail())
                        + ",Website:" + dash(office.getWebsite())
                        + ", Customer Care No: " + dash(office.getCustomerCareNo()));
    }

    private static List<DcPdfLineView> mapLines(List<WeighmentDcLineDto> lines, boolean delivery) {
        if (lines == null) {
            return List.of();
        }
        return lines.stream().map(line -> {
            DcPdfLineView row = new DcPdfLineView();
            row.setSequence(line.getSequence() == null ? DASH : line.getSequence() + ".");
            row.setBirds(line.getBirdsApplied() == null ? DASH : String.valueOf(line.getBirdsApplied()));
            row.setWeight(weight(line.getNet()));
            row.setAverageWeight(weight(line.getAverageBirdWeight()));
            if (delivery) {
                row.setDifference(line.getWeightDifference() == null ? DASH : weight(line.getWeightDifference()));
                row.setCategory(dash(line.getCategory()));
            }
            return row;
        }).toList();
    }

    static String vehicleInOut(Timestamp in, Timestamp out) {
        String left = timeOnly(in);
        String right = timeOnly(out);
        if (DASH.equals(left) && DASH.equals(right)) {
            return DASH;
        }
        return left + "/" + right;
    }

    private static void fillCategoryTotals(DcPdfView view, WeighmentDcResponse dc) {
        int lameBirds = 0;
        double lameWeight = 0D;
        int replacementBirds = 0;
        double replacementWeight = 0D;
        int lineBirds = 0;
        double lineWeight = 0D;
        if (dc.getLines() != null) {
            for (WeighmentDcLineDto line : dc.getLines()) {
                int birds = line.getBirdsApplied() == null ? 0 : line.getBirdsApplied();
                double net = line.getNet() == null ? 0D : line.getNet();
                lineBirds += birds;
                lineWeight += net;
                String category = line.getCategory() == null ? "" : line.getCategory().trim();
                if ("Lame".equalsIgnoreCase(category)) {
                    lameBirds += birds;
                    lameWeight += net;
                } else if ("Replacement".equalsIgnoreCase(category)) {
                    replacementBirds += birds;
                    replacementWeight += net;
                }
            }
        }
        WeighmentDcTotalsDto totals = dc.getTotals();
        int totalBirds = totals != null && totals.getTotalBirds() != null ? totals.getTotalBirds() : lineBirds;
        double totalWeight = totals != null && totals.getNetWeightKg() != null ? totals.getNetWeightKg() : lineWeight;
        int netBirds = Math.max(0, totalBirds - lameBirds - replacementBirds);
        double netWeight = Math.max(0D, totalWeight - lameWeight - replacementWeight);
        view.setTotalBirds(String.valueOf(totalBirds));
        view.setTotalWeight(weight(totalWeight));
        view.setLameBirds(String.valueOf(lameBirds));
        view.setLameWeight(weight(lameWeight));
        view.setReplacementBirds(String.valueOf(replacementBirds));
        view.setReplacementWeight(weight(replacementWeight));
        view.setNetBirds(String.valueOf(netBirds));
        view.setNetWeight(weight(netWeight));
        Double avg = totals == null ? null : totals.getAverageBirdWeightKg();
        if (avg == null && netBirds > 0) {
            avg = netWeight / netBirds;
        }
        view.setAvgWeight(avg == null ? DASH : String.format(Locale.ENGLISH, "%.2f", avg));
    }

    static String traderDate(String iso) {
        Instant instant = parseInstant(iso);
        if (instant == null) {
            return DASH;
        }
        return SLIP_DATE.format(instant.atZone(INDIA));
    }

    static String traderStartEnd(String iso) {
        Instant instant = parseInstant(iso);
        if (instant == null) {
            return DASH;
        }
        var zoned = instant.atZone(INDIA);
        return SLIP_DATE.format(zoned) + " (" + TRADER_TIME.format(zoned) + ")";
    }

    static String startEnd(String iso) {
        Instant instant = parseInstant(iso);
        if (instant == null) {
            return DASH;
        }
        var zoned = instant.atZone(INDIA);
        return SLIP_DATE.format(zoned) + "  (" + SLIP_TIME.format(zoned) + ")";
    }

    private static String timeOnly(Timestamp timestamp) {
        if (timestamp == null) {
            return DASH;
        }
        return SLIP_TIME.format(timestamp.toInstant().atZone(INDIA));
    }

    private static Instant parseInstant(String iso) {
        if (iso == null || iso.isBlank()) {
            return null;
        }
        try {
            return Instant.from(DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(iso.trim()));
        } catch (RuntimeException ignored) {
            try {
                return Instant.parse(iso.trim());
            } catch (RuntimeException ignoredAgain) {
                return null;
            }
        }
    }

    private static String cityLine(String city, String state, String postal) {
        String joined = joinNonBlank(", ", city, state, postal);
        return joined == null ? DASH : joined;
    }

    private static String feedStock(Double amount, String unit) {
        if (amount == null) {
            return DASH;
        }
        return trimNumber(amount) + " " + unit;
    }

    private static String qty(Double value) {
        return value == null ? DASH : trimNumber(value);
    }

    private static String kg(Double value) {
        return value == null ? DASH : weight(value) + " KG";
    }

    private static String weight(Double value) {
        return value == null ? DASH : String.format(Locale.ENGLISH, "%.2f", value);
    }

    private static String taxRate(BigDecimal value) {
        return value == null ? DASH : value.stripTrailingZeros().toPlainString();
    }

    private static String count(Integer value) {
        return value == null ? "0" : String.valueOf(value);
    }

    private static String trimNumber(Double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static String partyLabel(String code, String name) {
        String left = code == null || code.isBlank() ? null : code.trim();
        String right = name == null || name.isBlank() ? null : name.trim();
        if (left == null && right == null) {
            return DASH;
        }
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return left + "-" + right;
    }

    private static String officeAddressOnly(ScheduleDcRegisteredOfficeDto office) {
        String address = firstNonBlank(office.getAddress());
        if (address != null) {
            return address;
        }
        String text = office.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        int phoneAt = text.toLowerCase(Locale.ROOT).indexOf("ph no:");
        String head = phoneAt < 0 ? text : text.substring(0, phoneAt);
        head = head.replaceFirst("(?i)Registered office:\\s*", "").trim();
        int comma = head.indexOf(',');
        if (comma >= 0 && comma + 1 < head.length()) {
            return head.substring(comma + 1).trim();
        }
        return head.isBlank() ? null : head;
    }

    private static String dash(String value) {
        return value == null || value.isBlank() ? DASH : value.trim();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String joinNonBlank(String separator, String... values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(separator);
            }
            out.append(value.trim());
        }
        return out.length() == 0 ? null : out.toString();
    }
}
