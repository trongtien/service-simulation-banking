package com.site.corebanking.core.utils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.site.corebanking.core.enums.TransactionTypeEnum;

public record TransactionPostedEvent(
        Long transactionId,
        Long accountId,
        TransactionTypeEnum transactionType,
        BigDecimal amount,
        LocalDateTime transactionTime) {
}
