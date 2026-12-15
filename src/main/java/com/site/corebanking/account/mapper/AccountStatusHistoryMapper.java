package com.site.corebanking.account.mapper;

import org.springframework.stereotype.Component;

import com.site.corebanking.account.dto.responses.AccountStatusHistoryResponse;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.AccountStatusHistoryEntity;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;

@Component
public class AccountStatusHistoryMapper {
    /** Gọi trước khi đổi trạng thái: trạng thái cũ lấy từ chính tài khoản. */
    public AccountStatusHistoryEntity toEntity(AccountEntity account, AccountStatusEnum newStatus, String reason,
            AdminEntity changedBy) {
        AccountStatusHistoryEntity history = new AccountStatusHistoryEntity();
        history.setAccount(account);
        history.setOldStatus(account.getAccountStatus());
        history.setNewStatus(newStatus);
        history.setReason(reason);
        history.setChangedBy(changedBy);
        return history;
    }

    public AccountStatusHistoryResponse toResponse(AccountStatusHistoryEntity history) {
        return AccountStatusHistoryResponse.builder()
                .id(history.getId())
                .accountId(history.getAccount().getId())
                .oldStatus(history.getOldStatus())
                .newStatus(history.getNewStatus())
                .reason(history.getReason())
                .changedBy(history.getChangedBy().getUsername())
                .changedAt(history.getChangedAt())
                .build();
    }
}
