package com.site.corebanking.account.constants;

public interface MessageErrorCustomer {
    String INVLAID_EMAIL_OR_PHONE = "Email or Phoen invalid exist";
    String INVLAID_EIXST_EMAIL = "Email already exists";
    String INVLAID_EIXST_PHONE = "Phone already exists";
    String INVALID_EXIST_CCCD = "CCCD already exists";
    String DUPLICATE_CUSTOMER = "Email, phone or CCCD already exists";
    String HAS_OPEN_ACCOUNTS = "Customer still has accounts that are not closed";
    String NOT_FOUND_ID = "Customer ID not found";
    String NOT_FOUND_CUS_NO = "Customer number not found";
    String INVALID_PROVINCE = "Province code not found";
    String INVALID_CREATED_RANGE = "createdFrom must be before or equal to createdTo";
    String INVALID_CUSTOMER_TYPE = "Customer type code not found";
}
