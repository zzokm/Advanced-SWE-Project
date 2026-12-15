package com.paylink.reconciliation.placeholder;

import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentSnapshot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Payment module can find payments by reference and by biller and day
 * (Joy). It finds nothing, so every listed payment is reported as unknown to PayLink. Delete this
 * class when the real adapter exists.
 */
@Component
class PlaceholderPaymentLookupAdapter implements PaymentLookupPort {

    @Override
    public Optional<PaymentSnapshot> findByReference(String paymentReference) {
        return Optional.empty();
    }

    @Override
    public List<PaymentSnapshot> findByBillerAndDay(String billerCode, LocalDate day) {
        return List.of();
    }
}
