package com.site.corebanking.payment.services;

import java.math.BigDecimal;

import com.site.corebanking.core.entities.AccountEntity;

public interface TransactionLimitValidateService {
    void check(AccountEntity account, BigDecimal amount);
}
