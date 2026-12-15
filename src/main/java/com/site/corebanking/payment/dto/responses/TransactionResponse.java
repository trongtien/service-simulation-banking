package com.site.corebanking.payment.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.site.corebanking.core.enums.TransactionTypeEnum;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TransactionResponse {
    private Long id;
    private Long accountId;
    private TransactionTypeEnum transactionType;
    private BigDecimal amount;
    private BigDecimal fee;
    private String location;
    private LocalDateTime transactionTime;
}
