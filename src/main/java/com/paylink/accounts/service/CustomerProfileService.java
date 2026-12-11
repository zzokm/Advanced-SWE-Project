package com.paylink.accounts.service;

import com.paylink.accounts.api.CustomerProfile;
import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exposes the customer verification level without leaking the JPA entity. */
@Service
public class CustomerProfileService implements CustomerProfile {

    private final CustomerRepository customers;

    public CustomerProfileService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> verificationLevel(UUID customerId) {
        return customers.findById(customerId).map(CustomerEntity::getVerificationLevel);
    }
}
