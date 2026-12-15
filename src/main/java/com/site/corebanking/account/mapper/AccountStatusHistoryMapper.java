package com.site.corebanking.account.mapper;

import org.springframework.stereotype.Component;

import com.site.corebanking.account.dto.responses.AccountStatusHistoryResponse;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.AccountStatusHistoryEntity;
import com.site.corebanking.core.entities.AdminEntity;
import com.site.corebanking.core.entities.UserEntity;
import com.site.corebanking.core.enums.AccountStatusEnum;
import com.site.corebanking.core.enums.RoleEnum;

@Component
public class AccountStatusHistoryMapper {
    /** Gọi trước khi đổi trạng thái: trạng thái cũ lấy từ chính tài khoản. */
    public AccountStatusHistoryEntity toEntity(AccountEntity account, AccountStatusEnum newStatus, String reason,
            AdminEntity admin) {
        AccountStatusHistoryEntity history = toEntity(account, newStatus, reason);
        history.setAdmin(admin);
        return history;
    }

    /** Gọi trước khi đổi trạng thái: trạng thái cũ lấy từ chính tài khoản. */
    public AccountStatusHistoryEntity toEntity(AccountEntity account, AccountStatusEnum newStatus, String reason,
            UserEntity user) {
        AccountStatusHistoryEntity history = toEntity(account, newStatus, reason);
        history.setUser(user);
        return history;
    }

    private AccountStatusHistoryEntity toEntity(AccountEntity account, AccountStatusEnum newStatus, String reason) {
        AccountStatusHistoryEntity history = new AccountStatusHistoryEntity();
        history.setAccount(account);
        history.setOldStatus(account.getAccountStatus());
        history.setNewStatus(newStatus);
        history.setReason(reason);
        return history;
    }

    public AccountStatusHistoryResponse toResponse(AccountStatusHistoryEntity history) {
        boolean byAdmin = history.getAdmin() != null;
        return AccountStatusHistoryResponse.builder()
                .id(history.getId())
                .accountId(history.getAccount().getId())
                .oldStatus(history.getOldStatus())
                .newStatus(history.getNewStatus())
                .reason(history.getReason())
                .changedByRole(byAdmin ? RoleEnum.ADMIN : RoleEnum.USER)
                .changedBy(byAdmin ? history.getAdmin().getUsername() : history.getUser().getUsername())
                .changedAt(history.getChangedAt())
                .build();
    }
}
