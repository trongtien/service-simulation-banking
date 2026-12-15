package com.site.corebanking.account.mapper;

import org.springframework.stereotype.Component;

import com.site.corebanking.account.dto.requests.CreateAccountRequest;
import com.site.corebanking.account.dto.responses.AccountResponse;
import com.site.corebanking.core.entities.AccountEntity;
import com.site.corebanking.core.entities.CustomerEntity;

@Component
public class AccountMapper {
    public AccountEntity toEntity(CreateAccountRequest request, CustomerEntity customer) {
        AccountEntity account = new AccountEntity();
        account.setCustomer(customer);
        account.setTransactionLimit(request.transactionLimit());
        return account;
    }

    public AccountResponse toResponse(AccountEntity account) {
        return AccountResponse.builder()
                .id(account.getId())
                .cusNo(account.getCustomer().getCusNo())
                .customerFullName(account.getCustomer().getFullName())
                .balance(account.getBalance())
                .transactionLimit(account.getTransactionLimit())
                .accountStatus(account.getAccountStatus())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
