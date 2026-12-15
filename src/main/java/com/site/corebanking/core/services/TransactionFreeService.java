package com.site.corebanking.core.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.TransactionTypeEnum;

@Component
public class TransactionFreeService {
    private static final BigDecimal MAINTENANCE_FEE = new BigDecimal("10000");
    private static final Map<TransactionTypeEnum, BigDecimal> getFreeWithType = Map.of(
            TransactionTypeEnum.WITHDRAW, new BigDecimal("0.001"), // 0.1%
            TransactionTypeEnum.TRANSFER_OUT, new BigDecimal("0.0005")); // 0.05%

    public static final BigDecimal getMaintenaneFree() {
        return MAINTENANCE_FEE;
    }

    public BigDecimal feeFor(TransactionTypeEnum type, BigDecimal amount) {
        BigDecimal numFree = getFreeWithType.getOrDefault(type, BigDecimal.ZERO);
        return amount.multiply(numFree).setScale(2, RoundingMode.HALF_UP);
    }
}
