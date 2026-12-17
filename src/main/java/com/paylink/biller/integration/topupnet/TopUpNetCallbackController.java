package com.paylink.biller.integration.topupnet;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.payment.port.CallbackStatePort.CallbackCommand;
import com.paylink.payment.port.CallbackStatePort.CallbackOutcome;
import com.paylink.payment.service.PaymentNotFoundException;
import com.paylink.payment.service.TopUpNetCallbackAuditService;
import com.paylink.payment.service.TopUpNetCallbackAuditService.CallbackHandlingResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Y-CB-01 / A-CB-01 callback receiver. Verifies the HMAC-SHA256 signature over the exact raw body
 * before handing a parsed TopUpNet callback to {@link TopUpNetCallbackAuditService}.
 */
@RestController
public class TopUpNetCallbackController {

    public static final String SIGNATURE_HEADER = "X-TopUpNet-Signature";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String PROVIDER_REFERENCE_PREFIX = "TOPUP-PAY-";
    private static final Logger log = LoggerFactory.getLogger(TopUpNetCallbackController.class);

    private final TopUpNetCallbackAuditService callbacks;
    private final ObjectMapper mapper;
    private final String callbackSecret;

    public TopUpNetCallbackController(
            TopUpNetCallbackAuditService callbacks,
            ObjectMapper mapper,
            @Value("${paylink.billers.topupnet.callback-secret:}") String callbackSecret) {
        this.callbacks = callbacks;
        this.mapper = mapper;
        this.callbackSecret = callbackSecret == null ? "" : callbackSecret;
    }

    @PostMapping(
            path = "/api/v1/callbacks/topupnet",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> receive(
            @RequestBody(required = false) byte[] rawBody,
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature) {
        if (callbackSecret.isBlank()) {
            return error(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "CALLBACK_NOT_CONFIGURED",
                    "TopUpNet callback secret is not configured");
        }
        if (rawBody == null || rawBody.length == 0) {
            return error(HttpStatus.BAD_REQUEST, "INVALID_CALLBACK", "Callback body is required");
        }
        if (!signatureValid(rawBody, signature)) {
            return error(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_SIGNATURE",
                    "Missing or invalid TopUpNet callback signature");
        }

        TopUpNetCallbackPayload payload;
        try {
            payload = mapper.readValue(rawBody, TopUpNetCallbackPayload.class);
        } catch (IOException exception) {
            return error(
                    HttpStatus.BAD_REQUEST, "INVALID_CALLBACK", "Callback body is not valid JSON");
        }
        if (payload == null
                || blank(payload.eventId())
                || blank(payload.providerReference())
                || blank(payload.status())) {
            return error(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CALLBACK",
                    "eventId, providerReference and status are required");
        }

        CallbackOutcome outcome;
        try {
            outcome =
                    switch (payload.status().trim().toUpperCase(Locale.ROOT)) {
                        case "SUCCESS" -> CallbackOutcome.COMPLETED;
                        case "FAILED" -> CallbackOutcome.FAILED;
                        default -> throw new IllegalArgumentException("Unsupported callback status");
                    };
        } catch (IllegalArgumentException exception) {
            return error(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CALLBACK",
                    "Callback status must be SUCCESS or FAILED");
        }

        String providerReference = payload.providerReference().trim();
        String paymentReference =
                providerReference.startsWith(PROVIDER_REFERENCE_PREFIX)
                        ? providerReference.substring(PROVIDER_REFERENCE_PREFIX.length())
                        : providerReference;
        CallbackCommand command =
                new CallbackCommand(
                        payload.eventId().trim(),
                        paymentReference,
                        outcome,
                        providerReference,
                        outcome == CallbackOutcome.FAILED ? "BILLER_REFUSED" : null,
                        outcome == CallbackOutcome.FAILED ? payload.reason() : null);
        try {
            CallbackHandlingResult result = callbacks.handleVerifiedCallback(command);
            log.info(
                    "TopUpNet callback {} processed for payment {} duplicate={} status={}",
                    command.callbackEventId(),
                    paymentReference,
                    result.duplicate(),
                    result.applyStatus());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("status", "ACCEPTED");
            body.put("duplicate", result.duplicate());
            body.put("applyStatus", result.applyStatus().name());
            return ResponseEntity.ok(body);
        } catch (PaymentNotFoundException exception) {
            return error(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", exception.getMessage());
        }
    }

    private boolean signatureValid(byte[] rawBody, String signature) {
        if (blank(signature)) {
            return false;
        }
        String expected;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(callbackSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            expected = HexFormat.of().formatHex(mac.doFinal(rawBody));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to verify TopUpNet callback signature", exception);
        }
        String provided = signature.trim().toLowerCase(Locale.ROOT);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static ResponseEntity<Map<String, Object>> error(
            HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", code);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TopUpNetCallbackPayload(
            String eventId,
            String providerReference,
            String status,
            String reason,
            String occurredAt) {}
}
