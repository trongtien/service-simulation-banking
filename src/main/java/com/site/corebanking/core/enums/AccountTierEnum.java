package com.site.corebanking.core.enums;

import java.math.BigDecimal;

public enum AccountTierEnum {
    /** Dưới 10 triệu */
    LOW(BigDecimal.ZERO),
    /** Từ 10 triệu đến dưới 100 triệu */
    MEDIUM(new BigDecimal("10000000")),
    /** Từ 100 triệu trở lên */
    HIGH(new BigDecimal("100000000"));

    private final BigDecimal minBalance;

    AccountTierEnum(BigDecimal minBalance) {
        this.minBalance = minBalance;
    }

    public BigDecimal getMinBalance() {
        return minBalance;
    }

    public BigDecimal getMaxBalance() {
        AccountTierEnum[] tiers = values();

        if (ordinal() + 1 < tiers.length) {
            return tiers[ordinal() + 1].minBalance;
        }

        return null;
    }
}
