package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_retail_order_hdr")
@Getter
@Setter
public class OfflineRetailOrderHdr {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "header_id")
    private Long headerId;

    @Column(name = "req_header_id")
    private Long reqHeaderId;

    @Column(name = "br_branch_code")
    private String brBranchCode;

    @Column(name = "vehicle_no")
    private String vehicleNo;

    @Column(name = "trans_date")
    private LocalDateTime transDate;

    @Column(name = "creation_date")
    private LocalDateTime creationDate;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
