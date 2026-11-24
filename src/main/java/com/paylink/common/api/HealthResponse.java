package com.paylink.common.api;

import java.time.Instant;

public record HealthResponse(
        String status,
        String service,
        Instant timestamp,
        String version
) {}
