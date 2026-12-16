package com.paylink.config.web;

import com.paylink.config.runtime.ConfigOverrideNotFoundException;
import com.paylink.config.runtime.InvalidConfigException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Error responses of the configuration endpoints only. */
@RestControllerAdvice(assignableTypes = AdminConfigController.class)
public class AdminConfigExceptionHandler {

    @ExceptionHandler(InvalidConfigException.class)
    ResponseEntity<Map<String, String>> invalid(InvalidConfigException ex) {
        return body(HttpStatus.BAD_REQUEST, "INVALID_CONFIG", ex.getMessage());
    }

    @ExceptionHandler(ConfigOverrideNotFoundException.class)
    ResponseEntity<Map<String, String>> notOverridden(ConfigOverrideNotFoundException ex) {
        return body(HttpStatus.NOT_FOUND, "NOT_OVERRIDDEN", ex.getMessage());
    }

    private static ResponseEntity<Map<String, String>> body(
            HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(Map.of("error", error, "message", message));
    }
}
