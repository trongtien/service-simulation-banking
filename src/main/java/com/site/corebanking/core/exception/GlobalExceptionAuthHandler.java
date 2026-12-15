package com.site.corebanking.core.exception;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.site.corebanking.core.constants.MessageResponseCommon;

public class GlobalExceptionAuthHandler {
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ErrorResponse> handleUnauthorized(UnauthorizedException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.UNAUTHORIZED, ex.getMessage(),
                request.getRequestURI());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.UNAUTHORIZED,
                MessageResponseCommon.RESPONSE_UNAUTHORIZED,
                request.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.FORBIDDEN, MessageResponseCommon.RESPONSE_FORBIDDEN,
                request.getRequestURI());
    }
}
