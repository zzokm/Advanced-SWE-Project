package com.paylink.notifications.inbox;

import com.paylink.accounts.api.WalletTopUpRecorded;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.payment.api.PaymentAttentionRequired;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class CustomerActivityInboxListener {
    private final NotificationMessageRepository messages;

    CustomerActivityInboxListener(NotificationMessageRepository messages) {
        this.messages = messages;
    }

    @EventListener
    void onTopUp(WalletTopUpRecorded topUp) {
        var notice = new NotificationMessageEntity(
                topUp.ledgerEntryId(), "wallet.topup", null, topUp.customerId(),
                NotificationChannel.PUSH, "wallet.topup", topUp.customerId().toString(),
                "Wallet top-up " + topUp.reference() + " received: " + topUp.amount().toPlainString() + " EGP.");
        notice.markDelivered();
        messages.save(notice);
    }
    @EventListener
    void onPaymentAttentionRequired(PaymentAttentionRequired payment) {
        String eventName = payment.pending() ? "payment.pending" : "payment.rejected";
        if (messages.existsByPaymentIdAndEventNameAndChannel(payment.paymentId(), eventName, NotificationChannel.PUSH)) {
            return;
        }
        String description = payment.pending()
                ? " is awaiting biller confirmation. Funds remain held."
                : " was rejected. Your wallet was not charged.";
        var notice = new NotificationMessageEntity(
                UUID.randomUUID(), eventName, payment.paymentId(), payment.customerId(),
                NotificationChannel.PUSH, eventName, payment.customerId().toString(),
                "Payment " + payment.reference() + description);
        notice.markDelivered();
        messages.save(notice);
    }
}
