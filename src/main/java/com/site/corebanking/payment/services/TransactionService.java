package com.site.corebanking.payment.services;

import java.math.BigDecimal;

import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;

public interface TransactionService {
    /** ownerCusNo: chỉ nộp được vào tài khoản của khách hàng này, null là nộp được vào mọi tài khoản. */
    TransactionResponse deposit(CashTransactionRequest request, String ownerCusNo);

    /** ownerCusNo: chỉ rút được từ tài khoản của khách hàng này, null là rút được từ mọi tài khoản. */
    TransactionResponse withdraw(CashTransactionRequest request, String ownerCusNo);

    /** Trừ phí duy trì của tháng này. Trả false nếu tháng này đã trừ rồi. */
    boolean chargeMaintenanceFee(Long accountId, BigDecimal amount);

    TransactionResponse getById(Long transactionId, String ownerCusNo);

    /** ownerCusNo: chỉ lấy giao dịch của khách hàng này, null là lấy tất cả. */
    PageResponse<TransactionResponse> getAll(TransactionSearchQuery query, CommonPaginationQuery pagination,
            String ownerCusNo);
}
