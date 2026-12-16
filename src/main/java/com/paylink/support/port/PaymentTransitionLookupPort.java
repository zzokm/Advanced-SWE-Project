package com.paylink.support.port;

import java.util.List;
import java.util.UUID;

/** Read-only state-transition history. Provided by the Payment module. */
public interface PaymentTransitionLookupPort {

    List<TransitionLine> transitionsFor(UUID paymentId);
}
