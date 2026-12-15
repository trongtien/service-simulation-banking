package com.site.corebanking.core.repositories.view;

/** 1 dòng kết quả của AccountRepository.countByTier. */
public interface AccountTierCountView {
    /** Tên hạng, khớp AccountTierEnum. */
    String getTier();

    long getAccountCount();

    long getTransactionCount();
}
