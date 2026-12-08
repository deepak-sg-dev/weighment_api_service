package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_trader_depots")
public class OfflineTraderDepot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "ship_location", length = 255)
    private String shipLocation;

    @Column(name = "ref_source", length = 50)
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
