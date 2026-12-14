package com.paylink.biller.integration.aquaco;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "paylink.billers.aquaco")
public record AquaCoProperties(
        @DefaultValue("http://localhost:8092") URI baseUrl,
        @DefaultValue("10s") Duration timeout) { }
