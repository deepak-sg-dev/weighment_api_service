package com.suguna.weighment_api_service.admin.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "HZ_CUST_ACCOUNTS")
public class HzCustAccount {

    @Id
    @Column(name = "CUST_ACCOUNT_ID")
    private BigDecimal custAccountId;

    @Column(name = "ACCOUNT_NUMBER")
    private String accountNumber;

    @Column(name = "PARTY_ID")
    private BigDecimal partyId;
}
