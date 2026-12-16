package com.paylink.notifications.adapter;

import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.notifications.port.Contact;
import com.paylink.notifications.port.RecipientContactPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Looks up customer phone and email from the Accounts module. */
@Component
public class CustomerRecipientContactAdapter implements RecipientContactPort {

    private final CustomerRepository customers;

    public CustomerRecipientContactAdapter(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    public Contact contactFor(UUID customerId) {
        return customers
                .findById(customerId)
                .map(c -> new Contact(c.getPhone(), c.getEmail()))
                .orElseGet(() -> new Contact(null, null));
    }
}
