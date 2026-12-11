package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_oe_order_lines")
@Getter
@Setter
public class OfflineOeOrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "header_id")
    private Long headerId;

    @Column(name = "attribute2")
    private String attribute2;
}
