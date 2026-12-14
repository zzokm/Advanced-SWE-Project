package com.paylink.notifications.port;

import java.util.UUID;

/** Display name of a biller. Provided by the Biller Catalog module. */
public interface BillerNameLookupPort {

    String nameOf(UUID billerId);
}
