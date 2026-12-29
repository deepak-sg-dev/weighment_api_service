package com.suguna.weighment_api_service.admin.controller;

import com.suguna.weighment_api_service.admin.dtos.responses.*;
import com.suguna.weighment_api_service.admin.services.MasterService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/masters")
@Tag(
        name = "Master Data",
        description = "Farmer, trader, vehicle, depot and master dropdown APIs"
)
public class MasterController {

    @Autowired
    @Qualifier("onlineMasterService")
    private MasterService onlineService;

    @Autowired
    @Qualifier("offlineMasterService")
    private MasterService offlineService;

    private MasterService resolveService(String dbMode) {
        return "OFFLINE".equalsIgnoreCase(dbMode) ? offlineService : onlineService;
    }

    @GetMapping("/branches")
    public ResponseEntity<List<BranchDropdownDTO>> getBranches(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {

        return ResponseEntity.ok(
                resolveService(dbMode).getBranches());
    }

    @GetMapping("/traders")
    public ResponseEntity<List<TraderDropdownDTO>> getTraders(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam Long branchId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getTraders(branchId));
    }

    @GetMapping("/trader-depots")
    public ResponseEntity<List<TraderDepotDropdownDTO>> getTraderDepots(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam Long traderId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getTraderDepots(traderId));
    }

    @GetMapping("/vehicles")
    public ResponseEntity<List<VehicleDropdownDTO>> getVehicles(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam Long branchId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getVehicles(branchId));
    }

    @GetMapping("/farmers")
    public ResponseEntity<List<FarmerDropdownDTO>> getFarmers(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam Long branchId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getFarmers(branchId));
    }

    @GetMapping("/supervisors")
    public ResponseEntity<List<SupervisorDropdownDTO>> getSupervisors(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode,
            @RequestParam Long branchId) {

        return ResponseEntity.ok(
                resolveService(dbMode).getSupervisors(branchId));
    }

    @GetMapping("/regions")
    public List<RegionDropdownDTO> getRegions(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {

        return resolveService(dbMode).getRegions();
    }

    @GetMapping("/modules")
    public ResponseEntity<List<ModuleDropdownDTO>> getModules(
            @RequestHeader(value = "X-DB-Mode", defaultValue = "ONLINE") String dbMode) {

        return ResponseEntity.ok(
                resolveService(dbMode).getModules());
    }
}
