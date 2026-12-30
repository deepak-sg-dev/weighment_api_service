package com.suguna.weighment_api_service.dto.weighment.schedule;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Thymeleaf print model for a retail DC slip. Missing values are already dashed. */
@Getter
@Setter
public class DcPdfView {

    private String title = "Delivery Challan cum Live Bird Weighment Slip";
    private String regionCompany;
    private String branchName;
    private String branchAddress;
    private String branchCityLine;
    private String branchPhone;
    private String branchGstNo;
    private String traderLabel;
    private String traderGstNo;
    private String farmerLabel;
    private String scheduleErpNo;
    private String deviceDcNo;
    private String serverDcNo;
    private String placeOfSupply;
    private String traderSignName;
    private String farmerSignName;
    private String supervisorSignName;
    private String traderMobile;
    private String lameBirds;
    private String lameWeight;
    private String replacementBirds;
    private String replacementWeight;
    private String netBirds;
    private String customerName;
    private String customerCode;
    private String customerLocation;
    private String customerAddress;
    private String customerCityLine;
    private String deliveryCustomerName;
    private String deliveryCustomerCode;
    private String deliveryCustomerAddress;
    private String farmerName;
    private String farmerId;
    private String farmerMobile;
    private String farmSite;
    private String breedStrain;
    private String supervisorCode;
    private String supervisorName;
    private String scheduleNo;
    private String deliveryId;
    private String scheduledAt;
    private String scaleType;
    private String scaleNo;
    private String vehicleNo;
    private String vehicleInOut;
    private String birdType;
    private String plannedQty;
    private String orderQty;
    private String driverName;
    private String slipNo;
    private String lotNo;
    private String hsnCode;
    private String taxRate;
    private String startAt;
    private String endAt;
    private String feedStock;
    private String birdStock;
    private String totalBirds;
    private String totalWeight;
    private String netWeight;
    private String avgWeight;
    private String remark;
    private String errorAckCount;
    private String bleDisconnects;
    private String bankDetails;
    private String bankBranch;
    private String bankAccountNo;
    private String bankIfsc;
    private String registeredOfficeLine1;
    private String registeredOfficeLine2;
    private String registeredOfficeLine3;
    private String appVersion;
    private List<DcPdfLineView> lines = new ArrayList<>();

    @Getter
    @Setter
    public static class DcPdfLineView {
        private String sequence;
        private String birds;
        private String weight;
        private String averageWeight;
        private String difference;
        private String category;
    }
}
