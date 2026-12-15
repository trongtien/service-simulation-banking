package com.site.corebanking.payment.services.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.services.SpecificationBuilder;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.core.utils.RangeValidator;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;
import com.site.corebanking.payment.mapper.TransactionMapper;
import com.site.corebanking.payment.services.AccountLedger;
import com.site.corebanking.payment.services.TransactionService;

import lombok.RequiredArgsConstructor;

/**
 * Mỗi lệnh chạy trong 1 DB transaction: khóa tài khoản (SELECT ... FOR UPDATE)
 * -> kiểm tra -> cập nhật số dư
 * -> ghi bút toán. Lỗi ở bất kỳ bước nào thì rollback toàn bộ, không có trạng
 * thái "trừ tiền nhưng chưa ghi".
 * Chuyển khoản: xem TransferServiceImpl.
 */
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private static final String MAINTENANCE_FEE_LOCATION = "Phí duy trì tài khoản";

    private final TransactionRepository transactionRepository;
    private final AccountLedger ledger;
    private final TransactionMapper transactionMapper;

    @Override
    @Transactional
    public TransactionResponse deposit(CashTransactionRequest request, String ownerCusNo) {
        return post(request, TransactionTypeEnum.DEPOSIT, ownerCusNo);
    }

    @Override
    @Transactional
    public TransactionResponse withdraw(CashTransactionRequest request, String ownerCusNo) {
        return post(request, TransactionTypeEnum.WITHDRAW, ownerCusNo);
    }

    // Kiểm tra sau khi đã khóa tài khoản: job chạy trùng trên nhiều instance cũng
    // chỉ trừ 1 lần mỗi tháng
    @Override
    @Transactional
    public boolean chargeMaintenanceFee(Long accountId, BigDecimal amount) {
        AccountEntity account = ledger.lock(accountId, MessageErrorTransaction.ACCOUNT_NOT_FOUND);
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        if (transactionRepository.existsByAccountIdAndTransactionTypeAndTransactionTimeGreaterThanEqual(accountId,
                TransactionTypeEnum.MAINTENANCE_FEE, startOfMonth)) {
            return false;
        }

        ledger.post(account, TransactionTypeEnum.MAINTENANCE_FEE, amount, MAINTENANCE_FEE_LOCATION);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getById(Long transactionId, String ownerCusNo) {
        return transactionRepository.findById(transactionId)
                .filter(transaction -> isOwner(transaction.getAccount(), ownerCusNo))
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorTransaction.NOT_FOUND_ID));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> getAll(TransactionSearchQuery query, CommonPaginationQuery pagination,
            String ownerCusNo) {
        RangeValidator.requireOrdered(query.minAmount(), query.maxAmount(),
                MessageErrorTransaction.INVALID_AMOUNT_RANGE);
        RangeValidator.requireOrdered(query.fromDate(), query.toDate(), MessageErrorTransaction.INVALID_DATE_RANGE);

        Specification<TransactionEntity> filter = SpecificationBuilder.<TransactionEntity>builder()
                .equal("account.customer.cusNo", ownerCusNo)
                .equal("account.id", query.accountId())
                .equal("transactionType", query.transactionType())
                .between("amount", query.minAmount(), query.maxAmount())
                .betweenDates("transactionTime", query.fromDate(), query.toDate())
                .build();

        return PageResponse.from(transactionRepository
                .findAll(filter, pagination.toPageable())
                .map(transactionMapper::toResponse));
    }

    private TransactionResponse post(CashTransactionRequest request, TransactionTypeEnum type, String ownerCusNo) {
        AccountEntity account = ledger.lock(request.accountId(), MessageErrorTransaction.ACCOUNT_NOT_FOUND);
        if (!isOwner(account, ownerCusNo)) {
            throw new ResourceNotFoundException(MessageErrorTransaction.ACCOUNT_NOT_FOUND);
        }
        return transactionMapper.toResponse(ledger.post(account, type, request.amount(), request.location()));
    }

    private static boolean isOwner(AccountEntity account, String ownerCusNo) {
        return ownerCusNo == null || ownerCusNo.equals(account.getCustomer().getCusNo());
    }
}
