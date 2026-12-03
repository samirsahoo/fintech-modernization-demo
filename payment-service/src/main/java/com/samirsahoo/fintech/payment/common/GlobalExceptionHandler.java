package com.samirsahoo.fintech.payment.common;

import com.samirsahoo.fintech.payment.legacy.AccountUnavailableException;
import com.samirsahoo.fintech.payment.saga.IdempotencyKeyReusedException;
import com.samirsahoo.fintech.payment.saga.InsufficientFundsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> onMissingHeader(MissingRequestHeaderException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiError("MISSING_HEADER", ex.getHeaderName() + " header is required"));
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ApiError> onInsufficientFunds(InsufficientFundsException ex) {
        return ResponseEntity.unprocessableEntity()
                .body(new ApiError("INSUFFICIENT_FUNDS", ex.getMessage()));
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    public ResponseEntity<ApiError> onIdempotencyKeyReused(IdempotencyKeyReusedException ex) {
        return ResponseEntity.unprocessableEntity()
                .body(new ApiError("IDEMPOTENCY_KEY_REUSED", ex.getMessage()));
    }

    /** Two requests raced on the same idempotency key and the unique constraint caught the loser. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> onConflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("CONFLICT", "Request conflicts with a concurrent one - retry it"));
    }

    @ExceptionHandler(AccountUnavailableException.class)
    public ResponseEntity<ApiError> onAccountUnavailable(AccountUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError("ACCOUNT_SERVICE_UNAVAILABLE", ex.getMessage()));
    }
}
