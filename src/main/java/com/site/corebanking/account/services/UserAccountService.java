package com.site.corebanking.account.services;

import com.site.corebanking.account.dto.responses.AccountResponse;

public interface UserAccountService {
    AccountResponse lock(Long accountId, String reason, String username);

    AccountResponse unlock(Long accountId, String reason, String username);
}
