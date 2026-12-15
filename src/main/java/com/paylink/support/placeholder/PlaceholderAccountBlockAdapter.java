package com.paylink.support.placeholder;

import com.paylink.support.port.AccountBlockPort;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Fraud module offers a block and unblock port (Joy). It remembers blocks in
 * memory only: they are lost on restart and the fraud check does not see them. Delete this class
 * when the real adapter exists.
 */
@Component
class PlaceholderAccountBlockAdapter implements AccountBlockPort {

    private static final Logger log = LoggerFactory.getLogger(PlaceholderAccountBlockAdapter.class);

    private final Set<UUID> blocked = ConcurrentHashMap.newKeySet();

    @Override
    public boolean isBlocked(UUID customerId) {
        return blocked.contains(customerId);
    }

    @Override
    public void block(UUID customerId, String reason) {
        log.warn("PLACEHOLDER: blocking {} is not enforced by the fraud check yet", customerId);
        blocked.add(customerId);
    }

    @Override
    public void unblock(UUID customerId) {
        blocked.remove(customerId);
    }
}
