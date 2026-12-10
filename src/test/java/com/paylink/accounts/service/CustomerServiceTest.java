package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import(CustomerService.class)
class CustomerServiceTest {

    @Autowired CustomerService service;
    @Autowired CustomerRepository customers;
    @Autowired WalletRepository wallets;

    @Test
    void registrationCreatesOneBasicCustomerAndOneWallet() {
        RegisteredCustomer result = service.register("Sara Ali", "01012345678", null);

        assertThat(result.verificationLevel()).isEqualTo("BASIC");
        assertThat(customers.count()).isEqualTo(1);
        assertThat(wallets.count()).isEqualTo(1);
        WalletEntity wallet = wallets.findById(result.walletId()).orElseThrow();
        assertThat(wallet.getOwnerId()).isEqualTo(result.customerId());
        assertThat(wallet.getOwnerType()).isEqualTo("CUSTOMER");
    }

    @Test
    void aPhoneNumberCanOnlyRegisterOnce() {
        service.register("Sara Ali", "01012345678", null);

        assertThatThrownBy(() -> service.register("Another Sara", "01012345678", null))
                .isInstanceOf(DuplicatePhoneException.class);
        assertThat(customers.count()).isEqualTo(1);
        assertThat(wallets.count()).isEqualTo(1);
    }

    @Test
    void invalidPhoneIsRejectedAndNothingIsCreated() {
        assertThatThrownBy(() -> service.register("Sara Ali", "12345", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(customers.count()).isZero();
        assertThat(wallets.count()).isZero();
    }

    @Test
    void blankNameIsRejected() {
        assertThatThrownBy(() -> service.register("  ", "01012345678", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void emailWithoutAtSignIsRejected() {
        assertThatThrownBy(() -> service.register("Sara Ali", "01012345678", "not-an-email"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
