package com.paylink.support.placeholder;

import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Payment module can find a payment by reference (Joy). It finds nothing, so
 * every search answers "payment not found". Delete this class when the real adapter exists.
 */
@Component
class PlaceholderPaymentSearchAdapter implements PaymentSearchPort {

    @Override
    public Optional<PaymentDetail> findByReference(String paymentReference) {
        return Optional.empty();
    }
}
