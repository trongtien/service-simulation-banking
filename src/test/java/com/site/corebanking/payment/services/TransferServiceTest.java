package com.site.corebanking.payment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.CustomerTypeEntity;
import com.site.corebanking.core.entities.TransactionEntity;
import com.site.corebanking.core.entities.TransferEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.TransactionRepository;
import com.site.corebanking.core.repositories.TransferRepository;
import com.site.corebanking.core.services.TransactionFreeService;
import com.site.corebanking.payment.constants.MessageErrorTransaction;
import com.site.corebanking.payment.dto.requests.TransferRequest;
import com.site.corebanking.payment.dto.responses.TransferResponse;
import com.site.corebanking.payment.mapper.TransactionMapper;
import com.site.corebanking.payment.mapper.TransferMapper;
import com.site.corebanking.payment.services.impl.TransactionLimitValidateImplService;
import com.site.corebanking.payment.services.impl.TransferServiceImpl;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {
    @Mock
    private TransferRepository transferRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private TransferServiceImpl transferService;

    @BeforeEach
    void setUp() {
        AccountLedger ledger = new AccountLedger(accountRepository, transactionRepository,
                new TransactionMapper(),
                new TransactionFreeService(), event -> {
                }, new TransactionLimitValidateImplService());
        transferService = new TransferServiceImpl(transferRepository, accountRepository, ledger, new TransferMapper());
    }

    @Test
    void transfer_posts_both_legs_and_saves_the_transfer() {
        AccountEntity source = account(1L, "1000.00", "1000");
        AccountEntity destination = account(2L, "0.00", "1000");
        lockReturns(source);
        lockReturns(destination);
        transactionSaveAssignsIds();
        when(transferRepository.save(any(TransferEntity.class))).thenAnswer(invocation -> {
            TransferEntity transfer = invocation.getArgument(0);
            transfer.setId(10L);
            return transfer;
        });

        TransferResponse result = transferService.transfer(transfer(1L, 2L, "200.00"), null);

        // phí chuyển 0.05% * 200 = 0.10, bên chuyển trả
        assertThat(source.getBalance()).isEqualByComparingTo("799.90");
        assertThat(destination.getBalance()).isEqualByComparingTo("200.00");
        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.fee()).isEqualByComparingTo("0.10");
        assertThat(result.outgoingTransactionId()).isEqualTo(1L);
        assertThat(result.incomingTransactionId()).isEqualTo(2L);
    }

    @Test
    void transfer_to_same_account_is_bad_request() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> transferService.transfer(transfer(1L, 1L, "10"), null));

        assertEquals(MessageErrorTransaction.SAME_ACCOUNT_TRANSFER, ex.getMessage());
        verifyNoInteractions(accountRepository, transactionRepository, transferRepository);
    }

    @Test
    void transfer_locks_lower_account_id_first_to_avoid_deadlock() {
        lockReturns(account(5L, "1000", "1000"));
        lockReturns(account(3L, "0", "1000"));
        transactionSaveAssignsIds();
        when(transferRepository.save(any(TransferEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        transferService.transfer(transfer(5L, 3L, "10"), null);

        InOrder order = inOrder(accountRepository);
        order.verify(accountRepository).findByIdForUpdate(3L);
        order.verify(accountRepository).findByIdForUpdate(5L);
    }

    @Test
    void transfer_with_insufficient_balance_is_rejected() {
        AccountEntity source = account(1L, "100", "1000");
        lockReturns(source);
        lockReturns(account(2L, "0", "1000"));

        // số dư 100 < 100 + phí 0.05
        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transferService.transfer(transfer(1L, 2L, "100"), null));

        assertEquals(MessageErrorTransaction.INSUFFICIENT_BALANCE, ex.getMessage());
        assertThat(source.getBalance()).isEqualByComparingTo("100");
        verifyNoInteractions(transactionRepository, transferRepository);
    }

    @Test
    void transfer_over_transaction_limit_is_rejected() {
        lockReturns(account(1L, "10000", "1000"));
        lockReturns(account(2L, "0", "1000"));

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transferService.transfer(transfer(1L, 2L, "1000.01"), null));

        assertEquals(MessageErrorTransaction.EXCEEDS_TRANSACTION_LIMIT, ex.getMessage());
        verifyNoInteractions(transactionRepository, transferRepository);
    }

    @Test
    void transfer_from_locked_source_is_rejected() {
        AccountEntity source = account(1L, "1000", "1000");
        source.setAccountStatus(AccountStatusEnum.LOCKED);
        lockReturns(source);
        lockReturns(account(2L, "0", "1000"));

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transferService.transfer(transfer(1L, 2L, "10"), null));

        assertEquals(MessageErrorTransaction.SOURCE_ACCOUNT_NOT_ACTIVE, ex.getMessage());
        verifyNoInteractions(transactionRepository, transferRepository);
    }

    @Test
    void transfer_to_closed_destination_is_rejected() {
        AccountEntity source = account(1L, "1000", "1000");
        AccountEntity destination = account(2L, "0", "1000");
        destination.setAccountStatus(AccountStatusEnum.CLOSED);
        lockReturns(source);
        lockReturns(destination);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> transferService.transfer(transfer(1L, 2L, "10"), null));

        assertEquals(MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_ACTIVE, ex.getMessage());
        assertThat(source.getBalance()).isEqualByComparingTo("1000");
        verifyNoInteractions(transactionRepository, transferRepository);
    }

    @Test
    void transfer_source_not_found() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> transferService.transfer(transfer(1L, 2L, "10"), null));

        assertEquals(MessageErrorTransaction.SOURCE_ACCOUNT_NOT_FOUND, ex.getMessage());
    }

    @Test
    void transfer_destination_not_found() {
        lockReturns(account(1L, "1000", "1000"));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> transferService.transfer(transfer(1L, 2L, "10"), null));

        assertEquals(MessageErrorTransaction.DESTINATION_ACCOUNT_NOT_FOUND, ex.getMessage());
        verifyNoInteractions(transactionRepository, transferRepository);
    }

    @Test
    void get_by_id_not_found() {
        when(transferRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> transferService.getById(99L, null));

        assertEquals(MessageErrorTransaction.TRANSFER_NOT_FOUND, ex.getMessage());
    }

    private void lockReturns(AccountEntity account) {
        when(accountRepository.findByIdForUpdate(account.getId())).thenReturn(Optional.of(account));
    }

    // Giả lập IDENTITY: bút toán được gán id 1, 2... theo thứ tự ghi
    private void transactionSaveAssignsIds() {
        AtomicLong ids = new AtomicLong();
        when(transactionRepository.save(any(TransactionEntity.class))).thenAnswer(invocation -> {
            TransactionEntity transaction = invocation.getArgument(0);
            transaction.setId(ids.incrementAndGet());
            return transaction;
        });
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

    private static TransferRequest transfer(Long from, Long to, String amount) {
        return new TransferRequest(from, to, new BigDecimal(amount), "Mobile banking");
    }
}
