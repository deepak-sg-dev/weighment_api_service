package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_cust_addresses")
@Getter
@Setter
public class OfflineCustomerAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "cust_account_id")
    private Long custAccountId;

    @Column(name = "primary_address")
    private String primaryAddress;
}
