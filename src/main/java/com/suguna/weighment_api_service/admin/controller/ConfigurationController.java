package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.requests.UpdateBranchConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateCompanyConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRegionConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.*;
import com.suguna.weighment_api_service.admin.services.ConfigurationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/configuration")
@Tag(
        name = "Company, Region & Branch Configuration",
        description = "Company, region, and branch configuration APIs"
)
public class ConfigurationController {

    @Autowired
    @Qualifier("onlineConfigurationService")
    private ConfigurationService onlineService;

    @Autowired
    @Qualifier("offlineConfigurationService")
    private ConfigurationService offlineService;

    private ConfigurationService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @GetMapping("/company")
    public CompanyConfigurationResponseDTO getCompanyConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {
        return resolveService(dbMode).getCompanyConfiguration();
    }

    @GetMapping("/company/options")
    public CompanyConfigurationOptionsResponseDTO getCompanyOptions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {
        return resolveService(dbMode).getCompanyConfigurationOptions();
    }

    @PatchMapping("/company")
    public UpdateResponseDTO updateCompanyConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestBody(required = false) UpdateCompanyConfigurationRequestDTO request) {
        return resolveService(dbMode).updateCompanyConfiguration(
                request != null ? request : new UpdateCompanyConfigurationRequestDTO()
        );
    }

    @GetMapping("/regions")
    public List<RegionConfigurationResponseDTO> getRegions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {
        return resolveService(dbMode).getRegions();
    }

    @GetMapping("/regions/{regionId}")
    public RegionConfigurationResponseDTO getRegionConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long regionId) {
        return resolveService(dbMode).getRegionConfiguration(regionId);
    }

    @PatchMapping("/regions/{regionId}")
    public UpdateResponseDTO updateRegionConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long regionId,
            @RequestBody UpdateRegionConfigurationRequestDTO request) {
        return resolveService(dbMode).updateRegionConfiguration(regionId, request);
    }

    @GetMapping("/branches/{branchId}")
    public BranchConfigurationResponseDTO getBranchConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long branchId) {
        return resolveService(dbMode).getBranchConfiguration(branchId);
    }

    @PatchMapping("/branches/{branchId}")
    public UpdateResponseDTO updateBranchConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long branchId,
            @RequestBody UpdateBranchConfigurationRequestDTO request) {
        return resolveService(dbMode).updateBranchConfiguration(branchId, request);
    }

    @GetMapping("/branches/{branchId}/options")
    public BranchConfigurationOptionsResponseDTO getBranchOptions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long branchId) {
        return resolveService(dbMode).getBranchConfigurationOptions(branchId);
    }

    @GetMapping("/branches/{branchId}/effective")
    public EffectiveBranchConfigurationResponseDTO getEffectiveConfiguration(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long branchId) {
        return resolveService(dbMode).getEffectiveConfiguration(branchId);
    }
}
