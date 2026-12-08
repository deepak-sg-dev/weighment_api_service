package com.suguna.weighment_api_service.admin.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "SUG_MAI_RETAIL_ORDER_HDR", schema = "SUG")
public class SugMaiRetailOrderHdr {

    @Id
    @Column(name = "HEADER_ID")
    private BigDecimal headerId;

    @Column(name = "BR_BRANCH_CODE")
    private String brBranchCode;

    @Column(name = "TRANS_DATE")
    private LocalDateTime transDate;

    @Column(name = "CREATION_DATE")
    private LocalDateTime creationDate;

    @Column(name = "VEHICLE_NO")
    private String vehicleNo;
}
