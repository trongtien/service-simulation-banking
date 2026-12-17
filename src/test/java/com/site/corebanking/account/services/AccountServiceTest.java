package com.site.corebanking.account.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.mapper.AccountMapper;
import com.site.corebanking.account.mapper.AccountStatusHistoryMapper;
import com.site.corebanking.account.services.impl.AccountServiceImpl;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.AccountStatusHistoryEntity;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.AdminStatusEnum;
import com.site.corebanking.core.exception.BusinessException;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.AccountStatusHistoryRepository;
import com.site.corebanking.core.repositories.AdminRepository;
import com.site.corebanking.core.repositories.CustomerRepository;
import com.site.corebanking.core.security.SessionRevokeService;
import com.site.corebanking.core.utils.CommonPaginationQuery;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    private static final String CUS_NO = "791234567890";
    private static final String ADMIN = "admin";
    private static final String REASON = "Khach hang yeu cau";

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountStatusHistoryRepository statusHistoryRepository;

    @Mock
    private AdminRepository adminRepository;

    @Mock
    private SessionRevokeService sessionRevokeService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Spy
    private AccountMapper accountMapper;

    @Spy
    private AccountStatusHistoryMapper statusHistoryMapper;

    @InjectMocks
    private AccountServiceImpl accountService;

    @Test
    void create_opens_active_account_with_zero_balance() {
        CustomerEntity customer = customer();
        when(customerRepository.findActiveByCusNoForUpdate(CUS_NO)).thenReturn(Optional.of(customer));
        when(accountRepository.save(any(AccountEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse result = accountService.create(new CreateAccountRequest(CUS_NO, new BigDecimal("5000000")));

        assertThat(result.getCusNo()).isEqualTo(CUS_NO);
        assertThat(result.getCustomerFullName()).isEqualTo("Nguyen Van A");
        assertThat(result.getBalance()).isEqualByComparingTo("0");
        assertThat(result.getTransactionLimit()).isEqualByComparingTo("5000000");
        assertThat(result.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
    }

    @Test
    void create_customer_not_found() {
        when(customerRepository.findActiveByCusNoForUpdate("799999999999")).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> accountService.create(new CreateAccountRequest("799999999999", BigDecimal.TEN)));

        assertEquals(MessageErrorCustomer.NOT_FOUND_CUS_NO, ex.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    void get_by_id_not_found() {
        when(accountRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> accountService.getById(99L, null));

        assertEquals(MessageErrorAccount.NOT_FOUND_ID, ex.getMessage());
    }

    @Test
    void update_changes_limit_and_status_under_row_lock() {
        AccountEntity account = account(AccountStatusEnum.ACTIVE, "100");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        AdminEntity admin = activeAdmin();

        AccountResponse result = accountService.update(1L,
                new UpdateAccountRequest(new BigDecimal("2000"), AccountStatusEnum.LOCKED, "  Nghi ngo gian lan "), ADMIN);

        assertThat(result.getAccountStatus()).isEqualTo(AccountStatusEnum.LOCKED);
        assertThat(result.getTransactionLimit()).isEqualByComparingTo("2000");
        assertThat(result.getBalance()).isEqualByComparingTo("100");
        assertHistory(account, AccountStatusEnum.ACTIVE, AccountStatusEnum.LOCKED, "Nghi ngo gian lan", admin);
    }

    @Test
    void update_limit_only_needs_no_reason_and_writes_no_history() {
        AccountEntity account = account(AccountStatusEnum.ACTIVE, "100");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        accountService.update(1L, new UpdateAccountRequest(new BigDecimal("2000"), AccountStatusEnum.ACTIVE, null),
                ADMIN);

        assertThat(account.getTransactionLimit()).isEqualByComparingTo("2000");
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void update_status_without_reason_is_rejected() {
        AccountEntity account = account(AccountStatusEnum.ACTIVE, "100");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.update(1L,
                new UpdateAccountRequest(new BigDecimal("2000"), AccountStatusEnum.LOCKED, "  "), ADMIN));

        assertEquals(MessageErrorAccount.STATUS_REASON_REQUIRED, ex.getMessage());
        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
        assertThat(account.getTransactionLimit()).isEqualByComparingTo("1000");
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void update_status_by_inactive_admin_is_rejected() {
        AccountEntity account = account(AccountStatusEnum.ACTIVE, "100");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        when(adminRepository.findByUsernameAndAdminStatus(ADMIN, AdminStatusEnum.ACTIVE)).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> accountService.update(1L,
                new UpdateAccountRequest(BigDecimal.TEN, AccountStatusEnum.LOCKED, REASON), ADMIN));

        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void update_closed_account_is_rejected() {
        AccountEntity account = account(AccountStatusEnum.CLOSED, "0");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> accountService.update(1L,
                        new UpdateAccountRequest(BigDecimal.TEN, AccountStatusEnum.ACTIVE, REASON), ADMIN));

        assertEquals(MessageErrorAccount.ACCOUNT_CLOSED, ex.getMessage());
        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.CLOSED);
    }

    @Test
    void update_not_found() {
        when(accountRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> accountService.update(99L,
                        new UpdateAccountRequest(BigDecimal.TEN, AccountStatusEnum.ACTIVE, REASON), ADMIN));
    }

    @Test
    void close_with_zero_balance() {
        AccountEntity account = account(AccountStatusEnum.LOCKED, "0.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        AdminEntity admin = activeAdmin();

        accountService.close(1L, REASON, ADMIN);

        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.CLOSED);
        assertHistory(account, AccountStatusEnum.LOCKED, AccountStatusEnum.CLOSED, REASON, admin);
    }

    @Test
    void close_with_remaining_balance_is_rejected() {
        AccountEntity account = account(AccountStatusEnum.ACTIVE, "0.01");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        UnprocessableEntityException ex = assertThrows(UnprocessableEntityException.class,
                () -> accountService.close(1L, REASON, ADMIN));

        assertEquals(MessageErrorAccount.CLOSE_NON_ZERO_BALANCE, ex.getMessage());
        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.ACTIVE);
    }

    @Test
    void close_already_closed_is_no_op() {
        AccountEntity account = account(AccountStatusEnum.CLOSED, "0");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        accountService.close(1L, REASON, ADMIN);

        assertThat(account.getAccountStatus()).isEqualTo(AccountStatusEnum.CLOSED);
        verify(statusHistoryRepository, never()).save(any());
    }

    @Test
    void get_status_history_account_not_found() {
        when(accountRepository.existsById(99L)).thenReturn(false);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> accountService.getStatusHistory(99L, new CommonPaginationQuery(null, null)));

        assertEquals(MessageErrorAccount.NOT_FOUND_ID, ex.getMessage());
    }

    @Test
    void get_all_rejects_inverted_balance_range() {
        AccountSearchQuery query = new AccountSearchQuery(null, null, new BigDecimal("100"), BigDecimal.ONE,
                null, null);
        CommonPaginationQuery pagination = new CommonPaginationQuery(null, null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> accountService.getAll(query, pagination, null));

        assertEquals(MessageErrorAccount.INVALID_BALANCE_RANGE, ex.getMessage());
    }

    private AdminEntity activeAdmin() {
        AdminEntity admin = new AdminEntity();
        admin.setUsername(ADMIN);
        when(adminRepository.findByUsernameAndAdminStatus(ADMIN, AdminStatusEnum.ACTIVE))
                .thenReturn(Optional.of(admin));
        return admin;
    }

    private void assertHistory(AccountEntity account, AccountStatusEnum oldStatus, AccountStatusEnum newStatus,
            String reason, AdminEntity admin) {
        ArgumentCaptor<AccountStatusHistoryEntity> saved = ArgumentCaptor.forClass(AccountStatusHistoryEntity.class);
        verify(statusHistoryRepository).save(saved.capture());
        assertThat(saved.getValue().getAccount()).isSameAs(account);
        assertThat(saved.getValue().getOldStatus()).isEqualTo(oldStatus);
        assertThat(saved.getValue().getNewStatus()).isEqualTo(newStatus);
        assertThat(saved.getValue().getReason()).isEqualTo(reason);
        assertThat(saved.getValue().getAdmin()).isSameAs(admin);
    }

    private static CustomerEntity customer() {
        CustomerEntity customer = new CustomerEntity();
        customer.setId(1L);
        customer.setCusNo(CUS_NO);
        customer.setFullName("Nguyen Van A");
        return customer;
    }

    private static AccountEntity account(AccountStatusEnum status, String balance) {
        AccountEntity account = new AccountEntity();
        account.setId(1L);
        account.setCustomer(customer());
        account.setAccountStatus(status);
        account.setBalance(new BigDecimal(balance));
        account.setTransactionLimit(new BigDecimal("1000"));
        return account;
    }
}
