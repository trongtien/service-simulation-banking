package com.site.corebanking.payment.services;

import java.math.BigDecimal;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.services.TransactionFreeService;
import com.site.corebanking.core.services.TransactionPostedEvent;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.mapper.TransactionMapper;

import lombok.RequiredArgsConstructor;

/**
 * Sổ cái: chỗ duy nhất đổi số dư, tự kiểm tra quy tắc trước khi ghi bút toán.
 * Gọi trong transaction, trên tài khoản đã khóa bằng lock / lockPair.
 */
@Component
@RequiredArgsConstructor
public class AccountLedger {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final TransactionFreeService transactionFreeService;
    private final ApplicationEventPublisher eventPublisher;

    public record AccountPair(AccountEntity source, AccountEntity destination) {
    }

    /** SELECT ... FOR UPDATE: dòng bị khóa tới khi transaction kết thúc. */
    public AccountEntity lock(Long accountId, String notFoundMessage) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(notFoundMessage));
    }

    /**
     * Khóa id nhỏ trước: 2 lệnh ngược chiều (A->B, B->A) chạy cùng lúc
     * không deadlock.
     */
    public AccountPair lockPair(Long sourceId, Long destinationId) {
        if (sourceId < destinationId) {
            AccountEntity source = lock(sourceId, MessageErrorTransaction.SOURCE_ACCOUNT_NOT_FOUND);
            return new AccountPair(source,
                    lock(destinationId, MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND));
        }
        AccountEntity destination = lock(destinationId, MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND);
        return new AccountPair(lock(sourceId, MessageErrorTransaction.SOURCE_ACCOUNT_NOT_FOUND), destination);
    }

    public void requireActive(AccountEntity account, String message) {
        if (account.getAccountStatus() != AccountStatusEnum.ACTIVE) {
            throw new UnprocessableEntityException(message);
        }
    }

    /**
     * Ghi 1 bút toán. Tài khoản phải ACTIVE; tiền ra không vượt hạn mức mỗi
     * giao dịch; số dư sau khi cộng / trừ amount và trừ phí không được âm.
     */
    public TransactionEntity post(AccountEntity account, TransactionTypeEnum type, BigDecimal amount,
            String location) {
        requireActive(account, MessageErrorTransaction.ACCOUNT_NOT_ACTIVE);
        if (!type.isCredit() && amount.compareTo(account.getTransactionLimit()) > 0) {
            throw new UnprocessableEntityException(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT);
        }

        BigDecimal numAmountfee = transactionFreeService.feeFor(type, amount);
        BigDecimal signedAmount = type.isCredit() ? amount : amount.negate();
        BigDecimal newBalance = account.getBalance().add(signedAmount).subtract(numAmountfee);
        if (newBalance.signum() < 0) {
            throw new UnprocessableEntityException(MessageErrorTransaction.INSUFFICIENT_BALANCE);
        }

        account.setBalance(newBalance);
        TransactionEntity result = transactionRepository
                .save(transactionMapper.toEntity(account, type, amount, numAmountfee, location));

        this.sendTrasctionEvent(result, account, type, amount);

        return result;
    }

    private void sendTrasctionEvent(TransactionEntity result, AccountEntity account, TransactionTypeEnum type,
            BigDecimal amount) {
        TransactionPostedEvent event = new TransactionPostedEvent(result.getId(), account.getId(), type, amount,
                result.getTransactionTime());

        eventPublisher.publishEvent(event);
    }
}
