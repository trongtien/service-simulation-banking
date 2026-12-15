package com.site.corebanking.core.exception;

import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.site.corebanking.core.constants.MessageResponseCommon;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExcptiontopnHandler extends GlobalExceptionAuthHandler {
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(),
                request.getRequestURI());
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinesss(BusinessException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(),
                request.getRequestURI());
    }

    @ExceptionHandler(UnprocessableEntityException.class)
    public ResponseEntity<ErrorResponse> handleUnprocessable(UnprocessableEntityException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(),
                request.getRequestURI());
    }

    // vd: GET /accounts/abc -> id không phải số
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.BAD_REQUEST, ex.getName() + ": invalid value",
                request.getRequestURI());
    }

    // vd: GET /reports/financial/export không có ?format=
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.BAD_REQUEST,
                ex.getParameterName() + ": is required",
                request.getRequestURI());
    }

    @ExceptionHandler({ HttpRequestMethodNotSupportedException.class, NoResourceFoundException.class })
    public ResponseEntity<ErrorResponse> handleRouting(Exception ex, HttpServletRequest request) {
        HttpStatusCode status = ((org.springframework.web.ErrorResponse) ex).getStatusCode();
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.valueOf(status.value()), ex.getMessage(),
                request.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.BAD_REQUEST, message, request.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex,
            HttpServletRequest request) {
        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.BAD_REQUEST, "Malformed request body",
                request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleBusinesss(Exception ex,
            HttpServletRequest request) {
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);

        return ResponseErrorBuilder.builderErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                MessageResponseCommon.RESPONSE_INTERNAL_ERROR_SEVER, request.getRequestURI());
    }
}
