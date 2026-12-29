package com.suguna.weighment_api_service.admin.services;

import com.suguna.weighment_api_service.admin.dtos.requests.UpdateBranchConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateCompanyConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.requests.UpdateRegionConfigurationRequestDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.*;

import java.util.List;

public interface ConfigurationService {

    default CompanyConfigurationResponseDTO getCompanyConfiguration() {
        return getCompanyConfiguration(null);
    }

    CompanyConfigurationResponseDTO getCompanyConfiguration(String application);

    CompanyConfigurationOptionsResponseDTO getCompanyConfigurationOptions();

    default UpdateResponseDTO updateCompanyConfiguration(UpdateCompanyConfigurationRequestDTO request) {
        return updateCompanyConfiguration(null, request);
    }

    UpdateResponseDTO updateCompanyConfiguration(String application, UpdateCompanyConfigurationRequestDTO request);

    default List<RegionConfigurationResponseDTO> getRegions() {
        return getRegions(null);
    }

    List<RegionConfigurationResponseDTO> getRegions(String application);

    default RegionConfigurationResponseDTO getRegionConfiguration(Long regionId) {
        return getRegionConfiguration(null, regionId);
    }

    RegionConfigurationResponseDTO getRegionConfiguration(String application, Long regionId);

    default UpdateResponseDTO updateRegionConfiguration(Long regionId, UpdateRegionConfigurationRequestDTO request) {
        return updateRegionConfiguration(null, regionId, request);
    }

    UpdateResponseDTO updateRegionConfiguration(
            String application, Long regionId, UpdateRegionConfigurationRequestDTO request);

    default BranchConfigurationResponseDTO getBranchConfiguration(Long branchId) {
        return getBranchConfiguration(null, branchId);
    }

    BranchConfigurationResponseDTO getBranchConfiguration(String application, Long branchId);

    default UpdateResponseDTO updateBranchConfiguration(Long branchId, UpdateBranchConfigurationRequestDTO request) {
        return updateBranchConfiguration(null, branchId, request);
    }

    UpdateResponseDTO updateBranchConfiguration(
            String application, Long branchId, UpdateBranchConfigurationRequestDTO request);

    BranchConfigurationOptionsResponseDTO getBranchConfigurationOptions(Long branchId);

    default EffectiveBranchConfigurationResponseDTO getEffectiveConfiguration(Long branchId) {
        return getEffectiveConfiguration(null, branchId);
    }

    EffectiveBranchConfigurationResponseDTO getEffectiveConfiguration(String application, Long branchId);
}
