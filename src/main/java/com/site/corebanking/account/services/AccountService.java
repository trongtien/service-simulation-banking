package com.site.corebanking.account.services;

import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.account.dto.responses.AccountStatusHistoryResponse;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;

public interface AccountService {
    AccountResponse create(CreateAccountRequest request);

    AccountResponse getById(Long accountId, String ownerCusNo);

    AccountResponse update(Long accountId, UpdateAccountRequest request, String adminUsername);

    void close(Long accountId, String reason, String adminUsername);

    PageResponse<AccountResponse> getAll(AccountSearchQuery query, CommonPaginationQuery pagination,
            String ownerCusNo);

    PageResponse<AccountStatusHistoryResponse> getStatusHistory(Long accountId, CommonPaginationQuery pagination);
}
