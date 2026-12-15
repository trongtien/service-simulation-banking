package com.site.corebanking.account.services;

import com.site.corebanking.account.dto.responses.AccountResponse;

/** Thao tác của khách hàng trên tài khoản của chính mình. Tài khoản của người khác coi như không tồn tại. */
public interface UserAccountService {
    /** Tài khoản đang bị khóa sẵn thì không làm gì. */
    AccountResponse lock(Long accountId, String reason, String username);

    /** Chỉ mở được khi lần khóa gần nhất do chính khách hàng thực hiện, không mở được khóa của admin. */
    AccountResponse unlock(Long accountId, String reason, String username);
}
