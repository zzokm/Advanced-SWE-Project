package com.paylink.payment.port;

import java.util.UUID;

/** Tells the payment flow whether an agent exists and can receive commission. */
public interface AgentValidationPort {

    boolean exists(UUID agentId);
}
