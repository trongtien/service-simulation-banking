package com.site.corebanking.core.repositories.view;

import java.math.BigDecimal;

/** 1 dòng kết quả của AccountRepository.sumBalanceByTierAt. */
public interface TierBalanceView {
    /** Tên hạng, khớp AccountTierEnum. */
    String getTier();

    long getAccountCount();

    BigDecimal getTotalBalance();
}
