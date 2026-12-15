package com.site.corebanking.payment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.CustomerTypeEntity;
import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.services.TransactionFreeService;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.dto.query.TransactionSearchQuery;
import com.site.corebanking.payment.dto.requests.CashTransactionRequest;
import com.site.corebanking.payment.dto.responses.TransactionResponse;
import com.site.corebanking.payment.mapper.TransactionMapper;
import com.site.corebanking.payment.services.impl.TransactionLimitValidateImplService;
import com.site.corebanking.payment.services.impl.TransactionServiceImpl;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {
    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    private final TransactionMapper transactionMapper = new TransactionMapper();

    private TransactionServiceImpl transactionService;

    @BeforeEach
    void setUp() {
        AccountLedger ledger = new AccountLedger(accountRepository, transactionRepository, transactionMapper,
                new TransactionFreeService(), event -> {
                }, new TransactionLimitValidateImplService());
        transactionService = new TransactionServiceImpl(transactionRepository, ledger, transactionMapper);
    }

    @Test
    void deposit_adds_amount_without_fee() {
        AccountEntity account = account(1L, "100.00", "1000");
        lockReturns(account);
        saveReturnsArgument();

        TransactionResponse result = transactionService.deposit(cash(1L, "50.50"), null);

        assertThat(account.getBalance()).isEqualByComparingTo("150.50");
        assertThat(result.getTransactionType()).isEqualTo(TransactionTypeEnum.DEPOSIT);
        assertThat(result.getFee()).isEqualByComparingTo("0");
        assertThat(result.getAccountId()).isEqualTo(1L);
    }

    @Test
    void deposit_into_locked_account_is_rejected() {
        AccountEntity account = account(1L, "100", "1000");
        account.setAccountStatus(AccountStatusEnum.LOCKED);
        lockReturns(account);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transactionService.deposit(cash(1L, "10"), null));

        assertEquals(MessageErrorTransaction.ACCOUNT_NOT_ACTIVE, ex.getMessage());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void deposit_account_not_found() {
        when(accountRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> transactionService.deposit(cash(99L, "10"), null));

        assertEquals(MessageErrorTransaction.ACCOUNT_NOT_FOUND, ex.getMessage());
    }

    @Test
    void withdraw_subtracts_amount_and_fee() {
        AccountEntity account = account(1L, "1000.00", "1000");
        lockReturns(account);
        saveReturnsArgument();

        TransactionResponse result = transactionService.withdraw(cash(1L, "500.00"), null);

        // phí rút 0.1% * 500 = 0.50
        assertThat(result.getFee()).isEqualByComparingTo("0.50");
        assertThat(account.getBalance()).isEqualByComparingTo("499.50");
    }

    @Test
    void withdraw_whole_balance_when_fee_does_not_fit_is_rejected() {
        AccountEntity account = account(1L, "1000.00", "5000");
        lockReturns(account);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transactionService.withdraw(cash(1L, "1000.00"), null));

        assertEquals(MessageErrorTransaction.INSUFFICIENT_BALANCE, ex.getMessage());
        assertThat(account.getBalance()).isEqualByComparingTo("1000.00");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void withdraw_over_transaction_limit_is_rejected() {
        AccountEntity account = account(1L, "10000", "1000");
        lockReturns(account);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transactionService.withdraw(cash(1L, "1000.01"), null));

        assertEquals(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT, ex.getMessage());
        assertThat(account.getBalance()).isEqualByComparingTo("10000");
    }

    @Test
    void withdraw_over_customer_type_limit_is_rejected() {
        AccountEntity account = account(1L, "10000", "5000");
        account.getCustomer().getCustomerType().setTransactionLimit(new BigDecimal("1000"));
        lockReturns(account);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transactionService.withdraw(cash(1L, "1000.01"), null));

        assertEquals(MessageErrorTransaction.EXCEEDS_CUSTOMER_TYPE_LIMIT, ex.getMessage());
        assertThat(account.getBalance()).isEqualByComparingTo("10000");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void withdraw_exactly_at_limit_is_allowed() {
        AccountEntity account = account(1L, "10000", "1000");
        lockReturns(account);
        saveReturnsArgument();

        transactionService.withdraw(cash(1L, "1000"), null);

        assertThat(account.getBalance()).isEqualByComparingTo("8999.00");
    }

    @Test
    void get_by_id_not_found() {
        when(transactionRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> transactionService.getById(99L, null));

        assertEquals(MessageErrorTransaction.NOT_FOUND_ID, ex.getMessage());
    }

    @Test
    void get_all_rejects_inverted_amount_range() {
        TransactionSearchQuery query = new TransactionSearchQuery(null, null, BigDecimal.TEN, BigDecimal.ONE,
                null, null);
        CommonPaginationQuery pagination = new CommonPaginationQuery(null, null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> transactionService.getAll(query, pagination, null));

        assertEquals(MessageErrorTransaction.INVALID_AMOUNT_RANGE, ex.getMessage());
    }

    private void lockReturns(AccountEntity account) {
        when(accountRepository.findByIdForUpdate(account.getId())).thenReturn(Optional.of(account));
    }

    private void saveReturnsArgument() {
        when(transactionRepository.save(any(TransactionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static AccountEntity account(Long id, String balance, String limit) {
        AccountEntity account = new AccountEntity();
        account.setId(id);
        account.setAccountStatus(AccountStatusEnum.ACTIVE);
        account.setBalance(new BigDecimal(balance));
        account.setTransactionLimit(new BigDecimal(limit));
        account.setCustomer(individualCustomer());
        return account;
    }

    private static CustomerEntity individualCustomer() {
        CustomerEntity customer = new CustomerEntity();
        customer.setCustomerType(
                new CustomerTypeEntity("INDIVIDUAL", "Khách hàng Cá nhân", new BigDecimal("500000000")));
        return customer;
    }

    private static CashTransactionRequest cash(Long accountId, String amount) {
        return new CashTransactionRequest(accountId, new BigDecimal(amount), "ATM Q1");
    }
}
