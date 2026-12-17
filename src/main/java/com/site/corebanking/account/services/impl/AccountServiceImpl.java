package com.site.corebanking.account.services.impl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.dto.responses.AccountStatusHistoryResponse;
import com.site.corebanking.account.mapper.AccountMapper;
import com.site.corebanking.account.mapper.AccountStatusHistoryMapper;
import com.site.corebanking.account.services.AccountService;
import com.site.corebanking.auth.constants.CacheKeyCustomer;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.entities.AccountEntity;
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
import com.site.corebanking.core.services.SpecificationBuilder;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;
import com.site.corebanking.core.utils.RangeValidator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AccountStatusHistoryRepository statusHistoryRepository;
    private final AdminRepository adminRepository;
    private final SessionRevokeService sessionRevokeService;
    private final ApplicationEventPublisher eventPublisher;
    private final AccountMapper accountMapper;
    private final AccountStatusHistoryMapper statusHistoryMapper;

    @Override
    @Transactional
    public AccountResponse create(CreateAccountRequest request) {
        CustomerEntity customer = customerRepository.findActiveByCusNoForUpdate(request.cusNo())
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorCustomer.NOT_FOUND_CUS_NO));

        AccountEntity saved = accountRepository.save(accountMapper.toEntity(request, customer));
        return accountMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getById(Long accountId, String ownerCusNo) {
        return accountRepository.findById(accountId)
                .filter(account -> ownerCusNo == null || ownerCusNo.equals(account.getCustomer().getCusNo()))
                .map(accountMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID));
    }

    @Override
    @Transactional
    public AccountResponse update(Long accountId, UpdateAccountRequest request, String adminUsername) {
        AccountEntity account = lockAccount(accountId);

        changeStatus(account, request.accountStatus(), request.statusReason(), adminUsername);
        account.setTransactionLimit(request.transactionLimit());

        return accountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public void close(Long accountId, String reason, String adminUsername) {
        AccountEntity account = lockAccount(accountId);
        if (account.getAccountStatus() == AccountStatusEnum.CLOSED) {
            return;
        }

        changeStatus(account, AccountStatusEnum.CLOSED, reason, adminUsername);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> getAll(AccountSearchQuery query, CommonPaginationQuery pagination,
            String ownerCusNo) {
        RangeValidator.requireOrdered(query.minBalance(), query.maxBalance(),
                MessageErrorAccount.INVALID_BALANCE_RANGE);
        RangeValidator.requireOrdered(query.createdFrom(), query.createdTo(),
                MessageErrorAccount.INVALID_CREATED_RANGE);

        Specification<AccountEntity> filter = SpecificationBuilder.<AccountEntity>builder()
                .equal("customer.cusNo", ownerCusNo)
                .equal("customer.cusNo", query.cusNo())
                .equal("accountStatus", query.accountStatus())
                .between("balance", query.minBalance(), query.maxBalance())
                .betweenDates("createdAt", query.createdFrom(), query.createdTo())
                .build();

        return PageResponse.from(accountRepository
                .findAll(filter, pagination.toPageable())
                .map(accountMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountStatusHistoryResponse> getStatusHistory(Long accountId,
            CommonPaginationQuery pagination) {
        if (!accountRepository.existsById(accountId)) {
            throw new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID);
        }

        return PageResponse.from(statusHistoryRepository
                .findByAccountId(accountId, pagination.toPageable())
                .map(statusHistoryMapper::toResponse));
    }

    private AccountEntity lockAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID));
    }

    // ACTIVE <-> LOCKED tự do; -> CLOSED chỉ khi số dư = 0; CLOSED là trạng thái
    private void changeStatus(AccountEntity account, AccountStatusEnum newStatus, String reason,
            String adminUsername) {
        if (account.getAccountStatus() == AccountStatusEnum.CLOSED) {
            throw new UnprocessableEntityException(MessageErrorAccount.ACCOUNT_CLOSED);
        }

        if (newStatus == account.getAccountStatus()) {
            return;
        }

        if (!StringUtils.hasText(reason)) {
            throw new BusinessException(MessageErrorAccount.STATUS_REASON_REQUIRED);
        }

        if (newStatus == AccountStatusEnum.CLOSED && account.getBalance().signum() != 0) {
            throw new UnprocessableEntityException(MessageErrorAccount.CLOSE_NON_ZERO_BALANCE);
        }

        AdminEntity admin = adminRepository.findByUsernameAndAdminStatus(adminUsername, AdminStatusEnum.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException(MessageResponseCommon.RESPONSE_UNAUTHORIZED));
        statusHistoryRepository.save(statusHistoryMapper.toEntity(account, newStatus, reason.trim(), admin));
        account.setAccountStatus(newStatus);

        String cusNo = account.getCustomer().getCusNo();
        if (newStatus == AccountStatusEnum.LOCKED) {
            sessionRevokeService.revokeCustomerSessions(cusNo);
        }
        // Khóa hoặc mở khóa đều xóa profile đang lưu trong Redis
        if (newStatus != AccountStatusEnum.CLOSED) {
            eventPublisher.publishEvent(new CacheKeyCustomer.ProfileChangeEvent(cusNo));
        }
    }
}
