package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_traders")
public class OfflineTrader {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "customer_number", length = 100)
    private String customerNumber;

    @Column(name = "customer_name", length = 255)
    private String customerName;

    @Column(name = "branch_code", length = 50)
    private String branchCode;

    @Column(name = "ref_source", length = 50)
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
