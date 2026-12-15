package com.site.corebanking.core.entities;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "customer_types")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerTypeEntity {
    @Id
    @Column(name = "code", length = 20)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "transaction_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal transactionLimit;
}
