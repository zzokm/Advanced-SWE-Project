package com.paylink.support.web;

import com.paylink.support.domain.AccountStatusConflictException;
import com.paylink.support.domain.InvalidSupportRequestException;
import com.paylink.support.domain.PaymentNotFoundException;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Error responses of the support endpoints only. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(
        assignableTypes = {SupportPaymentController.class, SupportAccountController.class})
public class SupportExceptionHandler {

    @ExceptionHandler(PaymentNotFoundException.class)
    ResponseEntity<Map<String, String>> notFound(PaymentNotFoundException ex) {
        return body(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(InvalidSupportRequestException.class)
    ResponseEntity<Map<String, String>> invalid(InvalidSupportRequestException ex) {
        return body(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", ex.getMessage());
    }

    @ExceptionHandler(AccountStatusConflictException.class)
    ResponseEntity<Map<String, String>> conflict(AccountStatusConflictException ex) {
        return body(HttpStatus.CONFLICT, "ACCOUNT_STATUS_UNCHANGED", ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> illegalArgument(IllegalArgumentException ex) {
        String message = ex.getMessage() == null ? "Invalid support request" : ex.getMessage();
        if (message.startsWith("Unknown customer")) {
            return body(HttpStatus.NOT_FOUND, "CUSTOMER_NOT_FOUND", message);
        }
        return body(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    private static ResponseEntity<Map<String, String>> body(
            HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(Map.of("error", error, "message", message));
    }
}
