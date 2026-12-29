package com.suguna.weighment_api_service.offline.services;

import com.suguna.weighment_api_service.admin.dtos.requests.UpdateBranchConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateCompanyConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRegionConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.*;
import com.suguna.weighment_api_service.admin.services.AdminConfigWorkflowSupport;
import com.suguna.weighment_api_service.admin.services.ConfigurationService;
import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.OfflineAdminConfig;
import com.suguna.weighment_api_service.offline.entity.OfflineOrganization;
import com.suguna.weighment_api_service.offline.repository.OfflineAdminConfigRepository;
import com.suguna.weighment_api_service.offline.repository.OfflineOrganizationRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("offlineConfigurationService")
@ConditionalOnOfflineEnabled
public class OfflineConfigurationServiceImpl implements ConfigurationService {

    private static final String APPLICATION = "BRO-WEIGHMENT";
    private static final String DIVISION = "Broiler";
    private static final String ACTIVE_FLAG = "Y";

    @Autowired
    private OfflineOrganizationRepository repository;

    @Autowired
    private OfflineAdminConfigRepository adminConfigRepository;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // =========================================================================
    // 1. COMPANY CONFIGURATION
    // =========================================================================

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public CompanyConfigurationResponseDTO getCompanyConfiguration(String application) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        CompanyConfigurationResponseDTO dto = new CompanyConfigurationResponseDTO();

