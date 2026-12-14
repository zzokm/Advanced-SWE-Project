package com.paylink.notifications.placeholder;

import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Accounts module exposes customer contact details (Roaa). Delete this class
 * when the real adapter exists.
 */
@Component
class PlaceholderRecipientContactAdapter implements RecipientContactPort {

    @Override
    public Contact contactFor(UUID customerId) {
        return new Contact("+200000000000", "placeholder@paylink.invalid");
    }
}
