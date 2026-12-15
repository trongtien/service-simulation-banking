package com.site.corebanking.payment.services;

import java.math.BigDecimal;

import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;

public interface TransactionService {
    TransactionResponse deposit(CashTransactionRequest request, String ownerCusNo);

    TransactionResponse withdraw(CashTransactionRequest request, String ownerCusNo);

    boolean chargeMaintenanceFee(Long accountId, BigDecimal amount);

    TransactionResponse getById(Long transactionId, String ownerCusNo);

    PageResponse<TransactionResponse> getAll(TransactionSearchQuery query, CommonPaginationQuery pagination,
            String ownerCusNo);
}
