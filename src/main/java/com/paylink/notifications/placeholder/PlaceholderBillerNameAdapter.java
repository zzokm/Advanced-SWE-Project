package com.paylink.notifications.placeholder;

import com.paylink.notifications.port.BillerNameLookupPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Biller Catalog can return a name for a biller id (Yehia). Delete this class
 * when the real adapter exists.
 */
@Component
class PlaceholderBillerNameAdapter implements BillerNameLookupPort {

    @Override
    public String nameOf(UUID billerId) {
        return "biller " + billerId.toString().substring(0, 8);
    }
}
