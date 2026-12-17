package com.paylink.biller.integration.electroco;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "paylink.billers.electroco")
public record ElectroCoProperties(@DefaultValue("http://localhost:8091") URI baseUrl,
                                   @DefaultValue("10s") Duration timeout,
                                   @DefaultValue("v1") String version,
                                   String signingKey) {
    @ConstructorBinding
    public ElectroCoProperties { }

    public ElectroCoProperties(URI baseUrl, Duration timeout) {
        this(baseUrl, timeout, "v1", null);
    }

    public boolean isV2() {
        return "v2".equalsIgnoreCase(version);
    }
}
