package com.paylink.payment.fees;

import com.paylink.accounts.service.SystemWalletService;
import com.paylink.payment.port.AgentValidationPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** An agent is valid when it has a wallet to receive commission. */
@Component
public class AgentWalletChecker implements AgentValidationPort {

    private final SystemWalletService systemWallets;

    public AgentWalletChecker(SystemWalletService systemWallets) {
        this.systemWallets = systemWallets;
    }

    @Override
    public boolean exists(UUID agentId) {
        return systemWallets.agentWalletId(agentId).isPresent();
    }
}
