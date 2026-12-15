package com.site.corebanking.core.enums;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Hạng tài khoản theo số dư hiện tại (VND). Mỗi hạng là khoảng [minBalance, minBalance của hạng kế tiếp).
 * Khai báo theo thứ tự mốc số dư tăng dần.
 */
@Getter
@RequiredArgsConstructor
public enum AccountTierEnum {
    /** Dưới 10 triệu */
    LOW(BigDecimal.ZERO),
    /** Từ 10 triệu đến dưới 100 triệu */
    MEDIUM(new BigDecimal("10000000")),
    /** Từ 100 triệu trở lên */
    HIGH(new BigDecimal("100000000"));

    private final BigDecimal minBalance;

    /** Mốc trên (không bao gồm) = mốc dưới của hạng kế tiếp; null với hạng cao nhất. */
    public BigDecimal getMaxBalance() {
        AccountTierEnum[] tiers = values();
        return ordinal() + 1 < tiers.length ? tiers[ordinal() + 1].minBalance : null;
    }
}
