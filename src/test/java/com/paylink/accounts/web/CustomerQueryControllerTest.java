package com.paylink.accounts.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.service.CustomerNotFoundException;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.CustomerView;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomerController.class)
class CustomerQueryControllerTest {

    @Autowired MockMvc mvc;
    @MockBean CustomerService customers;
    @MockBean com.paylink.notifications.inbox.WorkspaceSessions sessions;

    @Test
    void customerIsReturnedWithLevelAndWallet() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        when(customers.find(customerId))
                .thenReturn(
                        new CustomerView(
                                customerId, "Sara Ali", "01012345678", null, "VERIFIED", walletId));

        mvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationLevel").value("VERIFIED"))
                .andExpect(jsonPath("$.walletId").value(walletId.toString()));
    }

    @Test
    void unknownCustomerReturns404() throws Exception {
        UUID customerId = UUID.randomUUID();
        when(customers.find(customerId)).thenThrow(new CustomerNotFoundException(customerId));

        mvc.perform(get("/api/v1/customers/{id}", customerId)).andExpect(status().isNotFound());
    }
}
