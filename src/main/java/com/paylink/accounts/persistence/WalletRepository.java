package com.paylink.accounts.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletRepository extends JpaRepository<WalletEntity, UUID> {

    /**
     * Loads a wallet and locks its row until the transaction ends. Two payments on the same wallet
     * therefore run one after the other, so the balance can never go negative (hard case #4).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WalletEntity w where w.id = :id")
    Optional<WalletEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<WalletEntity> findByOwnerIdAndOwnerType(UUID ownerId, String ownerType);
}
