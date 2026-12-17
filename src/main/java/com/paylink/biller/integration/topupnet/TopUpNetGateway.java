package com.paylink.biller.integration.topupnet;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.biller.integration.BillerFailureCode;
import com.paylink.biller.integration.BillerGateway;
import com.paylink.biller.integration.BillerGatewayException;
import com.paylink.biller.integration.BillerTimeoutException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** REST/JSON adapter for the approved TopUpNet accepted-response mock contract (FR-14, FR-15). */
@Component
@EnableConfigurationProperties(TopUpNetProperties.class)
public class TopUpNetGateway implements BillerGateway {
    private final TopUpNetProperties properties;
    private final HttpClient client;
    private final ObjectMapper mapper;

    public TopUpNetGateway(TopUpNetProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override public String billerCode() { return "TOPUPNET"; }
    @Override public Duration timeout() { return properties.timeout(); }

    @Override
    public InquiryResult inquire(Map<String, String> customerInput) {
        String mobile = required(customerInput, "mobileNumber");
        String rawAmount = required(customerInput, "amount");
        try {
            BigDecimal amount = new BigDecimal(rawAmount);
            if (!rawAmount.matches("\\d+\\.\\d{2}") || !amount.toPlainString().equals(rawAmount)
                    || amount.signum() <= 0 || amount.scale() != 2) {
                throw new NumberFormatException("amount format");
            }
            return new InquiryResult(billerCode(), mobile, amount, "EGP", "Mobile top-up");
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Top-up amount must be a positive decimal with at most 2 places", ex);
        }
    }

    @Override
    public PaymentResult pay(String paymentReference, BigDecimal amount, Map<String, String> customerInput) {
        String body;
        try {
            body = mapper.writeValueAsString(new PaymentRequest(
                    paymentReference, required(customerInput, "mobileNumber"), amount.setScale(2).toPlainString()));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        }
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.baseUrl() + "/api/payments"))
                    .timeout(timeout())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException ex) {
            throw new BillerTimeoutException(billerCode(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        } catch (java.io.IOException ex) {
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        }
        if (response.statusCode() != 202) {
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, null);
        }
        AcceptedResponse accepted;
        try {
            accepted = mapper.readValue(response.body(), AcceptedResponse.class);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, ex);
        }
        if (accepted == null || accepted.status() == null || !"ACCEPTED".equals(accepted.status().toUpperCase(Locale.ROOT))
                || accepted.providerReference() == null || accepted.providerReference().isBlank()) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, null);
        }
        return new PaymentResult(billerCode(), paymentReference, PaymentStatus.ACCEPTED,
                accepted.providerReference(), null, null);
    }

    /** Final state is delivered by the signed callback; no status-query route is in the contract. */
    @Override public PaymentStatus queryStatus(String paymentReference) { return PaymentStatus.UNKNOWN; }

    private static String required(Map<String, String> input, String field) {
        String value = input.get(field);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required biller input: " + field);
        return value.trim();
    }

    private record PaymentRequest(String paymentReference, String mobileNumber, String amount) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AcceptedResponse(String status, String providerReference) { }
}
