package com.site.corebanking.account.dto.responses;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.site.corebanking.core.enums.AccountStatusEnum;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AccountResponse {
    private Long id;
    private String cusNo;
    private String customerFullName;
    private BigDecimal balance;
    private BigDecimal transactionLimit;
    private AccountStatusEnum accountStatus;
    /** Ngày mở tài khoản. */
    private LocalDateTime createdAt;
}
