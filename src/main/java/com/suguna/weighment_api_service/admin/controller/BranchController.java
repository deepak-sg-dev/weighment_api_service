package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.BranchDetailResponseDTO;
import com.suguna.weighment_api_service.admin.dtos.responses.BranchListResponseDTO;
import com.suguna.weighment_api_service.admin.response.ApiResponse;
import com.suguna.weighment_api_service.admin.response.Response;
import com.suguna.weighment_api_service.admin.services.BranchService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/branches")
@Tag(
        name = "Branch Management",
        description = "Branch management APIs"
)
public class BranchController {

    @Autowired
    @Qualifier("onlineBranchService")
    private BranchService onlineBranchService;

    @Autowired
    @Qualifier("offlineBranchService")
    private BranchService offlineBranchService;

    private BranchService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineBranchService : onlineBranchService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<BranchListResponseDTO>> getBranches(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long branchId) {

        return Response.success(
                "Branches fetched successfully",
                resolveService(dbMode).getBranches(
                        page,
                        limit,
                        search,
                        branchId)
        );
    }

    @GetMapping("/{branchId}")
    public ResponseEntity<ApiResponse<BranchDetailResponseDTO>> getBranchById(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @PathVariable Long branchId) {

        return Response.success(
                "Branch details fetched successfully",
                resolveService(dbMode).getBranchById(branchId)
        );
    }
}
