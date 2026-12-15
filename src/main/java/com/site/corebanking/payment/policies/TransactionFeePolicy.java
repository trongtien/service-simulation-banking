package com.site.corebanking.payment.policies;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.enums.TransactionTypeEnum;

/**
 * Phí giao dịch = amount x tỷ lệ theo loại giao dịch, làm tròn 2 chữ số (HALF_UP).
 * Tiền vào (DEPOSIT, TRANSFER_IN) miễn phí; phí của chuyển khoản do bên chuyển trả.
 */
@Component
public class TransactionFeePolicy {

    private static final Map<TransactionTypeEnum, BigDecimal> RATES = Map.of(
            TransactionTypeEnum.WITHDRAW, new BigDecimal("0.001"), // 0.1%
            TransactionTypeEnum.TRANSFER_OUT, new BigDecimal("0.0005")); // 0.05%

    public BigDecimal feeFor(TransactionTypeEnum type, BigDecimal amount) {
        return amount.multiply(RATES.getOrDefault(type, BigDecimal.ZERO)).setScale(2, RoundingMode.HALF_UP);
    }
}
