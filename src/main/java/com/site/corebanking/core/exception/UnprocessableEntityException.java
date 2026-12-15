package com.site.corebanking.core.exception;

/**
 * Request đúng định dạng nhưng vi phạm quy tắc nghiệp vụ (số dư không đủ, vượt hạn mức, tài khoản bị khóa...)
 * -> HTTP 422.
 */
public class UnprocessableEntityException extends RuntimeException {
    public UnprocessableEntityException(String message) {
        super(message);
    }
}
