package com.paylink.notifications.api;

import java.time.Instant;

/** One notification of a payment, for the support view (FR-20, criterion 3). */
public record NotificationView(
        String eventName, String channel, String status, int attempts, Instant createdAt) {}
