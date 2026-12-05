package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.RegionDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.RegionListResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.RegionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/regions")
@Tag(
        name = "Admin Regions",
        description = "Region management APIs"
)
public class AdminRegionController {

    @Autowired
    @Qualifier("onlineRegionService")
    private RegionService onlineRegionService;

    @Autowired
    @Qualifier("offlineRegionService")
    private RegionService offlineRegionService;

    private RegionService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineRegionService : onlineRegionService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<RegionListResponseDTO>> getRegions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long regionId) {

        return Response.success(
                "Regions fetched successfully",
                resolveService(dbMode).getRegions(page, limit, search, regionId)
        );
    }

    @GetMapping("/{regionId}")
    public ResponseEntity<ApiResponse<RegionDetailResponseDTO>> getRegionById(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long regionId) {

        return Response.success(
                "Region details fetched successfully",
                resolveService(dbMode).getRegionById(regionId)
        );
    }
}
