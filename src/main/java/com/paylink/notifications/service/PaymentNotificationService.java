package com.paylink.notifications.service;

import com.paylink.common.events.EventNames;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.notifications.api.NotificationPort;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.notifications.port.BillerNameLookupPort;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Turns payment events into one message per channel and hands each to delivery (FR-22).
 *
 * <p>Processing is recoverable. All messages of an event are stored in one transaction, before any
 * send, so a failure there stores nothing and the exception reaches the broker, which retries or
 * dead-letters the event. Sending happens after that commit. A message left Pending by an
 * interrupted run is sent when the event is redelivered. Provider failures are recorded as
 * Undelivered and never thrown.
 */
@Service
public class PaymentNotificationService implements NotificationPort {

    /** Channels are independent (FR-22, criterion 5). Push goes first so SMS retries never delay it. */
    private static final List<NotificationChannel> CHANNELS =
            List.of(NotificationChannel.PUSH, NotificationChannel.SMS, NotificationChannel.EMAIL);

    private final RecipientContactPort contacts;
    private final BillerNameLookupPort billers;
    private final NotificationTemplates templates;
    private final NotificationMessageRepository messages;
    private final NotificationDeliveryService delivery;
    private final TransactionTemplate transaction;

    public PaymentNotificationService(
            RecipientContactPort contacts,
            BillerNameLookupPort billers,
            NotificationTemplates templates,
            NotificationMessageRepository messages,
            NotificationDeliveryService delivery,
            PlatformTransactionManager transactionManager) {
        this.contacts = contacts;
        this.billers = billers;
        this.templates = templates;
        this.messages = messages;
        this.delivery = delivery;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public void notifyPaymentCompleted(UUID eventId, PaymentCompletedPayload payload) {
        Map<String, String> values = new HashMap<>();
        values.put("reference", payload.paymentReference());
        values.put("biller", billers.nameOf(payload.billerId()));
        values.put("amount", payload.billAmount());
        values.put("total", payload.totalAmount());
        process(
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
        process(
                eventId,
                EventNames.PAYMENT_FAILED,
                payload.paymentId(),
                payload.customerId(),
                values);
    }

    private void process(
            UUID eventId,
            String eventName,
            UUID paymentId,
            UUID customerId,
            Map<String, String> values) {
        Contact contact = contacts.contactFor(customerId);
        List<NotificationMessageEntity> toDeliver =
                transaction.execute(
                        status ->
                                storeMessages(
                                        eventId, eventName, paymentId, customerId, contact, values));
        if (toDeliver != null) {
            toDeliver.forEach(delivery::deliver);
        }
    }

    /** Stores the missing messages and returns every message of this event still waiting to be sent. */
    private List<NotificationMessageEntity> storeMessages(
            UUID eventId,
            String eventName,
            UUID paymentId,
            UUID customerId,
            Contact contact,
            Map<String, String> values) {
        for (NotificationChannel channel : CHANNELS) {
            String recipient = recipientFor(channel, contact, customerId);
            if (recipient == null
                    || messages.existsByPaymentIdAndEventNameAndChannel(
                            paymentId, eventName, channel)) {
                continue;
            }
            String templateKey = NotificationTemplates.keyFor(eventName, channel);
            messages.save(
                    new NotificationMessageEntity(
                            eventId,
                            eventName,
                            paymentId,
                            customerId,
                            channel,
                            templateKey,
                            recipient,
                            templates.render(templateKey, values)));
        }
        List<NotificationMessageEntity> pending =
                new ArrayList<>(
                        messages.findByPaymentIdAndEventNameAndStatus(
                                paymentId, eventName, NotificationStatus.PENDING));
        pending.sort(Comparator.comparingInt(message -> CHANNELS.indexOf(message.getChannel())));
        return pending;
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
}
