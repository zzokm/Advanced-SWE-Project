package com.paylink.payment.web;

import com.paylink.payment.api.BillInquiryCommand;
import com.paylink.payment.api.BillInquiryResult;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.service.PaymentService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Payment processing API (FR-9, FR-10). */
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    /**
     * Pays a bill from a wallet. The same {@code Idempotency-Key} with the same body returns the
     * original result and does not charge twice (hard case #1).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResult initiate(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody InitiatePaymentRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key header is required");
        }
        return payments.initiate(
                new PaymentCommand(
                        request.customerId(),
                        request.walletId(),
                        request.billerId(),
                        request.serviceId(),
                        request.billAmount(),
                        idempotencyKey.trim(),
                        request.agentId(),
                        request.customerInput()));
    }

    /**
     * Asks the biller what the customer owes and shows the fee and total. Creates no payment and
     * moves no money.
     */
    @PostMapping("/inquiry")
    public BillInquiryResult inquire(@Valid @RequestBody BillInquiryRequest request) {
        return payments.inquire(
                new BillInquiryCommand(
                        request.customerId(),
                        request.billerId(),
                        request.serviceId(),
                        request.customerReference() == null ? null : request.customerReference().trim(),
                        request.customerInput()));
    }

    /** Returns the current state of one payment (used by support and by the retry worker). */
    @GetMapping("/{paymentId}")
    public PaymentResult get(@PathVariable UUID paymentId) {
        return payments.getById(paymentId);
    }
}
