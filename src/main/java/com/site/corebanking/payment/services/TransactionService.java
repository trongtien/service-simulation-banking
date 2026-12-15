package com.site.corebanking.payment.services;

import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;

public interface TransactionService {
    TransactionResponse deposit(CashTransactionRequest request);

    TransactionResponse withdraw(CashTransactionRequest request);

    TransactionResponse getById(Long transactionId);

    PageResponse<TransactionResponse> getAll(TransactionSearchQuery query, CommonPaginationQuery pagination);
}
