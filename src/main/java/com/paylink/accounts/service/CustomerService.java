package com.paylink.accounts.service;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registers customers (FR-1). A customer always gets one wallet and starts at BASIC. */
@Service
public class CustomerService {

    /** Egyptian mobile number: 010, 011, 012 or 015 followed by 8 digits. */
    private static final Pattern MOBILE = Pattern.compile("^01[0125][0-9]{8}$");

    private final CustomerRepository customers;
    private final WalletRepository wallets;

    public CustomerService(CustomerRepository customers, WalletRepository wallets) {
        this.customers = customers;
        this.wallets = wallets;
    }

    /** Creates the customer and the wallet together, or neither. */
    @Transactional
    public RegisteredCustomer register(String name, String phone, String email) {
        String cleanName = requireName(name);
        String cleanPhone = requirePhone(phone);
        String cleanEmail = cleanEmail(email);
        if (customers.existsByPhone(cleanPhone)) {
            throw new DuplicatePhoneException(cleanPhone);
        }
        CustomerEntity customer;
        try {
            // Flush now so a concurrent registration that lost the race is reported as a
            // duplicate instead of surfacing as a database error at commit time.
            customer = customers.saveAndFlush(new CustomerEntity(cleanName, cleanPhone, cleanEmail));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicatePhoneException(cleanPhone);
        }
        WalletEntity wallet = wallets.save(new WalletEntity(customer.getId(), "CUSTOMER"));
        return new RegisteredCustomer(
                customer.getId(), wallet.getId(), customer.getVerificationLevel());
    }

    @Transactional(readOnly = true)
    public CustomerView findByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Enter your email or mobile number");
        }
        String trimmed = identifier.trim();
        CustomerEntity customer =
                (trimmed.contains("@")
                                ? customers.findFirstByEmailIgnoreCase(trimmed)
                                : customers.findByPhone(trimmed))
                        .orElseThrow(
                                () ->
                                        new CustomerNotFoundException(
                                                "No wallet found for that email or phone number",
                                                true));
        return toView(customer);
    }

    @Transactional(readOnly = true)
    public CustomerView find(UUID customerId) {
        CustomerEntity customer =
                customers.findById(customerId)
                        .orElseThrow(() -> new CustomerNotFoundException(customerId));
        return toView(customer);
    }

    private CustomerView toView(CustomerEntity customer) {
        UUID walletId =
                wallets.findByOwnerIdAndOwnerType(customer.getId(), "CUSTOMER")
                        .map(WalletEntity::getId)
                        .orElse(null);
        return new CustomerView(
                customer.getId(),
                customer.getName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getVerificationLevel(),
                walletId);
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        return name.trim();
    }

    private String requirePhone(String phone) {
        if (phone == null || !MOBILE.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Phone must be an Egyptian mobile number such as 01012345678");
        }
        return phone.trim();
    }

    private String cleanEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        if (!email.contains("@")) {
            throw new IllegalArgumentException("Email is not valid");
        }
        return email.trim();
    }
}
