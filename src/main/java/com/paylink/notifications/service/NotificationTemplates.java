package com.paylink.notifications.service;

import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.NotificationChannel;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Message texts per event type and channel (FR-22, criterion 3). Built-in defaults can be replaced
 * from configuration. A template key looks like {@code payment-completed-sms}.
 */
@Component
public class NotificationTemplates {

    static final String DEFAULT_REASON_KEY = "default";
    private static final String BUILT_IN_DEFAULT_REASON = "The biller could not process your payment.";

    private static final Map<String, String> DEFAULT_TEMPLATES =
            Map.of(
                    "payment-completed-sms",
                    "PayLink: payment {reference} to {biller} completed. Amount {amount} EGP,"
                            + " total charged {total} EGP.",
                    "payment-completed-email",
                    "Your payment {reference} to {biller} has been completed. Bill amount:"
                            + " {amount} EGP. Total charged including the fee: {total} EGP.",
                    "payment-completed-push",
                    "Payment {reference} to {biller} completed: {amount} EGP, total charged"
                            + " {total} EGP.",
                    "payment-failed-sms",
                    "PayLink: payment {reference} to {biller} failed. {reason} The held amount of"
                            + " {total} EGP is being returned to your wallet.",
                    "payment-failed-email",
                    "Your payment {reference} to {biller} failed. {reason} The held amount of"
                            + " {total} EGP is being returned to your wallet.",
                    "payment-failed-push",
                    "Payment {reference} to {biller} failed. {reason} The held {total} EGP is"
                            + " being returned.");

    private final Map<String, String> templates = new HashMap<>(DEFAULT_TEMPLATES);
    private final Map<String, String> failureReasons;

    public NotificationTemplates(NotificationProperties properties) {
        templates.putAll(properties.templates());
        failureReasons = properties.failureReasons();
    }

    public static String keyFor(String eventName, NotificationChannel channel) {
        return eventName.replace('.', '-') + "-" + channel.name().toLowerCase(Locale.ROOT);
    }

    public String render(String templateKey, Map<String, String> values) {
        String text = templates.get(templateKey);
        if (text == null) {
            throw new IllegalArgumentException("No notification template: " + templateKey);
        }
        for (Map.Entry<String, String> value : values.entrySet()) {
            String replacement = value.getValue() == null ? "" : value.getValue();
            text = text.replace("{" + value.getKey() + "}", replacement);
        }
        return text;
    }

    /** Customer-readable reason for a failure code. Unknown or missing codes use the default. */
    public String reasonFor(String failureCode) {
        if (failureCode != null && failureReasons.containsKey(failureCode)) {
            return failureReasons.get(failureCode);
        }
        return failureReasons.getOrDefault(DEFAULT_REASON_KEY, BUILT_IN_DEFAULT_REASON);
    }
}
