package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_device_data")
@Getter
@Setter
public class OfflineDeviceData {

    @Id
    @Column(name = "emp_id")
    private Long empId;

    @Column(name = "emp_code")
    private String empCode;

    @Column(name = "emp_name")
    private String empName;

    @Column(name = "line_id")
    private String lineId;
}
