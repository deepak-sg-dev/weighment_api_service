package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_retail_order_dtl")
@Getter
@Setter
public class OfflineRetailOrderDtl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "header_id")
    private Long headerId;

    @Column(name = "customer_code")
    private String customerCode;

    @Column(name = "weight")
    private BigDecimal weight;

    @Column(name = "quantity")
    private BigDecimal quantity;

    @Column(name = "delv_status")
    private String delvStatus;

    @Column(name = "delv_start_dt")
    private LocalDateTime delvStartDt;

    @Column(name = "delv_end_dt")
    private LocalDateTime delvEndDt;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
