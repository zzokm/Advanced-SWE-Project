package com.paylink.reconciliation.adapter;

import com.paylink.reconciliation.config.ReconciliationProperties;
import com.paylink.reconciliation.port.SettlementFetchException;
import com.paylink.reconciliation.port.SettlementSourcePort;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Fetches the settlement file from {@code <base-url>/api/settlements/<date>} of a biller. */
@Component
class HttpSettlementSource implements SettlementSourcePort {

    private final Map<String, URI> baseUrls;
    private final RestClient client;

    HttpSettlementSource(ReconciliationProperties properties) {
        this.baseUrls =
                properties.sources().stream()
                        .collect(
                                Collectors.toMap(
                                        ReconciliationProperties.Source::billerCode,
                                        ReconciliationProperties.Source::baseUrl,
                                        (first, second) -> second));
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String fetch(String billerCode, LocalDate day) {
        URI base = baseUrls.get(billerCode);
        if (base == null) {
            throw new SettlementFetchException("No settlement source configured for " + billerCode);
        }
        String root = base.toString().replaceAll("/+$", "");
        try {
            String body = client.get().uri(root + "/api/settlements/" + day).retrieve().body(String.class);
            if (body == null) {
                throw new SettlementFetchException(
                        "Empty response from " + billerCode + " for " + day);
            }
            return body;
        } catch (RestClientException failure) {
            throw new SettlementFetchException(
                    "Could not fetch the settlement file of " + billerCode + " for " + day, failure);
        }
    }
}
