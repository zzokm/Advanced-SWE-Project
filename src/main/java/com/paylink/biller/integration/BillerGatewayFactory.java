package com.paylink.biller.integration;

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class BillerGatewayFactory {
    private final Map<String, BillerGateway> gateways;

    public BillerGatewayFactory(java.util.List<BillerGateway> gateways) {
        this.gateways = gateways.stream().collect(Collectors.toUnmodifiableMap(
                gateway -> normalize(gateway.billerCode()), Function.identity()));
    }

    public BillerGateway get(String billerCode) {
        BillerGateway gateway = gateways.get(normalize(billerCode));
        if (gateway == null) {
            throw new BillerNotFoundException(billerCode);
        }
        return gateway;
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
