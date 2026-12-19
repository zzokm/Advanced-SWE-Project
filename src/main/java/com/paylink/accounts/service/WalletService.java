package com.paylink.accounts.service;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.RefundOperations;
import com.paylink.accounts.api.RefundResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.domain.Bucket;
import com.paylink.accounts.domain.Direction;
import com.paylink.accounts.domain.EntryType;
import com.paylink.accounts.persistence.HoldEntity;
import com.paylink.accounts.persistence.HoldRepository;
import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.persistence.WalletRepository;
import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import com.paylink.accounts.api.WalletTopUpRecorded;
import com.paylink.accounts.persistence.WalletEntity;
import org.springframework.transaction.annotation.Transactional;

/** Wallet operations. Every change is written as ledger lines, never as an edited balance. */
@Service
public class WalletService implements WalletOperations, RefundOperations {

    private static final Set<EntryType> CREDIT_TYPES =
            Set.of(EntryType.TOP_UP, EntryType.REFUND, EntryType.COMMISSION_CREDIT, EntryType.FEE_INCOME);
    private static final String ACTOR_TYPE = "SYSTEM";
    private static final String ACTOR_ID = "wallet-service";

    private final WalletRepository wallets;
    private final HoldRepository holds;
    private final LedgerEntryRepository ledger;
    private final AuditPort audit;
    private final ApplicationEventPublisher events;

