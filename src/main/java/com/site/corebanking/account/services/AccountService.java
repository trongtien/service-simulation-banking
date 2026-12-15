package com.site.corebanking.account.services;

import com.site.corebanking.account.dto.query.AccountSearchQuery;
import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.requests.UpdateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.core.utils.CommonPaginationQuery;
import com.site.corebanking.core.utils.PageResponse;

/**
 * Trả về DTO (map ngay trong transaction) vì response cần tên khách hàng (quan hệ LAZY)
 * mà open-in-view đang tắt.
 */
public interface AccountService {
    AccountResponse create(CreateAccountRequest request);

    AccountResponse getById(Long accountId);

    AccountResponse update(Long accountId, UpdateAccountRequest request);

    /** Xóa mềm: chuyển trạng thái sang CLOSED; tài khoản và lịch sử giao dịch vẫn được giữ lại. */
    void close(Long accountId);

    PageResponse<AccountResponse> getAll(AccountSearchQuery query, CommonPaginationQuery pagination);
}
