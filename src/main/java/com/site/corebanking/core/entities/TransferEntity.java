package com.site.corebanking.core.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "transfers")
@Getter
@Setter
@NoArgsConstructor
public class TransferEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "from_account_id", nullable = false, updatable = false)
    private Long fromAccountId;

    @Column(name = "to_account_id", nullable = false, updatable = false)
    private Long toAccountId;

    @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    /** Phí bên chuyển trả, đã trừ trên bút toán TRANSFER_OUT. */
    @Column(name = "fee", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal fee;

    @Column(name = "location", nullable = false, updatable = false, length = 255)
    private String location;

    @Column(name = "outgoing_transaction_id", nullable = false, updatable = false)
    private Long outgoingTransactionId;

    @Column(name = "incoming_transaction_id", nullable = false, updatable = false)
    private Long incomingTransactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
