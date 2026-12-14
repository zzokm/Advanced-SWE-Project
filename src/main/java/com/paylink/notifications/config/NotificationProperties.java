package com.paylink.notifications.config;

import com.paylink.notifications.domain.NotificationChannel;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under {@code paylink.notifications}.
 *
 * <p>{@code templates} overrides the built-in message texts, keyed like {@code
 * payment-completed-sms}. {@code failureReasons} maps a failure code to the text shown to the
 * customer, with {@code default} as the fallback. {@code stubFailingChannels} makes the stub
 * providers fail, to demonstrate a provider outage.
 */
@ConfigurationProperties(prefix = "paylink.notifications")
public record NotificationProperties(
        @DefaultValue("3") int maxRetries,
        @DefaultValue("0s") Duration retryDelay,
        Map<String, String> templates,
        Map<String, String> failureReasons,
        Set<NotificationChannel> stubFailingChannels) {

    public NotificationProperties {
        templates = templates == null ? Map.of() : Map.copyOf(templates);
        failureReasons = failureReasons == null ? Map.of() : Map.copyOf(failureReasons);
        stubFailingChannels = stubFailingChannels == null ? Set.of() : Set.copyOf(stubFailingChannels);
    }

    public static NotificationProperties defaults() {
        return new NotificationProperties(3, Duration.ZERO, null, null, null);
    }

    public NotificationProperties withMaxRetries(int newMaxRetries) {
        return new NotificationProperties(
                newMaxRetries, retryDelay, templates, failureReasons, stubFailingChannels);
    }
}
