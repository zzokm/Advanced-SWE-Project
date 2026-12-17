package com.paylink.payment.placeholder;

import com.paylink.payment.port.CallbackStatePort;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Temporary placeholder for J-CB-01 until Joy implements the idempotent payment-state update for
 * verified TopUpNet callbacks.
 */
@Component
public class PlaceholderCallbackStateAdapter implements CallbackStatePort {

    private static final Logger log =
            LoggerFactory.getLogger(PlaceholderCallbackStateAdapter.class);

    @Override
    public CallbackApplyResult applyVerifiedCallback(CallbackCommand command) {
        log.info(
                "Placeholder J-CB-01 invoked for callbackEventId={} paymentReference={} outcome={}",
                command.callbackEventId(),
                command.paymentReference(),
                command.outcome());
        UUID placeholderId = UUID.nameUUIDFromBytes(command.paymentReference().getBytes());
        return new CallbackApplyResult(
                ApplyStatus.PLACEHOLDER_RECORDED,
                placeholderId,
                placeholderId,
                placeholderId,
                null,
                placeholderId,
                placeholderId,
                "0.00",
                "0.00",
                "0.00");
    }
}
