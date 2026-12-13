package com.paylink.payment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.persistence.PaymentJpaRepository;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-8 at the API level: an inquiry shows the bill, fee and total and creates no payment, no hold
 * and no ledger entry. Bad amounts are refused before the customer pays.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BillInquiryApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CustomerService customers;
    @Autowired WalletOperations wallet;
    @Autowired PaymentJpaRepository paymentRows;

    @MockBean BillInquiryPort billInquiry;
    @MockBean FeeCalculationPort fees;

    @Test
    void anInquiryShowsTheFeeAndTotalAndMovesNoMoney() throws Exception {
        RegisteredCustomer customer = registerCustomer();
        when(billInquiry.inquire(any(), any(), any(), any()))
                .thenReturn(BillInquiryPort.InquiryResult.success(new BigDecimal("350.00")));
        when(fees.calculateFee(any(), any(), any())).thenReturn(new BigDecimal("2.50"));

        mvc.perform(
                        post("/api/v1/payments/inquiry")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(customer, "METER-123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billAmount").value(350.00))
                .andExpect(jsonPath("$.feeAmount").value(2.50))
                .andExpect(jsonPath("$.totalAmount").value(352.50))
                .andExpect(jsonPath("$.remainingDailyLimit").value(4647.50));

        Balances balances = wallet.getBalances(customer.walletId());
        assertThat(balances.available()).isEqualByComparingTo("500.00");
        assertThat(balances.held()).isEqualByComparingTo("0.00");
        assertThat(paymentRows.findAll())
                .noneMatch(row -> customer.customerId().equals(row.getCustomerId()));
    }

    @Test
    void anInquiryOverTheSinglePaymentMaximumIsA422() throws Exception {
        RegisteredCustomer customer = registerCustomer();
        when(billInquiry.inquire(any(), any(), any(), any()))
                .thenReturn(BillInquiryPort.InquiryResult.success(new BigDecimal("20000.00")));
        when(fees.calculateFee(any(), any(), any())).thenReturn(new BigDecimal("0.00"));

        mvc.perform(
                        post("/api/v1/payments/inquiry")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(customer, "METER-123")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(
                        "Payment amount must be between 5.00 EGP and 10,000.00 EGP"));
    }

    @Test
    void aBillerThatCannotAnswerIsA502() throws Exception {
        RegisteredCustomer customer = registerCustomer();
        when(billInquiry.inquire(any(), any(), any(), any()))
                .thenReturn(BillInquiryPort.InquiryResult.failure("AquaCo returned error 42"));

        mvc.perform(
                        post("/api/v1/payments/inquiry")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(customer, "METER-123")))
                .andExpect(status().isBadGateway());
    }

    @Test
    void aBlankReferenceIsA400() throws Exception {
        RegisteredCustomer customer = registerCustomer();

        mvc.perform(
                        post("/api/v1/payments/inquiry")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(customer, " ")))
                .andExpect(status().isBadRequest());
    }

    private RegisteredCustomer registerCustomer() {
        RegisteredCustomer customer =
                customers.register("Inquiry Customer", uniquePhone(), null);
        wallet.credit(
                customer.walletId(),
                new BigDecimal("500.00"),
                "TOP_UP",
                "seed-" + UUID.randomUUID());
        return customer;
    }

    private String body(RegisteredCustomer customer, String reference) throws Exception {
        return json.writeValueAsString(
                Map.of(
                        "customerId", customer.customerId().toString(),
                        "billerId", UUID.randomUUID().toString(),
                        "serviceId", UUID.randomUUID().toString(),
                        "customerReference", reference));
    }

    private String uniquePhone() {
        return String.format("012%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
