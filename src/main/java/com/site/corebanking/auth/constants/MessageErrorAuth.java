package com.site.corebanking.auth.constants;

public interface MessageErrorAuth {
    String INVALID_CREDENTIALS = "Username or password is incorrect";
    String INVALID_REFRESH_TOKEN = "Refresh token is invalid or expired";
    String CUSTOMER_INFO_MISMATCH = "Customer information does not match";
    String CUSTOMER_ALREADY_REGISTERED = "Customer already has a login";
    String USERNAME_EXISTS = "Username already exists";
    String ADMIN_NOT_FOUND = "Admin not found";
    String CANNOT_LOCK_SELF = "You cannot lock your own admin account";
}