    public WalletService(
            WalletRepository wallets,
            HoldRepository holds,
            LedgerEntryRepository ledger,
            AuditPort audit, ApplicationEventPublisher events) {
        this.wallets = wallets;
        this.holds = holds;
        this.ledger = ledger;
        this.audit = audit;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public Balances getBalances(UUID walletId) {
        if (!wallets.existsById(walletId)) {
            throw new WalletNotFoundException(walletId);
        }
        return balancesOf(walletId);
    }

    @Override
    @Transactional
    public void credit(UUID walletId, BigDecimal amount, String entryType, String correlationId) {
        EntryType type = parseCreditType(entryType);
        BigDecimal normalizedAmount = requireValidAmount(amount);
        String reference = requireReference(correlationId);
        WalletEntity wallet = lockWallet(walletId);
        Optional<LedgerEntryEntity> existing =
                ledger.findFirstByWalletIdAndCorrelationIdAndEntryType(walletId, reference, type);
        if (existing.isPresent()) {
            if (existing.get().getAmount().compareTo(normalizedAmount) != 0) {
                throw new IllegalStateException("Credit amount mismatch for reference: " + reference);
            }
            return; // same operation repeated: nothing more to do
        }
        var entry = ledger.save(
                line(walletId, null, null, type, Direction.CREDIT, Bucket.AVAILABLE, normalizedAmount,
                        type == EntryType.TOP_UP ? "Wallet top-up (" + reference + ")" : type.name(), reference));
        if (type == EntryType.TOP_UP && "CUSTOMER".equals(wallet.getOwnerType())) {
            events.publishEvent(new WalletTopUpRecorded(entry.getId(), wallet.getOwnerId(), reference, normalizedAmount));
        }
        recordAudit(
                "WALLET_" + type.name(),
                walletId,
                type.name(),
                "{\"amount\":\"" + normalizedAmount + "\",\"reference\":\"" + reference + "\"}");
    }

    @Override
    @Transactional
    public HoldResult hold(UUID walletId, UUID paymentId, BigDecimal amount) {
        BigDecimal normalizedAmount = requireValidAmount(amount);
        UUID paymentRef = requirePaymentId(paymentId);
        lockWallet(walletId); // serializes concurrent payments on this wallet

        Optional<HoldEntity> existing = holds.findByPaymentIdForUpdate(paymentRef);
        if (existing.isPresent()) {
            HoldEntity hold = existing.get();
            if (!hold.getWalletId().equals(walletId)) {
                throw new IllegalStateException("Hold belongs to a different wallet: " + paymentRef);
            }
            if (hold.getAmount().compareTo(normalizedAmount) != 0) {
                throw new IllegalStateException("Hold amount mismatch for payment: " + paymentRef);
            }
            if (HoldEntity.ACTIVE.equals(hold.getStatus())) {
                return HoldResult.HELD; // same payment repeated: money is already held
            }
            throw new IllegalStateException("Cannot hold payment with status " + hold.getStatus());
        }

        if (balancesOf(walletId).available().compareTo(normalizedAmount) < 0) {
            return HoldResult.INSUFFICIENT_FUNDS;
        }
        HoldEntity hold = holds.save(new HoldEntity(walletId, paymentRef, normalizedAmount));
        String ref = paymentRef.toString();
        ledger.save(
                line(walletId, paymentRef, hold.getId(), EntryType.HOLD_CREATED, Direction.DEBIT,
                        Bucket.AVAILABLE, normalizedAmount, "Funds held for payment", ref));
        ledger.save(
                line(walletId, paymentRef, hold.getId(), EntryType.HOLD_CREATED, Direction.CREDIT,
                        Bucket.HELD, normalizedAmount, "Funds held for payment", ref));
        recordAudit(
                "WALLET_HOLD_CREATED",
                walletId,
                "Funds held for payment",
                "{\"paymentId\":\"" + paymentRef + "\",\"amount\":\"" + normalizedAmount + "\"}");
        return HoldResult.HELD;
    }

    @Override
    @Transactional
    public void release(UUID paymentId) {
        UUID paymentRef = requirePaymentId(paymentId);
        HoldEntity hold = findHoldForUpdate(paymentRef);
        lockWallet(hold.getWalletId());
        hold = findHoldForUpdate(paymentRef);
        if (HoldEntity.RELEASED.equals(hold.getStatus())) {
            return;
        }
        requireActive(hold, "release");
        hold.markReleased();
        String ref = paymentRef.toString();
        ledger.save(
                line(hold.getWalletId(), paymentRef, hold.getId(), EntryType.HOLD_RELEASED,
                        Direction.DEBIT, Bucket.HELD, hold.getAmount(), "Hold released", ref));
        ledger.save(
                line(hold.getWalletId(), paymentRef, hold.getId(), EntryType.HOLD_RELEASED,
                        Direction.CREDIT, Bucket.AVAILABLE, hold.getAmount(), "Hold released",
                        ref));
        recordAudit(
                "WALLET_HOLD_RELEASED",
                hold.getWalletId(),
                "Hold released",
                "{\"paymentId\":\"" + paymentRef + "\",\"amount\":\"" + hold.getAmount() + "\"}");
    }

    @Override
    @Transactional
    public void charge(UUID paymentId) {
        UUID paymentRef = requirePaymentId(paymentId);
        HoldEntity hold = findHoldForUpdate(paymentRef);
        lockWallet(hold.getWalletId());
        hold = findHoldForUpdate(paymentRef);
        if (HoldEntity.CAPTURED.equals(hold.getStatus())) {
            return;
        }
        requireActive(hold, "charge");
        hold.markCaptured();
        ledger.save(
                line(hold.getWalletId(), paymentRef, hold.getId(), EntryType.HOLD_CAPTURED,
                        Direction.DEBIT, Bucket.HELD, hold.getAmount(), "Payment charged",
                        paymentRef.toString()));
        recordAudit(
                "WALLET_HOLD_CAPTURED",
                hold.getWalletId(),
                "Payment charged",
                "{\"paymentId\":\"" + paymentRef + "\",\"amount\":\"" + hold.getAmount() + "\"}");
    }

    private Balances balancesOf(UUID walletId) {
        return new Balances(sum(walletId, Bucket.AVAILABLE), sum(walletId, Bucket.HELD));
    }

    private BigDecimal sum(UUID walletId, Bucket bucket) {
        BigDecimal total = ledger.sumBucket(walletId, bucket);
        return total == null ? BigDecimal.ZERO.setScale(2) : total;
    }

    @Override
    @Transactional
    public RefundResult refundCompletedPayment(UUID paymentId, UUID refundId) {
        UUID paymentRef = requirePaymentId(paymentId);
        String reference = requireReference(refundId == null ? null : refundId.toString());
        HoldEntity hold = findHoldForUpdate(paymentRef);
        UUID walletId = hold.getWalletId();
        lockWallet(walletId);
        hold = findHoldForUpdate(paymentRef);
        if (ledger.existsByWalletIdAndCorrelationIdAndEntryType(
                walletId, reference, EntryType.REFUND)) {
            return RefundResult.ALREADY_REFUNDED;
        }
        if (!HoldEntity.CAPTURED.equals(hold.getStatus())) {
            throw new IllegalStateException(
                    "Only a charged payment can be refunded, but the hold is " + hold.getStatus());
        }
        boolean alreadyRefunded =
                ledger.findByPaymentIdOrderByCreatedAtAsc(paymentRef).stream()
                        .anyMatch(entry -> entry.getEntryType() == EntryType.REFUND);
        if (alreadyRefunded) {
            throw new IllegalStateException("Payment " + paymentRef + " has already been refunded");
        }
        ledger.save(
                line(walletId, paymentRef, hold.getId(), EntryType.REFUND, Direction.CREDIT,
                        Bucket.AVAILABLE, hold.getAmount(), "Refund of completed payment",
                        reference));
        recordAudit(
                "WALLET_REFUND_CREDITED",
                walletId,
                "Refund of completed payment",
                "{\"paymentId\":\"" + paymentRef + "\",\"refundId\":\"" + reference
                        + "\",\"amount\":\"" + hold.getAmount() + "\"}");
        return RefundResult.REFUNDED;
    }

    private WalletEntity lockWallet(UUID walletId) {
        return wallets.findByIdForUpdate(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
    }

    private HoldEntity findHoldForUpdate(UUID paymentId) {
        return holds.findByPaymentIdForUpdate(paymentId)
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

    private BigDecimal requireValidAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) {
            throw new IllegalArgumentException("Amount must be positive with at most 2 decimals");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private String requireReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Correlation/reference id is required");
        }
        return reference;
    }

    private UUID requirePaymentId(UUID paymentId) {
        return Objects.requireNonNull(paymentId, "paymentId is required");
    }

    private void recordAudit(String action, UUID walletId, String reason, String metadata) {
        audit.record(
                AuditEntry.byCurrentActor(action, "WALLET", walletId, reason)
                        .withMetadata(metadata));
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
