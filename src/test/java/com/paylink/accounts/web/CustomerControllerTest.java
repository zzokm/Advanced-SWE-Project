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

    @Test
    void signInReturns200WithWalletIdsAndSessionHeader() throws Exception {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        when(customers.findByIdentifier("sara@example.com"))
                .thenReturn(
                        new com.paylink.accounts.service.CustomerView(
                                customerId, "Sara Ali", "01012345678", "sara@example.com", "BASIC", walletId));
        when(sessions.issue(customerId)).thenReturn("session-token");

        mvc.perform(
                        post("/api/v1/customers/sign-in")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"identifier\":\"sara@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                                .string("X-PayLink-Session", "session-token"))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.verificationLevel").value("BASIC"));
    }

    @Test
    void signInWithUnknownIdentifierReturns404() throws Exception {
        when(customers.findByIdentifier("01099999999"))
                .thenThrow(
                        new com.paylink.accounts.service.CustomerNotFoundException(
                                "No wallet found for that email or phone number", true));

        mvc.perform(
                        post("/api/v1/customers/sign-in")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"identifier\":\"01099999999\"}"))
                .andExpect(status().isNotFound());
    }
}
