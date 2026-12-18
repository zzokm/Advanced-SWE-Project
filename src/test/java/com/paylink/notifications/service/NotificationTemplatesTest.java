package com.paylink.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.notifications.config.NotificationProperties;
import com.paylink.notifications.domain.NotificationChannel;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FR-22: message texts come from templates per event type and channel. */
class NotificationTemplatesTest {

    private static final Map<String, String> VALUES =
            Map.of(
                    "reference", "PAY-1",
                    "biller", "ElectroCo",
                    "amount", "350.00",
                    "total", "352.50",
                    "reason", "The biller refused the payment.");

    private final NotificationTemplates templates =
            new NotificationTemplates(NotificationProperties.defaults());

    @Test
    @DisplayName("Completion texts show reference, biller, amount and total charged")
    void completedTextsCarryThePaymentData() {
        for (NotificationChannel channel : NotificationChannel.values()) {
            String text =
                    templates.render(
                            NotificationTemplates.keyFor("payment.completed", channel), VALUES);

            assertThat(text).contains("PAY-1", "ElectroCo", "350.00", "352.50");
        }
    }

    @Test
    @DisplayName("Failure texts give the reason and say the held amount is being returned")
    void failedTextsGiveReasonAndReturnedAmount() {
        for (NotificationChannel channel : NotificationChannel.values()) {
            String text =
                    templates.render(NotificationTemplates.keyFor("payment.failed", channel), VALUES);

            assertThat(text).contains("The biller refused the payment.", "352.50", "returned");
        }
    }

    @Test
    @DisplayName("No template leaves an unfilled placeholder")
    void everyTemplateIsFullyFilled() {
        for (String event : new String[] {"payment.completed", "payment.failed"}) {
            for (NotificationChannel channel : NotificationChannel.values()) {
                assertThat(templates.render(NotificationTemplates.keyFor(event, channel), VALUES))
                        .doesNotContain("{", "}");
            }
        }
    }

    @Test
    @DisplayName("A configured failure code gives its text, an unknown or missing code the default")
    void failureReasonLookup() {
        NotificationTemplates configured =
                new NotificationTemplates(
                        new NotificationProperties(
                                3,
                                Duration.ZERO,
                                null,
                                Map.of("BILLER_REFUSED", "The biller refused the payment."),
                                Set.of()));

        assertThat(configured.reasonFor("BILLER_REFUSED"))
                .isEqualTo("The biller refused the payment.");
        assertThat(configured.reasonFor("NO_SUCH_CODE")).isEqualTo(configured.reasonFor(null));
        assertThat(configured.reasonFor(null)).isNotBlank().doesNotContain("NO_SUCH_CODE");
    }

    @Test
    @DisplayName("A configured template replaces the built-in text")
    void configuredTemplateOverridesTheDefault() {
        NotificationTemplates configured =
                new NotificationTemplates(
                        new NotificationProperties(
                                3,
                                Duration.ZERO,
                                Map.of("payment-completed-sms", "Custom {reference}"),
                                null,
                                null));

        assertThat(configured.render("payment-completed-sms", VALUES)).isEqualTo("Custom PAY-1");
    }

    @Test
    @DisplayName("An unknown template key is rejected")
    void unknownTemplateIsRejected() {
        assertThatThrownBy(() -> templates.render("no-such-template", VALUES))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Null placeholder values are replaced with empty strings instead of throwing")
    void nullPlaceholderValueIsHandledSafely() {
        Map<String, String> withNull = new java.util.HashMap<>(VALUES);
        withNull.put("biller", null);

        String rendered = templates.render("payment-completed-sms", withNull);

        assertThat(rendered).contains("PAY-1").doesNotContain("{biller}");
    }
}
