package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_oe_order_headers")
@Getter
@Setter
public class OfflineOeOrderHeader {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "header_id")
    private Long headerId;

    @Column(name = "source_document_id")
    private Long sourceDocumentId;
}
