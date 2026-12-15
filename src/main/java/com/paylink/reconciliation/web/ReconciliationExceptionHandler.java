package com.paylink.reconciliation.web;

import com.paylink.reconciliation.domain.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.ReportNotFoundException;
import com.paylink.reconciliation.domain.SettlementFileNotFoundException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Error responses of the reconciliation endpoints only. */
@RestControllerAdvice(assignableTypes = ReconciliationController.class)
public class ReconciliationExceptionHandler {

    @ExceptionHandler(InvalidSettlementFileException.class)
    ResponseEntity<Map<String, String>> invalidFile(InvalidSettlementFileException ex) {
        return body(HttpStatus.BAD_REQUEST, "INVALID_SETTLEMENT_FILE", ex.getMessage());
    }

    @ExceptionHandler({ReportNotFoundException.class, SettlementFileNotFoundException.class})
    ResponseEntity<Map<String, String>> notFound(RuntimeException ex) {
        return body(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage());
    }

    private static ResponseEntity<Map<String, String>> body(
            HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(Map.of("error", error, "message", message));
    }
}
