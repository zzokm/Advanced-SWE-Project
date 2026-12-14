package com.paylink.notifications.service;

import com.paylink.common.events.EventNames;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.notifications.api.NotificationPort;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.BillerNameLookupPort;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** Turns payment events into one message per channel and hands each to delivery (FR-22). */
@Service
public class PaymentNotificationService implements NotificationPort {

    private static final Logger log = LoggerFactory.getLogger(PaymentNotificationService.class);

    /** Channels are independent (FR-22, criterion 5). Push goes first so SMS retries never delay it. */
    private static final List<NotificationChannel> CHANNELS =
            List.of(NotificationChannel.PUSH, NotificationChannel.SMS, NotificationChannel.EMAIL);

    private final RecipientContactPort contacts;
    private final BillerNameLookupPort billers;
    private final NotificationTemplates templates;
    private final NotificationMessageRepository messages;
    private final NotificationDeliveryService delivery;

    public PaymentNotificationService(
            RecipientContactPort contacts,
            BillerNameLookupPort billers,
            NotificationTemplates templates,
            NotificationMessageRepository messages,
            NotificationDeliveryService delivery) {
        this.contacts = contacts;
        this.billers = billers;
        this.templates = templates;
        this.messages = messages;
        this.delivery = delivery;
    }

    @Override
    public void notifyPaymentCompleted(UUID eventId, PaymentCompletedPayload payload) {
        Map<String, String> values = new HashMap<>();
        values.put("reference", payload.paymentReference());
        values.put("biller", billers.nameOf(payload.billerId()));
        values.put("amount", payload.billAmount());
        values.put("total", payload.totalAmount());
        notifyChannels(
                eventId,
                EventNames.PAYMENT_COMPLETED,
                payload.paymentId(),
                payload.customerId(),
                values);
    }

    @Override
    public void notifyPaymentFailed(UUID eventId, PaymentFailedPayload payload) {
        Map<String, String> values = new HashMap<>();
        values.put("reference", payload.paymentReference());
        values.put("biller", billers.nameOf(payload.billerId()));
        values.put("total", payload.totalAmount());
        values.put("reason", templates.reasonFor(payload.failureCode()));
        notifyChannels(
                eventId,
                EventNames.PAYMENT_FAILED,
                payload.paymentId(),
                payload.customerId(),
                values);
    }

    private void notifyChannels(
            UUID eventId,
            String eventName,
            UUID paymentId,
            UUID customerId,
            Map<String, String> values) {
        Contact contact = contacts.contactFor(customerId);
        for (NotificationChannel channel : CHANNELS) {
            String recipient = recipientFor(channel, contact, customerId);
            if (recipient == null) {
                continue;
            }
            String templateKey = NotificationTemplates.keyFor(eventName, channel);
            createIfNew(
                            eventId,
                            eventName,
                            paymentId,
                            customerId,
                            channel,
                            templateKey,
                            recipient,
                            templates.render(templateKey, values))
                    .ifPresent(delivery::deliver);
        }
    }

    /** SMS and email use the contact details. Push uses the customer id: no push token is stored yet. */
    private static String recipientFor(
            NotificationChannel channel, Contact contact, UUID customerId) {
        String recipient =
                switch (channel) {
                    case SMS -> contact == null ? null : contact.phone();
                    case EMAIL -> contact == null ? null : contact.email();
                    case PUSH -> customerId.toString();
                };
        return recipient == null || recipient.isBlank() ? null : recipient;
    }

    /** A repeated outcome creates no second message (FR-22, criterion 4). */
    private Optional<NotificationMessageEntity> createIfNew(
            UUID eventId,
            String eventName,
            UUID paymentId,
            UUID customerId,
            NotificationChannel channel,
            String templateKey,
            String recipient,
            String body) {
        if (messages.existsByPaymentIdAndEventNameAndChannel(paymentId, eventName, channel)) {
            log.info("Duplicate {} for payment {} on {}, not sent again", eventName, paymentId, channel);
            return Optional.empty();
        }
        try {
            return Optional.of(
                    messages.save(
                            new NotificationMessageEntity(
                                    eventId,
                                    eventName,
                                    paymentId,
                                    customerId,
                                    channel,
                                    templateKey,
                                    recipient,
                                    body)));
        } catch (DataIntegrityViolationException duplicate) {
            // Another consumer thread stored the same message first.
            return Optional.empty();
        }
    }
}
