package com.site.corebanking.account.services.impl;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.constants.MessageErrorCustomer;
import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.mapper.AccountMapper;
import com.site.corebanking.account.services.AccountService;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.CustomerEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.CustomerRepository;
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
    private final AccountMapper accountMapper;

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
    public AccountResponse getById(Long accountId) {
        return accountRepository.findById(accountId)
                .map(accountMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID));
    }

    @Override
    @Transactional
    public AccountResponse update(Long accountId, UpdateAccountRequest request) {
        AccountEntity account = lockAccount(accountId);

        changeStatus(account, request.accountStatus());
        account.setTransactionLimit(request.transactionLimit());

        return accountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public void close(Long accountId) {
        AccountEntity account = lockAccount(accountId);
        if (account.getAccountStatus() == AccountStatusEnum.CLOSED) {
            return;
        }

        changeStatus(account, AccountStatusEnum.CLOSED);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> getAll(AccountSearchQuery query, CommonPaginationQuery pagination) {
        RangeValidator.requireOrdered(query.minBalance(), query.maxBalance(),
                MessageErrorAccount.INVALID_BALANCE_RANGE);
        RangeValidator.requireOrdered(query.createdFrom(), query.createdTo(),
                MessageErrorAccount.INVALID_CREATED_RANGE);

        Specification<AccountEntity> filter = SpecificationBuilder.<AccountEntity>builder()
                .equal("customer.cusNo", query.cusNo())
                .equal("accountStatus", query.accountStatus())
                .between("balance", query.minBalance(), query.maxBalance())
                .betweenDates("createdAt", query.createdFrom(), query.createdTo())
                .build();

        return PageResponse.from(accountRepository
                .findAll(filter, pagination.toPageable())
                .map(accountMapper::toResponse));
    }

    private AccountEntity lockAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID));
    }

    // ACTIVE <-> LOCKED tự do; -> CLOSED chỉ khi số dư = 0; CLOSED là trạng thái
    private void changeStatus(AccountEntity account, AccountStatusEnum newStatus) {
        if (account.getAccountStatus() == AccountStatusEnum.CLOSED) {
            throw new UnprocessableEntityException(MessageErrorAccount.ACCOUNT_CLOSED);
        }

        if (newStatus == AccountStatusEnum.CLOSED && account.getBalance().signum() != 0) {
            throw new UnprocessableEntityException(MessageErrorAccount.CLOSE_NON_ZERO_BALANCE);
        }

        account.setAccountStatus(newStatus);
    }
}
