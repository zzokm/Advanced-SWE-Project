package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class CustomerServiceRaceTest {

    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final WalletRepository wallets = mock(WalletRepository.class);
    private final CustomerService service = new CustomerService(customers, wallets);

    @Test
    void losingThePhoneRaceIsReportedAsDuplicateNotDatabaseError() {
        when(customers.existsByPhone("01012345678")).thenReturn(false);
        when(customers.saveAndFlush(any(CustomerEntity.class)))
                .thenThrow(new DataIntegrityViolationException("unique phone"));

        assertThatThrownBy(() -> service.register("Sara Ali", "01012345678", null))
                .isInstanceOf(DuplicatePhoneException.class);
        verify(wallets, never()).save(any(WalletEntity.class));
    }
}
