package com.site.corebanking.payment.services.impl;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.services.TransactionLimitValidateService;

@Component
public class TransactionLimitValidateImplService implements TransactionLimitValidateService {

    @Override
    public void check(AccountEntity account, BigDecimal amount) {
        if (amount.compareTo(account.getTransactionLimit()) > 0) {
            throw new UnprocessableEntityException(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT);
        }

        BigDecimal customerTypeLimit = account.getCustomer().getCustomerType().getTransactionLimit();
        if (amount.compareTo(customerTypeLimit) > 0) {
            throw new UnprocessableEntityException(MessageErrorTransaction.EXCEEDS_CUSTOMER_TYPE_LIMIT);
        }
    }
}
