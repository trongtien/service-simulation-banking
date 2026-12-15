package com.site.corebanking.payment.mapper;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.payment.dto.responses.TransactionResponse;

@Component
public class TransactionMapper {
    public TransactionEntity toEntity(AccountEntity account, TransactionTypeEnum type, BigDecimal amount,
            BigDecimal fee, String location) {
        TransactionEntity transaction = new TransactionEntity();
        transaction.setAccount(account);
        transaction.setTransactionType(type);
        transaction.setAmount(amount);
        transaction.setFee(fee);
        transaction.setLocation(location.trim());
        return transaction;
    }

    public TransactionResponse toResponse(TransactionEntity transaction) {
        return TransactionResponse.builder()
                .id(transaction.getId())
                .accountId(transaction.getAccount().getId())
                .transactionType(transaction.getTransactionType())
                .amount(transaction.getAmount())
                .fee(transaction.getFee())
                .location(transaction.getLocation())
                .transactionTime(transaction.getTransactionTime())
                .build();
    }
}
