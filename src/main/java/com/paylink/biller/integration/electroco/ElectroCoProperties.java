package com.paylink.biller.integration.electroco;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "paylink.billers.electroco")
public record ElectroCoProperties(@DefaultValue("http://localhost:8091") URI baseUrl,
                                   @DefaultValue("10s") Duration timeout) { }
