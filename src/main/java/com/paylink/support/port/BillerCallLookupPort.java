package com.paylink.support.port;

import java.util.List;
import java.util.UUID;

/** Read-only biller-call history. Provided by the Payment module. */
public interface BillerCallLookupPort {

    List<BillerCallLine> callsFor(UUID paymentId);
}
