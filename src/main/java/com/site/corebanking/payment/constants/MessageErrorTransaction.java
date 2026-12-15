package com.site.corebanking.payment.constants;

public interface MessageErrorTransaction {
    String EXCEEDS_CUSTOMER_TYPE_LIMIT = "Amount exceeds the transaction limit of the customer type";
    String NOT_FOUND_ID = "Transaction ID not found";
    String ACCOUNT_NOT_FOUND = "Account ID not found";
    String TRANSFER_NOT_FOUND = "Transfer ID not found";
    String SOURCE_ACCOUNT_NOT_FOUND = "Source account not found";
    String DESTINATION_ACCOUNT_NOT_FOUND = "Destination account not found";
    String SAME_ACCOUNT_TRANSFER = "Source and destination account must be different";
    String ACCOUNT_NOT_ACTIVE = "Account is not active";
    String SOURCE_ACCOUNT_NOT_ACTIVE = "Source account is not active";
    String DESTINATION_ACCOUNT_NOT_ACTIVE = "Destination account is not active";
    String EXCEEDS_TRANSACTION_LIMIT = "Amount exceeds the account transaction limit";
    String INSUFFICIENT_BALANCE = "Insufficient available balance (amount + fee)";
    String INVALID_AMOUNT_RANGE = "minAmount must be less than or equal to maxAmount";
    String INVALID_DATE_RANGE = "fromDate must be before or equal to toDate";
}
