package com.paylink.accounts.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.DuplicatePhoneException;
import com.paylink.accounts.service.RegisteredCustomer;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired MockMvc mvc;
    @MockBean CustomerService customers;
    @MockBean com.paylink.notifications.inbox.WorkspaceSessions sessions;

    @Test
    void registrationReturns201WithTheNewIds() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        when(customers.register(any(), any(), any()))
                .thenReturn(new RegisteredCustomer(customerId, walletId, "BASIC"));

        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Sara Ali\",\"phone\":\"01012345678\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.verificationLevel").value("BASIC"));
    }

    @Test
    void duplicatePhoneReturns409() throws Exception {
        when(customers.register(any(), any(), any()))
                .thenThrow(new DuplicatePhoneException("01012345678"));

        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Sara Ali\",\"phone\":\"01012345678\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidPhoneReturns400() throws Exception {
        when(customers.register(any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Phone must be an Egyptian mobile number"));

        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Sara Ali\",\"phone\":\"123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingNameReturns400() throws Exception {
        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"phone\":\"01012345678\"}"))
                .andExpect(status().isBadRequest());
    }
}
