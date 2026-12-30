package com.suguna.weighment_api_service.admin.services;

import com.suguna.weighment_api_service.admin.dtos.requests.UpdateBranchConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateCompanyConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRegionConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.BranchConfigurationResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.CompanyConfigurationResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RegionConfigurationResponseDTO;
import com.suguna.weighment_api_service.admin.entities.AdminConfigEntity;
import com.suguna.weighment_api_service.offline.entity.OfflineAdminConfig;
import java.util.Map;
import java.util.function.Function;

/** Maps split workflow flags on {@code SUG_MAI_ADMIN_CFG} to admin configuration DTOs. */
public final class AdminConfigWorkflowSupport {

    public static final String DEFAULT_APPLICATION = "BRO-WEIGHMENT";
    public static final String BREEDER_APPLICATION = "BRD-WEIGHMENT";

    private AdminConfigWorkflowSupport() {}

    public static String resolveApplication(String application) {
        if (application == null || application.isBlank()) {
            return DEFAULT_APPLICATION;
        }
        String value = application.trim().toUpperCase();
        if (DEFAULT_APPLICATION.equals(value) || BREEDER_APPLICATION.equals(value)) {
            return value;
        }
        throw new RuntimeException("Unsupported application: " + application);
    }

    public static void copyToCompany(CompanyConfigurationResponseDTO dto, AdminConfigEntity cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void copyToCompany(CompanyConfigurationResponseDTO dto, OfflineAdminConfig cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void copyToRegion(RegionConfigurationResponseDTO dto, AdminConfigEntity cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void copyToRegion(RegionConfigurationResponseDTO dto, OfflineAdminConfig cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void copyToBranch(BranchConfigurationResponseDTO dto, AdminConfigEntity cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void copyToBranch(BranchConfigurationResponseDTO dto, OfflineAdminConfig cfg) {
        if (dto == null || cfg == null) {
            return;
        }
        dto.setFarmerOtpEnabled(toBoolean(cfg.getFarmerOtp()));
        dto.setTraderOtpEnabled(toBoolean(cfg.getTraderOtp()));
        dto.setCustomerOtpEnabled(toBoolean(cfg.getCustOtp()));
        dto.setGeolocationCaptureRequired(toBoolean(cfg.getGeoCapture()));
        dto.setVehiclePhotoRequired(toBoolean(cfg.getVehPhoto()));
        dto.setFarmPhotoRequired(toBoolean(cfg.getFarmPhoto()));
        dto.setShopPhotoRequired(toBoolean(cfg.getShopPhoto()));
        dto.setFarmerSignatureRequired(toBoolean(cfg.getFarmerSign()));
        dto.setLiftingSupervisorSignatureRequired(toBoolean(cfg.getLiftSupSign()));
        dto.setTraderSignatureRequired(toBoolean(cfg.getTraderSign()));
        dto.setCustomerSignatureRequired(toBoolean(cfg.getCustSign()));
        dto.setDeliverySupervisorSignatureRequired(toBoolean(cfg.getDlvSupSign()));
        dto.setFarmStockCaptureRequired(toBoolean(cfg.getFarmStock()));
        dto.setShopStockCaptureRequired(toBoolean(cfg.getShopStock()));
        dto.setToleranceCaptureRequired(toBoolean(cfg.getTolCapture()));
    }

    public static void applyCompany(AdminConfigEntity cfg, UpdateCompanyConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void applyCompany(OfflineAdminConfig cfg, UpdateCompanyConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void applyRegion(AdminConfigEntity cfg, UpdateRegionConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void applyRegion(OfflineAdminConfig cfg, UpdateRegionConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void applyBranch(AdminConfigEntity cfg, UpdateBranchConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void applyBranch(OfflineAdminConfig cfg, UpdateBranchConfigurationRequestDTO request) {
        apply(
                cfg,
                request.getFarmerOtpEnabled(),
                request.getTraderOtpEnabled(),
                request.getCustomerOtpEnabled(),
                request.getGeolocationCaptureRequired(),
                request.getVehiclePhotoRequired(),
                request.getFarmPhotoRequired(),
                request.getShopPhotoRequired(),
                request.getFarmerSignatureRequired(),
                request.getLiftingSupervisorSignatureRequired(),
                request.getTraderSignatureRequired(),
                request.getCustomerSignatureRequired(),
                request.getDeliverySupervisorSignatureRequired(),
                request.getFarmStockCaptureRequired(),
                request.getShopStockCaptureRequired(),
                request.getToleranceCaptureRequired());
    }

    public static void resolveEffective(
            Map<String, Object> effective,
            Map<String, String> sources,
            AdminConfigEntity branchCfg,
            AdminConfigEntity regionCfg,
            AdminConfigEntity companyCfg,
            BoolResolver<AdminConfigEntity> resolver) {
        resolver.resolve("farmerOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getFarmerOtp, false);
        resolver.resolve("traderOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getTraderOtp, false);
        resolver.resolve("customerOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getCustOtp, false);
        resolver.resolve("geolocationCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getGeoCapture, false);
        resolver.resolve("vehiclePhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getVehPhoto, false);
        resolver.resolve("farmPhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getFarmPhoto, false);
        resolver.resolve("shopPhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getShopPhoto, false);
        resolver.resolve("farmerSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getFarmerSign, false);
        resolver.resolve("liftingSupervisorSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getLiftSupSign, false);
        resolver.resolve("traderSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getTraderSign, false);
        resolver.resolve("customerSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getCustSign, false);
        resolver.resolve("deliverySupervisorSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getDlvSupSign, false);
        resolver.resolve("farmStockCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getFarmStock, false);
        resolver.resolve("shopStockCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getShopStock, false);
        resolver.resolve("toleranceCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                AdminConfigEntity::getTolCapture, false);
    }

    public static void resolveEffectiveOffline(
            Map<String, Object> effective,
            Map<String, String> sources,
            OfflineAdminConfig branchCfg,
            OfflineAdminConfig regionCfg,
            OfflineAdminConfig companyCfg,
            BoolResolver<OfflineAdminConfig> resolver) {
        resolver.resolve("farmerOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getFarmerOtp, false);
        resolver.resolve("traderOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getTraderOtp, false);
        resolver.resolve("customerOtpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getCustOtp, false);
        resolver.resolve("geolocationCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getGeoCapture, false);
        resolver.resolve("vehiclePhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getVehPhoto, false);
        resolver.resolve("farmPhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getFarmPhoto, false);
        resolver.resolve("shopPhotoRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getShopPhoto, false);
        resolver.resolve("farmerSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getFarmerSign, false);
        resolver.resolve("liftingSupervisorSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getLiftSupSign, false);
        resolver.resolve("traderSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getTraderSign, false);
        resolver.resolve("customerSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getCustSign, false);
        resolver.resolve("deliverySupervisorSignatureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getDlvSupSign, false);
        resolver.resolve("farmStockCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getFarmStock, false);
        resolver.resolve("shopStockCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getShopStock, false);
        resolver.resolve("toleranceCaptureRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getTolCapture, false);
    }

    private static void apply(
            AdminConfigEntity cfg,
            Boolean farmerOtpEnabled,
            Boolean traderOtpEnabled,
            Boolean customerOtpEnabled,
            Boolean geolocationCaptureRequired,
            Boolean vehiclePhotoRequired,
            Boolean farmPhotoRequired,
            Boolean shopPhotoRequired,
            Boolean farmerSignatureRequired,
            Boolean liftingSupervisorSignatureRequired,
            Boolean traderSignatureRequired,
            Boolean customerSignatureRequired,
            Boolean deliverySupervisorSignatureRequired,
            Boolean farmStockCaptureRequired,
            Boolean shopStockCaptureRequired,
            Boolean toleranceCaptureRequired) {
        if (farmerOtpEnabled != null) cfg.setFarmerOtp(toFlag(farmerOtpEnabled));
        if (traderOtpEnabled != null) cfg.setTraderOtp(toFlag(traderOtpEnabled));
        if (customerOtpEnabled != null) cfg.setCustOtp(toFlag(customerOtpEnabled));
        if (geolocationCaptureRequired != null) cfg.setGeoCapture(toFlag(geolocationCaptureRequired));
        if (vehiclePhotoRequired != null) cfg.setVehPhoto(toFlag(vehiclePhotoRequired));
        if (farmPhotoRequired != null) cfg.setFarmPhoto(toFlag(farmPhotoRequired));
        if (shopPhotoRequired != null) cfg.setShopPhoto(toFlag(shopPhotoRequired));
        if (farmerSignatureRequired != null) cfg.setFarmerSign(toFlag(farmerSignatureRequired));
        if (liftingSupervisorSignatureRequired != null) cfg.setLiftSupSign(toFlag(liftingSupervisorSignatureRequired));
        if (traderSignatureRequired != null) cfg.setTraderSign(toFlag(traderSignatureRequired));
        if (customerSignatureRequired != null) cfg.setCustSign(toFlag(customerSignatureRequired));
        if (deliverySupervisorSignatureRequired != null) cfg.setDlvSupSign(toFlag(deliverySupervisorSignatureRequired));
        if (farmStockCaptureRequired != null) cfg.setFarmStock(toFlag(farmStockCaptureRequired));
        if (shopStockCaptureRequired != null) cfg.setShopStock(toFlag(shopStockCaptureRequired));
        if (toleranceCaptureRequired != null) cfg.setTolCapture(toFlag(toleranceCaptureRequired));
    }

    private static void apply(
            OfflineAdminConfig cfg,
            Boolean farmerOtpEnabled,
            Boolean traderOtpEnabled,
            Boolean customerOtpEnabled,
            Boolean geolocationCaptureRequired,
            Boolean vehiclePhotoRequired,
            Boolean farmPhotoRequired,
            Boolean shopPhotoRequired,
            Boolean farmerSignatureRequired,
            Boolean liftingSupervisorSignatureRequired,
            Boolean traderSignatureRequired,
            Boolean customerSignatureRequired,
            Boolean deliverySupervisorSignatureRequired,
            Boolean farmStockCaptureRequired,
            Boolean shopStockCaptureRequired,
            Boolean toleranceCaptureRequired) {
        if (farmerOtpEnabled != null) cfg.setFarmerOtp(toFlag(farmerOtpEnabled));
        if (traderOtpEnabled != null) cfg.setTraderOtp(toFlag(traderOtpEnabled));
        if (customerOtpEnabled != null) cfg.setCustOtp(toFlag(customerOtpEnabled));
        if (geolocationCaptureRequired != null) cfg.setGeoCapture(toFlag(geolocationCaptureRequired));
        if (vehiclePhotoRequired != null) cfg.setVehPhoto(toFlag(vehiclePhotoRequired));
        if (farmPhotoRequired != null) cfg.setFarmPhoto(toFlag(farmPhotoRequired));
        if (shopPhotoRequired != null) cfg.setShopPhoto(toFlag(shopPhotoRequired));
        if (farmerSignatureRequired != null) cfg.setFarmerSign(toFlag(farmerSignatureRequired));
        if (liftingSupervisorSignatureRequired != null) cfg.setLiftSupSign(toFlag(liftingSupervisorSignatureRequired));
        if (traderSignatureRequired != null) cfg.setTraderSign(toFlag(traderSignatureRequired));
        if (customerSignatureRequired != null) cfg.setCustSign(toFlag(customerSignatureRequired));
        if (deliverySupervisorSignatureRequired != null) cfg.setDlvSupSign(toFlag(deliverySupervisorSignatureRequired));
        if (farmStockCaptureRequired != null) cfg.setFarmStock(toFlag(farmStockCaptureRequired));
        if (shopStockCaptureRequired != null) cfg.setShopStock(toFlag(shopStockCaptureRequired));
        if (toleranceCaptureRequired != null) cfg.setTolCapture(toFlag(toleranceCaptureRequired));
    }

    private static Boolean toBoolean(String flag) {
        if (flag == null) {
            return null;
        }
        return "Y".equalsIgnoreCase(flag.trim());
    }

    private static String toFlag(Boolean value) {
        return Boolean.TRUE.equals(value) ? "Y" : "N";
    }

    @FunctionalInterface
    public interface BoolResolver<T> {
        void resolve(
                String key,
                Map<String, Object> effective,
                Map<String, String> sources,
                T branchCfg,
                T regionCfg,
                T companyCfg,
                Function<T, String> getter,
                Boolean defaultValue);
    }
}
