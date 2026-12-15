package com.site.corebanking.account.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.mapper.AccountMapper;
import com.site.corebanking.account.mapper.AccountStatusHistoryMapper;
import com.site.corebanking.account.services.impl.UserAccountServiceImpl;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.AccountStatusHistoryEntity;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.entities.UserEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.AccountStatusHistoryRepository;
import com.site.corebanking.core.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserAccountServiceTest {
    private static final String USERNAME = "nguyenvana";
    private static final String REASON = "Mat dien thoai";

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AccountStatusHistoryRepository statusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private AccountMapper accountMapper;

    @Spy
    private AccountStatusHistoryMapper statusHistoryMapper;

    @InjectMocks
    private UserAccountServiceImpl userAccountService;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setUsername(USERNAME);
        user.setCustomer(customer("791234567890"));
    }

    @Test
    void lock_records_user_as_actor() {
        AccountEntity account = givenAccount("791234567890", AccountStatusEnum.ACTIVE);

        assertThat(userAccountService.lock(1L, " " + REASON + " ", USERNAME).getAccountStatus())
                .isEqualTo(AccountStatusEnum.LOCKED);

        AccountStatusHistoryEntity saved = savedHistory();
        assertThat(saved.getAccount()).isSameAs(account);
        assertThat(saved.getOldStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
        assertThat(saved.getNewStatus()).isEqualTo(AccountStatusEnum.LOCKED);
        assertThat(saved.getReason()).isEqualTo(REASON);
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getAdmin()).isNull();
    }

    @Test
    void lock_locked_account_is_no_op() {
        givenAccount("791234567890", AccountStatusEnum.LOCKED);

        userAccountService.lock(1L, REASON, USERNAME);

        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void unlock_own_lock() {
        AccountEntity account = givenAccount("791234567890", AccountStatusEnum.LOCKED);
        AccountStatusHistoryEntity lastLock = new AccountStatusHistoryEntity();
        lastLock.setUser(user);
        when(statusHistoryRepository.findFirstByAccountIdOrderByIdDesc(1L)).thenReturn(Optional.of(lastLock));

        userAccountService.unlock(1L, REASON, USERNAME);

        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
        assertThat(savedHistory().getUser()).isSameAs(user);
    }

    @Test
    void unlock_admin_lock_is_rejected() {
        AccountEntity account = givenAccount("791234567890", AccountStatusEnum.LOCKED);
        AccountStatusHistoryEntity lastLock = new AccountStatusHistoryEntity();
        lastLock.setAdmin(new AdminEntity());
        when(statusHistoryRepository.findFirstByAccountIdOrderByIdDesc(1L)).thenReturn(Optional.of(lastLock));

        assertUnlockRejected(account);
    }

    @Test
    void unlock_without_history_is_rejected() {
        AccountEntity account = givenAccount("791234567890", AccountStatusEnum.LOCKED);
        when(statusHistoryRepository.findFirstByAccountIdOrderByIdDesc(1L)).thenReturn(Optional.empty());

        assertUnlockRejected(account);
    }

    @Test
    void unlock_active_account_is_no_op() {
        givenAccount("791234567890", AccountStatusEnum.ACTIVE);

        userAccountService.unlock(1L, REASON, USERNAME);

        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void closed_account_is_rejected() {
        givenAccount("791234567890", AccountStatusEnum.CLOSED);

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> userAccountService.lock(1L, REASON, USERNAME));

        assertEquals(MessageErrorAccount.ACCOUNT_CLOSED, ex.getMessage());
    }

    @Test
    void account_of_another_customer_looks_like_not_found() {
        AccountEntity account = givenAccount("799999999999", AccountStatusEnum.ACTIVE);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> userAccountService.lock(1L, REASON, USERNAME));

        assertEquals(MessageErrorAccount.NOT_FOUND_ID, ex.getMessage());
        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
    }

    @Test
    void unknown_user_is_unauthorized() {
        when(userRepository.findActiveByUsername(USERNAME)).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> userAccountService.lock(1L, REASON, USERNAME));
    }

    private void assertUnlockRejected(AccountEntity account) {
        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> userAccountService.unlock(1L, REASON, USERNAME));

        assertEquals(MessageErrorAccount.LOCKED_BY_BANK, ex.getMessage());
        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.LOCKED);
        verify(statusHistoryRepository, never()).save(any());
    }

    private AccountStatusHistoryEntity savedHistory() {
        ArgumentCaptor<AccountStatusHistoryEntity> saved = ArgumentCaptor.forClass(AccountStatusHistoryEntity.class);
        verify(statusHistoryRepository).save(saved.capture());
        return saved.getValue();
    }

    private AccountEntity givenAccount(String ownerCusNo, AccountStatusEnum status) {
        AccountEntity account = new AccountEntity();
        account.setId(1L);
        account.setCustomer(customer(ownerCusNo));
        account.setAccountStatus(status);
        when(userRepository.findActiveByUsername(USERNAME)).thenReturn(Optional.of(user));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        return account;
    }

    private static CustomerEntity customer(String cusNo) {
        CustomerEntity customer = new CustomerEntity();
        customer.setCusNo(cusNo);
        return customer;
    }
}
