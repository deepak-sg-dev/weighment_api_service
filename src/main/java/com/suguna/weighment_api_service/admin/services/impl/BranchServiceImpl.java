package com.suguna.weighment_api_service.admin.services.impl;

import com.suguna.weighment_api_service.admin.dtos.responses.BranchDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.BranchItemDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.BranchListResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.PaginationDTO;
import com.suguna.weighment_api_service.admin.entities.OrganizationBranch;
import com.suguna.weighment_api_service.admin.repositories.OrganizationBranchRepository;
import com.suguna.weighment_api_service.admin.services.BranchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service("onlineBranchService")
public class BranchServiceImpl implements BranchService {

    private static final Set<String> ALLOWED_DIVISIONS = Set.of("broiler", "breeder");

    @Autowired
    private OrganizationBranchRepository repository;

    private boolean isAllowedDivision(String divisionName) {
        return divisionName != null
                && ALLOWED_DIVISIONS.contains(divisionName.trim().toLowerCase());
    }

    @Override
    public BranchListResponseDTO getBranches(
            Integer page,
            Integer limit,
            String search,
            Long branchId) {

        int safePage = (page != null && page > 0) ? page : 1;
        int safeLimit = (limit != null && limit > 0) ? limit : 20;

        List<OrganizationBranch> allOrgs = repository.findAll();

        // 1. Build cross-division zone lookup maps from SUG_ORGANIZATION_MV
        Map<Long, String> regionIdZoneMap = new HashMap<>();
        Map<String, String> regionNameZoneMap = new HashMap<>();

        for (OrganizationBranch b : allOrgs) {
            if (b.getZoneName() != null && !b.getZoneName().isBlank()) {
                String z = b.getZoneName().trim();
                if (b.getRegionId() != null) {
                    regionIdZoneMap.putIfAbsent(b.getRegionId(), z);
                }
                if (b.getRegion() != null && !b.getRegion().isBlank()) {
                    regionNameZoneMap.putIfAbsent(b.getRegion().trim().toLowerCase(), z);
                }
            }
        }

        String searchLower = (search != null && !search.isBlank())
                ? search.trim().toLowerCase()
                : null;

        // 2. Filter for active Broiler & Breeder branches + full search across all columns
        List<BranchItemDTO> filtered = allOrgs.stream()
                .filter(b -> isAllowedDivision(b.getDivisionName()))
                .filter(b -> b.getDisableDate() == null)
                .filter(b -> branchId == null || branchId.equals(b.getBranchId()))
                .filter(b -> {
                    if (searchLower == null) {
                        return true;
                    }
                    String resolvedZone = resolveZoneName(b, regionIdZoneMap, regionNameZoneMap);

                    boolean matchId = b.getBranchId() != null
                            && String.valueOf(b.getBranchId()).contains(searchLower);
                    boolean matchCode = b.getBranchCode() != null
                            && b.getBranchCode().toLowerCase().contains(searchLower);
                    boolean matchName = b.getBranchName() != null
                            && b.getBranchName().toLowerCase().contains(searchLower);
                    boolean matchShortName = b.getBranchShortName() != null
                            && b.getBranchShortName().toLowerCase().contains(searchLower);
                    boolean matchRegion = b.getRegion() != null
                            && b.getRegion().toLowerCase().contains(searchLower);
                    boolean matchZone = resolvedZone != null
                            && resolvedZone.toLowerCase().contains(searchLower);
                    boolean matchDivision = b.getDivisionName() != null
                            && b.getDivisionName().toLowerCase().contains(searchLower);

                    return matchId || matchCode || matchName || matchShortName
                            || matchRegion || matchZone || matchDivision;
                })
                .sorted(Comparator.comparing(
                        b -> b.getBranchName() != null ? b.getBranchName().toLowerCase() : ""))
                .map(branch -> {
                    BranchItemDTO dto = new BranchItemDTO();
                    dto.setId(branch.getBranchId());
                    dto.setBranchCode(branch.getBranchCode());
                    dto.setName(branch.getBranchName());
                    dto.setBranchShortName(branch.getBranchShortName());
                    dto.setZoneName(resolveZoneName(branch, regionIdZoneMap, regionNameZoneMap));
                    dto.setRegion(branch.getRegion());
                    dto.setStatus(branch.getDisableDate() == null ? "ACTIVE" : "INACTIVE");
                    return dto;
                })
                .collect(Collectors.toList());

        // 3. Paginate results
        long total = filtered.size();
        int fromIndex = Math.min((safePage - 1) * safeLimit, filtered.size());
        int toIndex = Math.min(fromIndex + safeLimit, filtered.size());
        List<BranchItemDTO> pagedItems = filtered.subList(fromIndex, toIndex);

        PaginationDTO pagination = new PaginationDTO();
        pagination.setPage(safePage);
        pagination.setLimit(safeLimit);
        pagination.setTotal(total);

        BranchListResponseDTO response = new BranchListResponseDTO();
        response.setItems(pagedItems);
        response.setPagination(pagination);

        return response;
    }

    @Override
    public BranchDetailResponseDTO getBranchById(Long branchId) {

        OrganizationBranch branch =
                repository.findById(branchId)
                        .orElseThrow(() -> new RuntimeException("Branch not found"));

        if (!isAllowedDivision(branch.getDivisionName()) || branch.getDisableDate() != null) {
            throw new RuntimeException("Branch not found");
        }

        String resolvedZone = branch.getZoneName();
        if (resolvedZone == null || resolvedZone.isBlank()) {
            resolvedZone = repository.findAll().stream()
                    .filter(b -> b.getZoneName() != null && !b.getZoneName().isBlank())
                    .filter(b -> (branch.getRegionId() != null && branch.getRegionId().equals(b.getRegionId()))
                            || (branch.getRegion() != null && branch.getRegion().equalsIgnoreCase(b.getRegion())))
                    .map(b -> b.getZoneName().trim())
                    .findFirst()
                    .orElse(null);
        }

        BranchDetailResponseDTO response = new BranchDetailResponseDTO();
        response.setId(branch.getBranchId());
        response.setBranchCode(branch.getBranchCode());
        response.setBranchName(branch.getBranchName());
        response.setBranchShortName(branch.getBranchShortName());
        response.setZoneName(resolvedZone);
        response.setRegion(branch.getRegion());
        response.setStateName(branch.getStateName());
        response.setLocationName(branch.getLocationName());
        response.setProcessEnabledFlag(branch.getProcessEnabledFlag());
        response.setStatus(branch.getDisableDate() == null ? "ACTIVE" : "INACTIVE");

        return response;
    }

    private String resolveZoneName(
            OrganizationBranch branch,
            Map<Long, String> regionIdZoneMap,
            Map<String, String> regionNameZoneMap) {

        if (branch.getZoneName() != null && !branch.getZoneName().isBlank()) {
            return branch.getZoneName().trim();
        }
        if (branch.getRegionId() != null && regionIdZoneMap.containsKey(branch.getRegionId())) {
            return regionIdZoneMap.get(branch.getRegionId());
        }
        if (branch.getRegion() != null && regionNameZoneMap.containsKey(branch.getRegion().trim().toLowerCase())) {
            return regionNameZoneMap.get(branch.getRegion().trim().toLowerCase());
        }
        return null;
    }
}
