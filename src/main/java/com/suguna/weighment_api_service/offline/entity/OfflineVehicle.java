package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_vehicles")
public class OfflineVehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "vehicle_no", length = 100)
    private String vehicleNo;

    @Column(name = "operating_unit")
    private BigDecimal operatingUnit;

    @Column(name = "ref_source", length = 50)
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
