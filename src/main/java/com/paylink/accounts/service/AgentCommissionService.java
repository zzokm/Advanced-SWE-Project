package com.paylink.accounts.service;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.fees.api.CommissionPort;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Pays the Agent's commission when a payment made at the Agent's terminal completes (FR-17). The
 * payment id is the reference, so a repeated call never pays twice.
 */
@Service
public class AgentCommissionService {

    private final CommissionPort commission;
    private final WalletOperations wallet;

    public AgentCommissionService(CommissionPort commission, WalletOperations wallet) {
        this.commission = commission;
        this.wallet = wallet;
    }

    /** Returns the commission paid. It is 0.00, and nothing is credited, when the fee was 0. */
    public BigDecimal creditCommission(UUID agentWalletId, UUID paymentId, BigDecimal fee) {
        BigDecimal amount = commission.commissionOn(fee);
        if (amount.signum() > 0) {
            wallet.credit(agentWalletId, amount, "COMMISSION_CREDIT", paymentId.toString());
        }
        return amount;
    }
}
