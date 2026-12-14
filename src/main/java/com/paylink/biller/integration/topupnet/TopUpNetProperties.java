package com.paylink.biller.integration.topupnet;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "paylink.billers.topupnet")
public record TopUpNetProperties(
        @DefaultValue("http://localhost:8093") URI baseUrl,
        @DefaultValue("10s") Duration timeout) { }
