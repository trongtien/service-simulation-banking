package com.site.corebanking.core.constants;

public interface MessageResponseCommon {
    String RESPONSE_SUCCESS = "success";
    String RESPONSE_CREATED_SUCCESS = "Created success";
    String RESPONSE_INTERNAL_ERROR_SEVER = "Internal error server";
    String RESPONSE_UNAUTHORIZED = "Access token is missing, invalid or expired";
    String RESPONSE_FORBIDDEN = "You do not have permission to access this resource";
}