        dto.setCompanyShortName("SFPL");
        dto.setCompanyName("Suguna Foods Private Limited");
        dto.setAddress("");
        dto.setPanNo("");
        dto.setPassword("");
        dto.setCompanyMobile("");
        dto.setCompanyEmail("");
        dto.setCompanyImeiId1("");
        dto.setCompanyImeiId2("");
        dto.setCompanyImeiId3("");
        dto.setWebsite("");
        dto.setCustomerCareNo("");
        dto.setCinNumber("");
        dto.setGstin("");
        dto.setHsnCode("01059400");
        dto.setTaxRate(0);
        dto.setBankName("");
        dto.setBankBranch("");
        dto.setBankAccountNo("");
        dto.setBankIfsc("");
        dto.setEffectiveDate("");
        dto.setAutoSiteCode("N");

        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndRegionIdIsNullAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, ACTIVE_FLAG)
                .orElse(null);

        if (cfg != null) {
            dto.setOperatingStyle(cfg.getOperatingStyle());
            dto.setDefaultUnit(cfg.getDefaultUnit());
            dto.setAllowLameBirds(toBoolean(cfg.getAllowLameBirds()));
            dto.setAllowManualWeighment(toBoolean(cfg.getAllowManualWeighment()));
            dto.setLockAvgWeight(toBoolean(cfg.getLockAvgWeight()));
            dto.setScaleIntegrationEnabled(toBoolean(cfg.getScaleIntegrationEnabled()));
            dto.setScaleConnectionType(cfg.getScaleConnectionType());
            dto.setScaleProtocol(cfg.getScaleProtocol());
            dto.setAutoCaptureStableWeight(toBoolean(cfg.getAutoCaptureStableWeight()));
            dto.setMinWeightThreshold(cfg.getMinWeightThreshold());
            dto.setWeightToleranceType(cfg.getWeightToleranceType());
            dto.setWeightToleranceLimit(cfg.getWeightToleranceLimit());
            dto.setBirdCountTolerance(cfg.getBirdCountTolerance());
            dto.setCrateTareTolerance(cfg.getCrateTareTolerance());
            dto.setEnforceToleranceApproval(toBoolean(cfg.getEnforceToleranceApproval()));
            dto.setDcSigningRequired(toBoolean(cfg.getDcSigningRequired()));
            dto.setOtpEnabled(toBoolean(cfg.getOtpEnabled()));
            AdminConfigWorkflowSupport.copyToCompany(dto, cfg);
            dto.setDcPrintingStyle(cfg.getDcPrintingStyle());
            dto.setGpsMandatory(toBoolean(cfg.getGpsMandatory()));
            dto.setGpsVarianceLimit(cfg.getGpsVarianceLimit());
            dto.setManualScheduling(toBoolean(cfg.getManualScheduling()));
            dto.setScheduleLimitingHours(cfg.getScheduleLimitingHours());
            dto.setRemarks(cfg.getRemarks());
        } else {
            dto.setOperatingStyle("NORMAL");
            dto.setDefaultUnit("WEIGHT");
        }

        return dto;
    }

    @Override
    public CompanyConfigurationOptionsResponseDTO getCompanyConfigurationOptions() {
        CompanyConfigurationOptionsResponseDTO dto = new CompanyConfigurationOptionsResponseDTO();
        dto.setOperatingStyles(List.of("NORMAL", "TARE_WEIGHMENT", "FARM_WEIGHT"));
        dto.setDefaultUnits(List.of("WEIGHT"));
        dto.setDcPrintingStyles(List.of("REGULAR_32_COL_FORMAT_2"));
        return dto;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateCompanyConfiguration(String application, UpdateCompanyConfigurationRequestDTO request) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndRegionIdIsNullAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, ACTIVE_FLAG)
                .orElseGet(() -> createNewConfigEntity(app, null, null, request.getUpdatedBy()));

        applyCommonUpdates(
                cfg,
                request.getOperatingStyle(),
                request.getDefaultUnit(),
                request.getAllowLameBirds(),
                request.getAllowManualWeighment(),
                request.getLockAvgWeight(),
                request.getScaleIntegrationEnabled(),
                request.getScaleConnectionType(),
                request.getScaleProtocol(),
                request.getAutoCaptureStableWeight(),
                request.getMinWeightThreshold(),
                request.getWeightToleranceType(),
                request.getWeightToleranceLimit(),
                request.getBirdCountTolerance(),
                request.getCrateTareTolerance(),
                request.getEnforceToleranceApproval(),
                request.getDcSigningRequired(),
                request.getOtpEnabled(),
                request.getDcPrintingStyle(),
                request.getNxinfoPassword(),
                request.getSalesHeadPwd(),
                request.getGpsMandatory(),
                request.getGpsVarianceLimit(),
                request.getManualScheduling(),
                request.getScheduleLimitingHours(),
                request.getRemarks(),
                request.getUpdatedBy()
        );
        AdminConfigWorkflowSupport.applyCompany(cfg, request);

        adminConfigRepository.save(cfg);

        UpdateResponseDTO dto = new UpdateResponseDTO();
        dto.setUpdated(true);
        return dto;
    }

    // =========================================================================
    // 2. REGION CONFIGURATION
    // =========================================================================

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<RegionConfigurationResponseDTO> getRegions(String application) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        List<OfflineOrganization> branches = repository.findByDivisionNameIgnoreCaseAndRegionIdIsNotNull(DIVISION);

        Map<Long, List<OfflineOrganization>> groupedByRegion = branches.stream()
                .filter(b -> b.getDisableDate() == null)
                .collect(Collectors.groupingBy(OfflineOrganization::getRegionId));

        return groupedByRegion.entrySet().stream()
                .map(entry -> {
                    Long regionId = entry.getKey();
                    List<OfflineOrganization> regionBranches = entry.getValue();
                    OfflineOrganization sample = regionBranches.get(0);
                    OfflineAdminConfig cfg = adminConfigRepository
                            .findFirstByApplicationAndRegionIdAndBranchIdIsNullAndActiveOrderByIdDesc(
                                    app, regionId, ACTIVE_FLAG)
                            .orElse(null);

                    return mapRegionDto(sample, (long) regionBranches.size(), cfg);
                })
                .sorted(Comparator.comparing(RegionConfigurationResponseDTO::getRegionName,
                        Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
    }

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public RegionConfigurationResponseDTO getRegionConfiguration(String application, Long regionId) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        List<OfflineOrganization> regionBranches = repository.findByDivisionNameIgnoreCaseAndRegionId(DIVISION, regionId);
        if (regionBranches.isEmpty()) {
            throw new RuntimeException("Region not found: " + regionId);
        }

        long activeBranchCount = regionBranches.stream()
                .filter(b -> b.getDisableDate() == null)
                .count();

        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndRegionIdAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, regionId, ACTIVE_FLAG)
                .orElse(null);

        return mapRegionDto(regionBranches.get(0), activeBranchCount, cfg);
    }
    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateRegionConfiguration(
            String application, Long regionId, UpdateRegionConfigurationRequestDTO request) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        List<OfflineOrganization> regionBranches = repository.findByDivisionNameIgnoreCaseAndRegionId(DIVISION, regionId);
        if (regionBranches.isEmpty()) {
            throw new RuntimeException("Region not found: " + regionId);
        }

        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndRegionIdAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, regionId, ACTIVE_FLAG)
                .orElseGet(() -> createNewConfigEntity(app, regionId, null, request.getUpdatedBy()));

        applyCommonUpdates(
                cfg,
                request.getOperatingStyle(),
                request.getDefaultUnit(),
                request.getAllowLameBirds(),
                request.getAllowManualWeighment(),
                request.getLockAvgWeight(),
                request.getScaleIntegrationEnabled(),
                request.getScaleConnectionType(),
                request.getScaleProtocol(),
                request.getAutoCaptureStableWeight(),
                request.getMinWeightThreshold(),
                request.getWeightToleranceType(),
                request.getWeightToleranceLimit(),
                request.getBirdCountTolerance(),
                request.getCrateTareTolerance(),
                request.getEnforceToleranceApproval(),
                request.getDcSigningRequired(),
                request.getOtpEnabled(),
                request.getDcPrintingStyle(),
                request.getNxinfoPassword(),
                request.getSalesHeadPwd(),
                request.getGpsMandatory(),
                request.getGpsVarianceLimit(),
                request.getManualScheduling(),
                request.getScheduleLimitingHours(),
                request.getRemarks(),
                request.getUpdatedBy()
        );
        AdminConfigWorkflowSupport.applyRegion(cfg, request);

        adminConfigRepository.save(cfg);

        UpdateResponseDTO dto = new UpdateResponseDTO();
        dto.setUpdated(true);
        return dto;
    }

    // =========================================================================
    // 3. BRANCH CONFIGURATION
    // =========================================================================

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public BranchConfigurationResponseDTO getBranchConfiguration(String application, Long branchId) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        OfflineOrganization branch = repository.findByBranchId(branchId)
                .orElseThrow(() -> new RuntimeException("Branch not found"));

        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndBranchIdAndActiveOrderByIdDesc(
                        app, branchId, ACTIVE_FLAG)
                .orElse(null);

        BranchConfigurationResponseDTO dto = new BranchConfigurationResponseDTO();
        dto.setBranchId(branch.getBranchId());
        dto.setBranchCode(branch.getBranchCode());
        dto.setBranchName(branch.getBranchName());
        dto.setBranchShortName(branch.getBranchShortName());
        dto.setRegionId(branch.getRegionId());
        dto.setRegionName(branch.getRegion());
        dto.setZoneName(branch.getZoneName());
        dto.setAddress(branch.getLocationName());

        dto.setManagerMobile("");
        dto.setDeviceIdentifiers(List.of());
        dto.setUserCategory("VIEW_USER");
        dto.setGstin("");
        dto.setGstinDate(null);
        dto.setNormalBirdExcessAllowedPercent(0);
        dto.setWeakBirdExcessAllowedPercent(0);
        dto.setBankName("");
        dto.setBankBranch("");
        dto.setBankAccountMasked("");
        dto.setBankIfsc("");

        if (cfg != null) {
            dto.setManualScheduleAllowed(toBoolean(cfg.getManualScheduling()));
            dto.setLameBirdsEnabled(toBoolean(cfg.getAllowLameBirds()));
            dto.setOperatingStyle(cfg.getOperatingStyle());
            dto.setDefaultUnit(cfg.getDefaultUnit());
            dto.setScheduleWeightLimitEnabled(cfg.getScheduleLimitingHours() != null && cfg.getScheduleLimitingHours() > 0);
            dto.setLimitingHours(cfg.getScheduleLimitingHours() != null ? cfg.getScheduleLimitingHours() : 0);

            dto.setAllowManualWeighment(toBoolean(cfg.getAllowManualWeighment()));
            dto.setLockAvgWeight(toBoolean(cfg.getLockAvgWeight()));
            dto.setScaleIntegrationEnabled(toBoolean(cfg.getScaleIntegrationEnabled()));
            dto.setScaleConnectionType(cfg.getScaleConnectionType());
            dto.setScaleProtocol(cfg.getScaleProtocol());
            dto.setAutoCaptureStableWeight(toBoolean(cfg.getAutoCaptureStableWeight()));
            dto.setMinWeightThreshold(cfg.getMinWeightThreshold());
            dto.setWeightToleranceType(cfg.getWeightToleranceType());
            dto.setWeightToleranceLimit(cfg.getWeightToleranceLimit());
            dto.setBirdCountTolerance(cfg.getBirdCountTolerance());
            dto.setCrateTareTolerance(cfg.getCrateTareTolerance());
            dto.setEnforceToleranceApproval(toBoolean(cfg.getEnforceToleranceApproval()));
            dto.setDcSigningRequired(toBoolean(cfg.getDcSigningRequired()));
            dto.setOtpEnabled(toBoolean(cfg.getOtpEnabled()));
            AdminConfigWorkflowSupport.copyToBranch(dto, cfg);
            dto.setDcPrintingStyle(cfg.getDcPrintingStyle());
            dto.setGpsMandatory(toBoolean(cfg.getGpsMandatory()));
            dto.setGpsVarianceLimit(cfg.getGpsVarianceLimit());
            dto.setRemarks(cfg.getRemarks());
        } else {
            dto.setManualScheduleAllowed(false);
            dto.setLameBirdsEnabled(false);
            dto.setOperatingStyle("NORMAL");
            dto.setDefaultUnit("WEIGHT");
            dto.setScheduleWeightLimitEnabled(false);
            dto.setLimitingHours(0);
        }

        return dto;
    }

    @Override
    @Transactional("offlineTransactionManager")
    public UpdateResponseDTO updateBranchConfiguration(
            String application, Long branchId, UpdateBranchConfigurationRequestDTO request) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        OfflineOrganization branch = repository.findByBranchId(branchId)
                .orElseThrow(() -> new RuntimeException("Branch not found"));

        OfflineAdminConfig cfg = adminConfigRepository
                .findFirstByApplicationAndBranchIdAndActiveOrderByIdDesc(
                        app, branchId, ACTIVE_FLAG)
                .orElseGet(() -> createNewConfigEntity(app, branch.getRegionId(), branchId, request.getUpdatedBy()));

        if (cfg.getRegionId() == null && branch.getRegionId() != null) {
            cfg.setRegionId(branch.getRegionId());
        }

        applyCommonUpdates(
                cfg,
                request.getOperatingStyle(),
                request.getDefaultUnit(),
                request.getLameBirdsEnabled(),
                request.getAllowManualWeighment(),
                request.getLockAvgWeight(),
                request.getScaleIntegrationEnabled(),
                request.getScaleConnectionType(),
                request.getScaleProtocol(),
                request.getAutoCaptureStableWeight(),
                request.getMinWeightThreshold(),
                request.getWeightToleranceType(),
                request.getWeightToleranceLimit(),
                request.getBirdCountTolerance(),
                request.getCrateTareTolerance(),
                request.getEnforceToleranceApproval(),
                request.getDcSigningRequired(),
                request.getOtpEnabled(),
                request.getDcPrintingStyle(),
                request.getNxinfoPassword(),
                request.getSalesHeadPwd(),
                request.getGpsMandatory(),
                request.getGpsVarianceLimit(),
                request.getManualScheduleAllowed(),
                request.getLimitingHours(),
                request.getRemarks(),
                request.getUpdatedBy()
        );
        AdminConfigWorkflowSupport.applyBranch(cfg, request);

        adminConfigRepository.save(cfg);

        UpdateResponseDTO dto = new UpdateResponseDTO();
        dto.setUpdated(true);
        return dto;
    }

    @Override
    public BranchConfigurationOptionsResponseDTO getBranchConfigurationOptions(Long branchId) {
        BranchConfigurationOptionsResponseDTO dto = new BranchConfigurationOptionsResponseDTO();
        dto.setOperatingStyles(List.of("NORMAL", "TARE_WEIGHMENT", "FARM_WEIGHT"));
        dto.setUnits(List.of("WEIGHT"));
        dto.setUserCategories(List.of("VIEW_USER"));
        return dto;
    }
    // =========================================================================
    // 4. EFFECTIVE CONFIGURATION (BRANCH -> REGION -> COMPANY -> DEFAULT)
    // =========================================================================

    @Override
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public EffectiveBranchConfigurationResponseDTO getEffectiveConfiguration(String application, Long branchId) {
        String app = AdminConfigWorkflowSupport.resolveApplication(application);
        OfflineOrganization branch = repository.findByBranchId(branchId)
                .orElseThrow(() -> new RuntimeException("Branch not found"));

        OfflineAdminConfig companyCfg = adminConfigRepository
                .findFirstByApplicationAndRegionIdIsNullAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, ACTIVE_FLAG)
                .orElse(null);

        OfflineAdminConfig regionCfg = branch.getRegionId() != null
                ? adminConfigRepository
                .findFirstByApplicationAndRegionIdAndBranchIdIsNullAndActiveOrderByIdDesc(
                        app, branch.getRegionId(), ACTIVE_FLAG)
                .orElse(null)
                : null;

        OfflineAdminConfig branchCfg = adminConfigRepository
                .findFirstByApplicationAndBranchIdAndActiveOrderByIdDesc(
                        app, branchId, ACTIVE_FLAG)
                .orElse(null);

        Map<String, Object> effective = new LinkedHashMap<>();
        Map<String, String> sources = new LinkedHashMap<>();

        resolveValue("operatingStyle", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getOperatingStyle, "NORMAL");
        resolveValue("defaultUnit", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getDefaultUnit, "WEIGHT");
        resolveBoolValue("allowLameBirds", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getAllowLameBirds, false);
        resolveBoolValue("allowManualWeighment", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getAllowManualWeighment, false);
        resolveBoolValue("lockAvgWeight", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getLockAvgWeight, false);
        resolveBoolValue("scaleIntegrationEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getScaleIntegrationEnabled, false);
        resolveValue("scaleConnectionType", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getScaleConnectionType, null);
        resolveValue("scaleProtocol", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getScaleProtocol, null);
        resolveBoolValue("autoCaptureStableWeight", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getAutoCaptureStableWeight, false);
        resolveValue("minWeightThreshold", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getMinWeightThreshold, null);
        resolveValue("weightToleranceType", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getWeightToleranceType, null);
        resolveValue("weightToleranceLimit", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getWeightToleranceLimit, null);
        resolveValue("birdCountTolerance", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getBirdCountTolerance, null);
        resolveValue("crateTareTolerance", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getCrateTareTolerance, null);
        resolveBoolValue("enforceToleranceApproval", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getEnforceToleranceApproval, false);
        resolveBoolValue("dcSigningRequired", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getDcSigningRequired, false);
        resolveBoolValue("otpEnabled", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getOtpEnabled, false);
        resolveValue("dcPrintingStyle", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getDcPrintingStyle, "REGULAR_32_COL_FORMAT_2");
        resolveBoolValue("gpsMandatory", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getGpsMandatory, false);
        resolveValue("gpsVarianceLimit", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getGpsVarianceLimit, BigDecimal.ZERO);
        resolveBoolValue("manualScheduling", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getManualScheduling, false);
        resolveValue("scheduleLimitingHours", effective, sources, branchCfg, regionCfg, companyCfg,
                OfflineAdminConfig::getScheduleLimitingHours, 0);
        AdminConfigWorkflowSupport.resolveEffectiveOffline(
                effective, sources, branchCfg, regionCfg, companyCfg, this::resolveBoolValue);

        EffectiveBranchConfigurationResponseDTO dto = new EffectiveBranchConfigurationResponseDTO();
        dto.setBranchId(branchId);
        dto.setEffective(effective);
        dto.setSources(sources);
        return dto;
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private OfflineAdminConfig createNewConfigEntity(String application, Long regionId, Long branchId, Long userId) {
        OfflineAdminConfig entity = new OfflineAdminConfig();
        entity.setApplication(application);
        entity.setRegionId(regionId);
        entity.setBranchId(branchId);
        entity.setActive(ACTIVE_FLAG);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setCreatedBy(userId);
        entity.setRefSource("OFFLINE");
        return entity;
    }

    private void applyCommonUpdates(
            OfflineAdminConfig cfg,
            String operatingStyle,
            String defaultUnit,
            Boolean allowLameBirds,
            Boolean allowManualWeighment,
            Boolean lockAvgWeight,
            Boolean scaleIntegrationEnabled,
            String scaleConnectionType,
            String scaleProtocol,
            Boolean autoCaptureStableWeight,
            BigDecimal minWeightThreshold,
            String weightToleranceType,
            BigDecimal weightToleranceLimit,
            Long birdCountTolerance,
            BigDecimal crateTareTolerance,
            Boolean enforceToleranceApproval,
            Boolean dcSigningRequired,
            Boolean otpEnabled,
            String dcPrintingStyle,
            String nxinfoPassword,
            String salesHeadPwd,
            Boolean gpsMandatory,
            BigDecimal gpsVarianceLimit,
            Boolean manualScheduling,
            Integer scheduleLimitingHours,
            String remarks,
            Long updatedBy) {

        if (operatingStyle != null) cfg.setOperatingStyle(operatingStyle);
        if (defaultUnit != null) cfg.setDefaultUnit(defaultUnit);
        if (allowLameBirds != null) cfg.setAllowLameBirds(toFlag(allowLameBirds));
        if (allowManualWeighment != null) cfg.setAllowManualWeighment(toFlag(allowManualWeighment));
        if (lockAvgWeight != null) cfg.setLockAvgWeight(toFlag(lockAvgWeight));
        if (scaleIntegrationEnabled != null) cfg.setScaleIntegrationEnabled(toFlag(scaleIntegrationEnabled));
        if (scaleConnectionType != null) cfg.setScaleConnectionType(scaleConnectionType);
        if (scaleProtocol != null) cfg.setScaleProtocol(scaleProtocol);
        if (autoCaptureStableWeight != null) cfg.setAutoCaptureStableWeight(toFlag(autoCaptureStableWeight));
        if (minWeightThreshold != null) cfg.setMinWeightThreshold(minWeightThreshold);
        if (weightToleranceType != null) cfg.setWeightToleranceType(weightToleranceType);
        if (weightToleranceLimit != null) cfg.setWeightToleranceLimit(weightToleranceLimit);
        if (birdCountTolerance != null) cfg.setBirdCountTolerance(birdCountTolerance);
        if (crateTareTolerance != null) cfg.setCrateTareTolerance(crateTareTolerance);
        if (enforceToleranceApproval != null) cfg.setEnforceToleranceApproval(toFlag(enforceToleranceApproval));
        if (dcSigningRequired != null) cfg.setDcSigningRequired(toFlag(dcSigningRequired));
        if (dcPrintingStyle != null) cfg.setDcPrintingStyle(dcPrintingStyle);
        if (nxinfoPassword != null && !nxinfoPassword.isBlank()) {
            cfg.setNxinfoPasswordHash(passwordEncoder.encode(nxinfoPassword));
        }
        if (salesHeadPwd != null && !salesHeadPwd.isBlank()) {
            cfg.setSalesHeadPwdHash(passwordEncoder.encode(salesHeadPwd));
        }
        if (gpsMandatory != null) cfg.setGpsMandatory(toFlag(gpsMandatory));
        if (gpsVarianceLimit != null) cfg.setGpsVarianceLimit(gpsVarianceLimit);
        if (manualScheduling != null) cfg.setManualScheduling(toFlag(manualScheduling));
        if (scheduleLimitingHours != null) cfg.setScheduleLimitingHours(scheduleLimitingHours);
        if (remarks != null) cfg.setRemarks(remarks);

        cfg.setUpdatedAt(LocalDateTime.now());
        if (updatedBy != null) cfg.setUpdatedBy(updatedBy);
        if (cfg.getRefSource() == null) {
            cfg.setRefSource("OFFLINE");
        }
    }

    private RegionConfigurationResponseDTO mapRegionDto(
            OfflineOrganization sample,
            Long branchCount,
            OfflineAdminConfig cfg) {

        RegionConfigurationResponseDTO dto = new RegionConfigurationResponseDTO();
        dto.setRegionId(sample.getRegionId());
        dto.setRegionCode(sample.getRegionCode());
        dto.setRegionName(sample.getRegion());
        dto.setZoneName(sample.getZoneName());
        dto.setBranchCount(branchCount);
        if (cfg != null) {
            dto.setOperatingStyle(cfg.getOperatingStyle());
            dto.setDefaultUnit(cfg.getDefaultUnit());
            dto.setAllowLameBirds(toBoolean(cfg.getAllowLameBirds()));
            dto.setAllowManualWeighment(toBoolean(cfg.getAllowManualWeighment()));
            dto.setLockAvgWeight(toBoolean(cfg.getLockAvgWeight()));
            dto.setScaleIntegrationEnabled(toBoolean(cfg.getScaleIntegrationEnabled()));
            dto.setScaleConnectionType(cfg.getScaleConnectionType());
            dto.setScaleProtocol(cfg.getScaleProtocol());
            dto.setAutoCaptureStableWeight(toBoolean(cfg.getAutoCaptureStableWeight()));
            dto.setMinWeightThreshold(cfg.getMinWeightThreshold());
            dto.setWeightToleranceType(cfg.getWeightToleranceType());
            dto.setWeightToleranceLimit(cfg.getWeightToleranceLimit());
            dto.setBirdCountTolerance(cfg.getBirdCountTolerance());
            dto.setCrateTareTolerance(cfg.getCrateTareTolerance());
            dto.setEnforceToleranceApproval(toBoolean(cfg.getEnforceToleranceApproval()));
            dto.setDcSigningRequired(toBoolean(cfg.getDcSigningRequired()));
            dto.setOtpEnabled(toBoolean(cfg.getOtpEnabled()));
            AdminConfigWorkflowSupport.copyToRegion(dto, cfg);
            dto.setDcPrintingStyle(cfg.getDcPrintingStyle());
            dto.setGpsMandatory(toBoolean(cfg.getGpsMandatory()));
            dto.setGpsVarianceLimit(cfg.getGpsVarianceLimit());
            dto.setManualScheduling(toBoolean(cfg.getManualScheduling()));
            dto.setScheduleLimitingHours(cfg.getScheduleLimitingHours());
            dto.setRemarks(cfg.getRemarks());
        }
        return dto;
    }
    private <T> void resolveValue(

            String key,
            Map<String, Object> effective,
            Map<String, String> sources,
            OfflineAdminConfig branchCfg,
            OfflineAdminConfig regionCfg,
            OfflineAdminConfig companyCfg,
            Function<OfflineAdminConfig, T> getter,
            T defaultValue) {
        if (branchCfg != null && getter.apply(branchCfg) != null) {
            effective.put(key, getter.apply(branchCfg));
            sources.put(key, "BRANCH");
        } else if (regionCfg != null && getter.apply(regionCfg) != null) {
            effective.put(key, getter.apply(regionCfg));
            sources.put(key, "REGION");
        } else if (companyCfg != null && getter.apply(companyCfg) != null) {
            effective.put(key, getter.apply(companyCfg));
            sources.put(key, "COMPANY");
        } else {
            effective.put(key, defaultValue);
            sources.put(key, "DEFAULT");
        }
    }
    private void resolveBoolValue(
            String key,
            Map<String, Object> effective,
            Map<String, String> sources,
            OfflineAdminConfig branchCfg,
            OfflineAdminConfig regionCfg,
            OfflineAdminConfig companyCfg,
            Function<OfflineAdminConfig, String> getter,
            Boolean defaultValue) {
        if (branchCfg != null && getter.apply(branchCfg) != null) {
            effective.put(key, toBoolean(getter.apply(branchCfg)));
            sources.put(key, "BRANCH");
        } else if (regionCfg != null && getter.apply(regionCfg) != null) {
            effective.put(key, toBoolean(getter.apply(regionCfg)));
            sources.put(key, "REGION");
        } else if (companyCfg != null && getter.apply(companyCfg) != null) {
            effective.put(key, toBoolean(getter.apply(companyCfg)));
            sources.put(key, "COMPANY");
        } else {
            effective.put(key, defaultValue);
            sources.put(key, "DEFAULT");
        }
    }
    private Boolean toBoolean(String flag) {
        if (flag == null) return null;
        return "Y".equalsIgnoreCase(flag.trim());
    }
    private String toFlag(Boolean value) {
        return Boolean.TRUE.equals(value) ? "Y" : "N";
    }
}
