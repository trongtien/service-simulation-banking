package com.site.corebanking.account.constants;

public interface MessageErrorAccount {
    String NOT_FOUND_ID = "Account ID not found";
    String ACCOUNT_CLOSED = "Account is closed and can no longer be changed";
    String CLOSE_NON_ZERO_BALANCE = "Account balance must be zero before closing";
    String STATUS_REASON_REQUIRED = "statusReason: Reason is required when the account status changes";
    String LOCKED_BY_BANK = "Account was locked by the bank and can only be unlocked by the bank";
    String INVALID_BALANCE_RANGE = "minBalance must be less than or equal to maxBalance";
    String INVALID_CREATED_RANGE = "createdFrom must be before or equal to createdTo";
}
