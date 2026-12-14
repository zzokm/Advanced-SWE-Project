package com.paylink.accounts.service;

import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

/** Finds the wallets that do not belong to customers: PayLink's own and the agents'. */
@Service
public class SystemWalletService implements ApplicationRunner {

    private static final UUID PAYLINK_OWNER = new UUID(0, 1);

    private final WalletRepository wallets;

    public SystemWalletService(WalletRepository wallets) {
        this.wallets = wallets;
    }

    /** Creates PayLink's wallet on the first start. */
    @Override
    public void run(ApplicationArguments args) {
        if (wallets.findByOwnerIdAndOwnerType(PAYLINK_OWNER, "PAYLINK").isEmpty()) {
            wallets.save(new WalletEntity(PAYLINK_OWNER, "PAYLINK"));
        }
    }

    public UUID payLinkWalletId() {
        return wallets.findByOwnerIdAndOwnerType(PAYLINK_OWNER, "PAYLINK")
                .map(WalletEntity::getId)
                .orElseThrow(() -> new IllegalStateException("PayLink wallet is missing"));
    }

    public Optional<UUID> agentWalletId(UUID agentId) {
        return wallets.findByOwnerIdAndOwnerType(agentId, "AGENT").map(WalletEntity::getId);
    }
}
