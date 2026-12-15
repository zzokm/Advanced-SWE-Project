package com.paylink.notifications.port;

import java.util.UUID;

/** Contact details of a customer. Provided by the Accounts module. */
public interface RecipientContactPort {

    Contact contactFor(UUID customerId);
}
