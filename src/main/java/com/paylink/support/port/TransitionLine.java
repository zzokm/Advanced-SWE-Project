package com.paylink.support.port;

import java.time.OffsetDateTime;

/** One stored payment state change, in time order (FR-20 criterion 2). */
public record TransitionLine(
        OffsetDateTime occurredAt, String fromState, String toState, String reason) {}
