package com.site.corebanking.report.dto.responses;

import com.site.corebanking.core.enums.AccountTierEnum;

public interface TotalAccountTransactionByTierResponse {
    AccountTierEnum getTier();

    long getAccountCount();

    long getTransactionCount();
}
