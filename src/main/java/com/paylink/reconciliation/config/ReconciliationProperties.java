package com.paylink.reconciliation.config;

import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code paylink.reconciliation}. {@code sources} lists the billers whose settlement
 * file is pulled every night from {@code <base-url>/api/settlements/<date>}. The schedule itself is
 * {@code paylink.reconciliation.cron} (Africa/Cairo).
 */
@ConfigurationProperties(prefix = "paylink.reconciliation")
public record ReconciliationProperties(List<Source> sources) {

    public ReconciliationProperties {
        sources = sources == null ? List.of() : List.copyOf(sources);
    }

    public record Source(String billerCode, URI baseUrl) {}
}
