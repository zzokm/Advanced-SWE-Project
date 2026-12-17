package com.paylink.biller.integration.electroco;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.paylink.biller.integration.BillerGateway;
import com.paylink.biller.integration.BillerFailureCode;
import com.paylink.biller.integration.BillerGatewayException;
import com.paylink.biller.integration.BillerTimeoutException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.Map;
import java.util.Locale;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.TimeoutException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@EnableConfigurationProperties(ElectroCoProperties.class)
public class ElectroCoGateway implements BillerGateway {
    private final RestClient client;
    private final ElectroCoProperties properties;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public ElectroCoGateway(RestClient.Builder builder, ElectroCoProperties properties, ObjectMapper mapper) {
        this.client = builder.baseUrl(properties.baseUrl().toString()).build();
        this.properties = properties;
        this.mapper = mapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override public String billerCode() { return "ELECTROCO"; }
    @Override public Duration timeout() { return properties.timeout(); }

    @Override
    public InquiryResult inquire(Map<String, String> customerInput) {
        String meterNumber = required(customerInput, "meterNumber");
        ElectroInquiry result = request("/api/inquiries",
                Map.of(properties.isV2() ? "meterId" : "meterNumber", meterNumber),
                properties.isV2() ? sign(meterNumber) : null, ElectroInquiry.class);
        return new InquiryResult(billerCode(), result.billerReference(), result.amount(), result.currency(), result.description());
    }

    @Override
    public PaymentResult pay(String paymentReference, BigDecimal amount, Map<String, String> customerInput) {
        String meter = required(customerInput, "meterNumber");
        Object body;
        String signature = null;
        if (properties.isV2()) {
            BigInteger piasters = amount.movePointRight(2).toBigIntegerExact();
            body = Map.of("paymentReference", paymentReference, "meterId", meter, "amountPiasters", piasters);
            signature = sign(paymentReference + "\n" + meter + "\n" + piasters);
        } else {
            body = Map.of("paymentReference", paymentReference, "amount", amount, "meterNumber", meter);
        }
        ElectroPayment result = request("/api/payments", body, signature, ElectroPayment.class);
        PaymentStatus status = mapStatus(result.status());
        BillerFailureCode failureCode = failureCode(status, result.status());
        return new PaymentResult(billerCode(), paymentReference, status, result.externalReference(), failureCode,
                failureCode == null ? null : failureCode.customerMessage());
    }

    @Override
    public PaymentStatus queryStatus(String paymentReference) {
        try {
            ElectroPayment result = read(send("GET", "/api/payments/" + paymentReference, null, properties.isV2() ? sign(paymentReference) : null), ElectroPayment.class);
            return mapStatus(result.status());
        } catch (RuntimeException ex) {
            if (isTimeout(ex)) throw new BillerTimeoutException(billerCode(), ex);
            throw ex;
        }
    }

    private <T> T request(String path, Object body, String signature, Class<T> responseType) {
        try {
            return read(send("POST", path, write(body), signature), responseType);
        } catch (RuntimeException ex) {
            if (isTimeout(ex)) throw new BillerTimeoutException(billerCode(), ex);
            throw ex;
        }
    }

    private <T> T read(String json, Class<T> type) {
        try {
            return mapper.readValue(json, type);
        } catch (java.io.IOException ex) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, ex);
        }
    }

    private String write(Object body) {
        try {
            return mapper.writeValueAsString(body);
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Could not encode biller request", ex);
        }
    }

    private String send(String method, String path, String body, String signature) {
        try {
            var builder = HttpRequest.newBuilder(URI.create(properties.baseUrl() + path)).timeout(timeout());
            if (signature != null) builder.header("X-ElectroCo-Signature", signature);
            if ("POST".equals(method)) builder.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
            else builder.GET();
            var response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (isTimeoutStatus(response.statusCode())) {
                throw new BillerTimeoutException(billerCode(), null);
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, null);
            }
            return response.body();
        } catch (java.net.http.HttpTimeoutException ex) {
            throw new BillerTimeoutException(billerCode(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        } catch (java.io.IOException ex) {
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        }
    }

    private String sign(String canonical) {
        if (properties.signingKey() == null || properties.signingKey().isBlank()) {
            throw new IllegalStateException("ElectroCo v2 signing key is required");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.signingKey().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not sign ElectroCo request", ex);
        }
    }

    private static boolean isTimeout(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof java.net.http.HttpTimeoutException) return true;
        }
        return false;
    }

    private static boolean isTimeoutStatus(int statusCode) {
        return statusCode == 408 || statusCode == 504;
    }

    private static String required(Map<String, String> input, String field) {
        String value = input.get(field);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required biller input: " + field);
        return value;
    }

    private static PaymentStatus mapStatus(String status) {
        if (status == null) return PaymentStatus.UNKNOWN;
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PAID", "COMPLETED", "SUCCESS" -> PaymentStatus.COMPLETED;
            case "FAILED", "REJECTED" -> PaymentStatus.FAILED;
            case "ACCEPTED", "PENDING" -> PaymentStatus.ACCEPTED;
            default -> PaymentStatus.UNKNOWN;
        };
    }

    private static BillerFailureCode failureCode(PaymentStatus status, String providerStatus) {
        if (status == PaymentStatus.FAILED) return BillerFailureCode.BILLER_REFUSED;
        if (status == PaymentStatus.UNKNOWN || providerStatus == null || providerStatus.isBlank()) {
            return BillerFailureCode.INVALID_BILLER_RESPONSE;
        }
        return null;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ElectroInquiry(String billerReference, BigDecimal amount, String currency, String description) { }
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ElectroPayment(String status, String externalReference, String reason) { }
}
