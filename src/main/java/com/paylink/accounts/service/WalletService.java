package com.paylink.accounts.service;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.HoldEntity;
import com.paylink.accounts.persistence.HoldRepository;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.persistence.WalletRepository;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Wallet operations. Every change is written as ledger lines, never as an edited balance. */
@Service
public class WalletService implements WalletOperations {

    private static final Set<EntryType> CREDIT_TYPES =
            Set.of(EntryType.TOP_UP, EntryType.REFUND, EntryType.COMMISSION_CREDIT);
    private static final String ACTOR_TYPE = "SYSTEM";
    private static final String ACTOR_ID = "wallet-service";

    private final WalletRepository wallets;
    private final HoldRepository holds;
    private final LedgerEntryRepository ledger;

    public WalletService(
            WalletRepository wallets, HoldRepository holds, LedgerEntryRepository ledger) {
        this.wallets = wallets;
        this.holds = holds;
        this.ledger = ledger;
    }

    @Override
    @Transactional(readOnly = true)
    public Balances getBalances(UUID walletId) {
        if (!wallets.existsById(walletId)) {
            throw new IllegalArgumentException("Wallet not found: " + walletId);
        }
        return balancesOf(walletId);
    }

    @Override
    @Transactional
    public void credit(UUID walletId, BigDecimal amount, String entryType, String correlationId) {
        EntryType type = parseCreditType(entryType);
        requireValidAmount(amount);
        lockWallet(walletId);
        if (ledger.existsByWalletIdAndCorrelationIdAndEntryType(walletId, correlationId, type)) {
            return; // same operation repeated: nothing more to do
        }
        ledger.save(
                line(walletId, null, null, type, Direction.CREDIT, Bucket.AVAILABLE, amount,
                        type.name(), correlationId));
    }

    @Override
    @Transactional
    public HoldResult hold(UUID walletId, UUID paymentId, BigDecimal amount) {
        requireValidAmount(amount);
        lockWallet(walletId); // serializes concurrent payments on this wallet
        if (holds.findByPaymentId(paymentId).isPresent()) {
            return HoldResult.HELD; // same payment repeated: money is already held
        }
        if (balancesOf(walletId).available().compareTo(amount) < 0) {
            return HoldResult.INSUFFICIENT_FUNDS;
        }
        HoldEntity hold = holds.save(new HoldEntity(walletId, paymentId, amount));
        String ref = paymentId.toString();
        ledger.save(
                line(walletId, paymentId, hold.getId(), EntryType.HOLD_CREATED, Direction.DEBIT,
                        Bucket.AVAILABLE, amount, "Funds held for payment", ref));
        ledger.save(
                line(walletId, paymentId, hold.getId(), EntryType.HOLD_CREATED, Direction.CREDIT,
                        Bucket.HELD, amount, "Funds held for payment", ref));
        return HoldResult.HELD;
    }

    @Override
    @Transactional
    public void release(UUID paymentId) {
        HoldEntity hold = findHold(paymentId);
        lockWallet(hold.getWalletId());
        if (HoldEntity.RELEASED.equals(hold.getStatus())) {
            return;
        }
        requireActive(hold, "release");
        hold.markReleased();
        String ref = paymentId.toString();
        ledger.save(
                line(hold.getWalletId(), paymentId, hold.getId(), EntryType.HOLD_RELEASED,
                        Direction.DEBIT, Bucket.HELD, hold.getAmount(), "Hold released", ref));
        ledger.save(
                line(hold.getWalletId(), paymentId, hold.getId(), EntryType.HOLD_RELEASED,
                        Direction.CREDIT, Bucket.AVAILABLE, hold.getAmount(), "Hold released",
                        ref));
    }

    @Override
    @Transactional
    public void charge(UUID paymentId) {
        HoldEntity hold = findHold(paymentId);
        lockWallet(hold.getWalletId());
        if (HoldEntity.CAPTURED.equals(hold.getStatus())) {
            return;
        }
        requireActive(hold, "charge");
        hold.markCaptured();
        ledger.save(
                line(hold.getWalletId(), paymentId, hold.getId(), EntryType.HOLD_CAPTURED,
                        Direction.DEBIT, Bucket.HELD, hold.getAmount(), "Payment charged",
                        paymentId.toString()));
    }

    private Balances balancesOf(UUID walletId) {
        return new Balances(sum(walletId, Bucket.AVAILABLE), sum(walletId, Bucket.HELD));
    }

    private BigDecimal sum(UUID walletId, Bucket bucket) {
        BigDecimal total = ledger.sumBucket(walletId, bucket);
        return total == null ? BigDecimal.ZERO.setScale(2) : total;
    }

    private void lockWallet(UUID walletId) {
        wallets.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Wallet not found: " + walletId));
    }

    private HoldEntity findHold(UUID paymentId) {
        return holds.findByPaymentId(paymentId)
                .orElseThrow(
                        () -> new IllegalArgumentException("No hold for payment: " + paymentId));
    }

    private void requireActive(HoldEntity hold, String action) {
        if (!HoldEntity.ACTIVE.equals(hold.getStatus())) {
            throw new IllegalStateException(
                    "Cannot " + action + " a hold that is " + hold.getStatus());
        }
    }

    private EntryType parseCreditType(String entryType) {
        try {
            EntryType type = EntryType.valueOf(entryType);
            if (CREDIT_TYPES.contains(type)) {
                return type;
            }
        } catch (IllegalArgumentException | NullPointerException ignored) {
            // fall through to the error below
        }
        throw new IllegalArgumentException("Not a credit type: " + entryType);
    }

    private void requireValidAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) {
            throw new IllegalArgumentException("Amount must be positive with at most 2 decimals");
        }
    }

    private LedgerEntryEntity line(
            UUID walletId,
            UUID paymentId,
            UUID holdId,
            EntryType type,
            Direction direction,
            Bucket bucket,
            BigDecimal amount,
            String reason,
            String correlationId) {
        return new LedgerEntryEntity(
                walletId, paymentId, holdId, type, direction, bucket, amount, reason, ACTOR_TYPE,
                ACTOR_ID, correlationId);
    }
}
