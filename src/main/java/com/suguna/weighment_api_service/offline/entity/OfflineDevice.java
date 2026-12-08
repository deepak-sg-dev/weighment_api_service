package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@IdClass(OfflineDeviceId.class)
@Table(name = "tbl_device_data")
public class OfflineDevice {

    @Id
    @Column(name = "device_id")
    private Long deviceId;

    @Id
    @Column(name = "emp_code")
    private String empCode;

    @Id
    @Column(name = "application")
    private String application;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "status")
    private String status;

    @Column(name = "inactive_date")
    private LocalDateTime inactiveDate;

    @Column(name = "device_info")
    private String deviceInfo;

    @Column(name = "os")
    private String os;

    @Column(name = "contact_number")
    private String contactNumber;

    @Column(name = "pwd")
    private String pwd;

    @Column(name = "device_id_2")
    private Long deviceId2;

    @Column(name = "enable_db_export")
    private String enableDbExport;

    @Column(name = "emp_name")
    private String empName;

    @Column(name = "emp_id")
    private Long empId;

    @Column(name = "creation_date")
    private LocalDateTime creationDate;

    @Column(name = "last_updated_date")
    private LocalDateTime lastUpdatedDate;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "updation_date")
    private LocalDateTime updationDate;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "user_type")
    private String userType;

    @Column(name = "androidid")
    private String androidId;

    @Column(name = "firebaseid")
    private String firebaseId;

    @Column(name = "ledger_id", nullable = false)
    private Long ledgerId;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
