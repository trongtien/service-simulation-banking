package com.site.corebanking.account.dto.responses;

import java.time.LocalDateTime;

import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.RoleEnum;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AccountStatusHistoryResponse {
    private Long id;
    private Long accountId;
    private AccountStatusEnum oldStatus;
    private AccountStatusEnum newStatus;
    private String reason;
    /** ADMIN: changedBy là username của admin; USER: username của khách hàng. */
    private RoleEnum changedByRole;
    private String changedBy;
    private LocalDateTime changedAt;
}
