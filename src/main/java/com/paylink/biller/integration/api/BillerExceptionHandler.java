package com.paylink.biller.integration.api;

import com.paylink.biller.integration.BillerNotFoundException;
import com.paylink.biller.integration.BillerGatewayException;
import com.paylink.biller.integration.BillerInputValidationException;
import com.paylink.biller.integration.BillerTimeoutException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class BillerExceptionHandler {
    @ExceptionHandler(BillerNotFoundException.class)
    ResponseEntity<Map<String, String>> notFound(BillerNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(BillerTimeoutException.class)
    ResponseEntity<Map<String, String>> timeout(BillerTimeoutException exception) {
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(Map.of(
                "code", exception.failureCode().name(),
                "reason", exception.getMessage(),
                "paymentState", "Unknown"));
    }

    @ExceptionHandler(BillerGatewayException.class)
    ResponseEntity<Map<String, String>> billerError(BillerGatewayException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                "code", exception.failureCode().name(),
                "reason", exception.getMessage()));
    }

    @ExceptionHandler(BillerInputValidationException.class)
    ResponseEntity<Map<String, String>> invalidInput(BillerInputValidationException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", exception.getMessage()));
    }
}
