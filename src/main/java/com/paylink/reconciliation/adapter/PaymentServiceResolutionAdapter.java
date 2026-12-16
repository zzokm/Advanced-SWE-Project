package com.paylink.reconciliation.adapter;

import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.service.PaymentService;
import com.paylink.reconciliation.port.PaymentResolutionPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Resolves Unknown payments through the Payment module's own rules. */
@Component
class PaymentServiceResolutionAdapter implements PaymentResolutionPort {

    private final PaymentService payments;

    PaymentServiceResolutionAdapter(PaymentService payments) {
        this.payments = payments;
    }

    @Override
    public void confirmUnknownAsCompleted(UUID paymentId, String billerReference) {
        payments.applyBillerResult(
                paymentId,
                BillerGatewayPort.BillerPaymentResult.confirmed(billerReference),
                com.paylink.payment.port.PaymentResolution.RECONCILIATION);
    }

    @Override
    public void failUnknown(UUID paymentId, String reason) {
        payments.markUnknownAsFailed(paymentId, reason);
    }
}
