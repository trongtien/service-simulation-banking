package com.site.corebanking.account.services.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.site.corebanking.account.constants.MessageErrorAccount;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.mapper.AccountMapper;
import com.site.corebanking.account.mapper.AccountStatusHistoryMapper;
import com.site.corebanking.account.services.UserAccountService;
import com.site.corebanking.core.constants.MessageResponseCommon;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.UserEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.exception.ResourceNotFoundException;
import com.site.corebanking.core.exception.UnauthorizedException;
import com.site.corebanking.core.exception.UnprocessableEntityException;
import com.site.corebanking.core.repositories.AccountRepository;
import com.site.corebanking.core.repositories.AccountStatusHistoryRepository;
import com.site.corebanking.core.repositories.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserAccountServiceImpl implements UserAccountService {

    private final AccountRepository accountRepository;
    private final AccountStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final AccountMapper accountMapper;
    private final AccountStatusHistoryMapper statusHistoryMapper;

    @Override
    @Transactional
    public AccountResponse lock(Long accountId, String reason, String username) {
        UserEntity user = findUser(username);
        AccountEntity account = lockOwnOpenAccount(accountId, user);

        if (account.getAccountStatus() != AccountStatusEnum.LOCKED) {
            changeStatus(account, AccountStatusEnum.LOCKED, reason, user);
        }
        return accountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public AccountResponse unlock(Long accountId, String reason, String username) {
        UserEntity user = findUser(username);
        AccountEntity account = lockOwnOpenAccount(accountId, user);

        if (account.getAccountStatus() != AccountStatusEnum.ACTIVE) {
            requireLockedByUser(account);
            changeStatus(account, AccountStatusEnum.ACTIVE, reason, user);
        }
        return accountMapper.toResponse(account);
    }

    private UserEntity findUser(String username) {
        return userRepository.findActiveByUsername(username)
                .orElseThrow(() -> new UnauthorizedException(MessageResponseCommon.RESPONSE_UNAUTHORIZED));
    }

    private AccountEntity lockOwnOpenAccount(Long accountId, UserEntity user) {
        AccountEntity account = accountRepository.findByIdForUpdate(accountId)
                .filter(found -> found.getCustomer().getCusNo().equals(user.getCustomer().getCusNo()))
                .orElseThrow(() -> new ResourceNotFoundException(MessageErrorAccount.NOT_FOUND_ID));

        if (account.getAccountStatus() == AccountStatusEnum.CLOSED) {
            throw new UnprocessableEntityException(MessageErrorAccount.ACCOUNT_CLOSED);
        }
        return account;
    }

    // Tài khoản đang LOCKED nên dòng lịch sử mới nhất chính là lần khóa. Không có lịch sử thì coi như admin khóa
    private void requireLockedByUser(AccountEntity account) {
        boolean lockedByUser = statusHistoryRepository.findFirstByAccountIdOrderByIdDesc(account.getId())
                .map(lastChange -> lastChange.getUser() != null)
                .orElse(false);
        if (!lockedByUser) {
            throw new UnprocessableEntityException(MessageErrorAccount.LOCKED_BY_BANK);
        }
    }

    private void changeStatus(AccountEntity account, AccountStatusEnum newStatus, String reason, UserEntity user) {
        statusHistoryRepository.save(statusHistoryMapper.toEntity(account, newStatus, reason.trim(), user));
        account.setAccountStatus(newStatus);
    }
}
