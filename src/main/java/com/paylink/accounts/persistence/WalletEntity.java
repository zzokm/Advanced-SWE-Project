package com.paylink.accounts.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** A wallet. It has no balance field: balances are computed from the ledger. */
@Entity
@Table(name = "wallets")
public class WalletEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "owner_type", nullable = false)
    private String ownerType;

    @Column(nullable = false)
    private String status = "ACTIVE";

    protected WalletEntity() {}

    public WalletEntity(UUID ownerId, String ownerType) {
        this.ownerId = ownerId;
        this.ownerType = ownerType;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public String getStatus() {
        return status;
    }
}
