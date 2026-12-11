package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tbl_cust_parties")
@Getter
@Setter
public class OfflineCustomerParty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "cust_account_id")
    private Long custAccountId;

    @Column(name = "account_number")
    private String accountNumber;

    @Column(name = "party_id")
    private Long partyId;

    @Column(name = "party_name")
    private String partyName;
}
