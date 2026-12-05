package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_organization")
public class OfflineOrganization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "branch_id", unique = true)
    private Long branchId;

    @Column(name = "branch_code")
    private String branchCode;

    @Column(name = "branch_name")
    private String branchName;

    @Column(name = "branch_short_name")
    private String branchShortName;

    @Column(name = "zone_name")
    private String zoneName;

    @Column(name = "region_id")
    private Long regionId;

    @Column(name = "region_code")
    private String regionCode;

    @Column(name = "region")
    private String region;

    @Column(name = "state_name")
    private String stateName;

    @Column(name = "location_name")
    private String locationName;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "disable_date")
    private Date disableDate;

    @Column(name = "process_enabled_flag")
    private String processEnabledFlag;

    @Column(name = "division_name")
    private String divisionName;


    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}

