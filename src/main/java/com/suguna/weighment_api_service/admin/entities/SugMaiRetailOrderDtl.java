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
@Table(name = "SUG_MAI_RETAIL_ORDER_DTL", schema = "SUG")
public class SugMaiRetailOrderDtl {

    @Id
    @Column(name = "LINE_ID")
    private BigDecimal lineId;

    @Column(name = "HEADER_ID")
    private BigDecimal headerId;

    @Column(name = "CUSTOMER_CODE")
    private String customerCode;

    @Column(name = "QUANTITY")
    private BigDecimal quantity;

    @Column(name = "WEIGHT")
    private BigDecimal weight;

    @Column(name = "DELV_STATUS")
    private String delvStatus;

    @Column(name = "DELV_START_DT")
    private LocalDateTime delvStartDt;

    @Column(name = "DELV_END_DT")
    private LocalDateTime delvEndDt;
}
