package com.paylink.payment.fees;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.AgentCommissionService;
import com.paylink.accounts.service.SystemWalletService;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.port.PaymentCompletionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Records PayLink's fee income and the agent's commission (section 2.2, step 7). */
@Component
public class CompletionAccounting implements PaymentCompletionListener {

    private static final Logger log = LoggerFactory.getLogger(CompletionAccounting.class);

    private final WalletOperations wallet;
    private final SystemWalletService systemWallets;
    private final AgentCommissionService commissions;

    public CompletionAccounting(
            WalletOperations wallet,
            SystemWalletService systemWallets,
            AgentCommissionService commissions) {
        this.wallet = wallet;
        this.systemWallets = systemWallets;
        this.commissions = commissions;
    }

    @Override
    public void onCompleted(Payment payment) {
        if (payment.getFeeAmount().signum() == 0) {
            return;
        }
        wallet.credit(
                systemWallets.payLinkWalletId(),
                payment.getFeeAmount(),
                "FEE_INCOME",
                payment.getId().toString());

        if (payment.getAgentId() == null) {
            return;
        }
        systemWallets
                .agentWalletId(payment.getAgentId())
                .ifPresentOrElse(
                        agentWallet ->
                                commissions.creditCommission(
                                        agentWallet, payment.getId(), payment.getFeeAmount()),
                        () -> log.warn("No wallet for agent {}", payment.getAgentId()));
    }
}
