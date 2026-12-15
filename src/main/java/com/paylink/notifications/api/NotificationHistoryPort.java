package com.paylink.notifications.api;

import java.util.List;
import java.util.UUID;

/** Read-only history of the notifications sent for a payment. */
public interface NotificationHistoryPort {

    List<NotificationView> historyOf(UUID paymentId);
}
