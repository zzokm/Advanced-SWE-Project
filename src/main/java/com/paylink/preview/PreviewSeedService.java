package com.paylink.preview;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds and reseeds a dedicated, realistic, and traceable preview wallet in PostgreSQL.
 * Reseeds automatically on every application startup/redeployment while remaining completely
 * isolated from live customer wallets.
 */
@Service
public class PreviewSeedService {

    private static final Logger log = LoggerFactory.getLogger(PreviewSeedService.class);

    public static final UUID PREVIEW_CUSTOMER_ID =
            UUID.fromString("00000000-0000-4000-8000-000000000101");
    public static final UUID PREVIEW_WALLET_ID =
            UUID.fromString("00000000-0000-4000-8000-000000000201");
    public static final String PREVIEW_NAME = "Nadia El-Masry (Preview)";
    public static final String PREVIEW_PHONE = "+201099990001";
    public static final String PREVIEW_EMAIL = "preview@paylink.eg";
    public static final String PREVIEW_VERIFICATION_LEVEL = "VERIFIED";
    public static final String SEED_ACTOR_ID = "preview-seeder";

    private final JdbcTemplate jdbc;
    private final PreviewProperties properties;
    private volatile Instant lastSeededAt;

    public PreviewSeedService(JdbcTemplate jdbc, PreviewProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onApplicationReady() {
        if (properties.isSeedOnStartup()) {
            reseedPreviewWallet();
        }
    }

    @Transactional
    public PreviewAccountView getOrSeedAccount() {
        Integer count =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM wallets WHERE id = ?",
                        Integer.class,
                        PREVIEW_WALLET_ID);
        if (count == null || count == 0) {
            return reseedPreviewWallet();
        }
        List<Map<String, Object>> rows =
                jdbc.queryForList(
                        "SELECT id, name, phone, email, verification_level FROM customers WHERE id = ?",
                        PREVIEW_CUSTOMER_ID);
        if (rows.isEmpty()) {
            return reseedPreviewWallet();
        }
        Map<String, Object> c = rows.getFirst();
        return new PreviewAccountView(
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID,
                String.valueOf(c.get("verification_level")),
                String.valueOf(c.get("name")),
                String.valueOf(c.get("phone")),
                c.get("email") != null ? String.valueOf(c.get("email")) : PREVIEW_EMAIL,
                lastSeededAt != null ? lastSeededAt : Instant.now(),
                true);
    }

    @Transactional
    public PreviewAccountView reseedPreviewWallet() {
        Instant now = Instant.now();

        // Clean previous preview rows in dependency order without affecting live customer wallets.
        jdbc.update(
                "DELETE FROM audit_log WHERE actor_id = ? OR entity_id IN (?, ?)",
                SEED_ACTOR_ID,
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID);
        jdbc.update("DELETE FROM notification_messages WHERE customer_id = ?", PREVIEW_CUSTOMER_ID);
        jdbc.update("DELETE FROM completed_payment_refunds WHERE customer_id = ?", PREVIEW_CUSTOMER_ID);
        jdbc.update("DELETE FROM verification_requests WHERE customer_id = ?", PREVIEW_CUSTOMER_ID);
        jdbc.update("DELETE FROM fraud_account_blocks WHERE customer_id = ?", PREVIEW_CUSTOMER_ID);
        jdbc.update("DELETE FROM ledger_entries WHERE wallet_id = ?", PREVIEW_WALLET_ID);
        jdbc.update("DELETE FROM holds WHERE wallet_id = ?", PREVIEW_WALLET_ID);
        jdbc.update(
                "DELETE FROM payment_state_transitions WHERE payment_id IN "
                        + "(SELECT id FROM payments WHERE wallet_id = ?)",
                PREVIEW_WALLET_ID);
        jdbc.update(
                "DELETE FROM biller_calls WHERE payment_id IN "
                        + "(SELECT id FROM payments WHERE wallet_id = ?)",
                PREVIEW_WALLET_ID);
        jdbc.update("DELETE FROM payments WHERE wallet_id = ?", PREVIEW_WALLET_ID);
        jdbc.update("DELETE FROM wallets WHERE id = ?", PREVIEW_WALLET_ID);
        jdbc.update("DELETE FROM customers WHERE id = ?", PREVIEW_CUSTOMER_ID);

        // 1. Insert isolated preview customer and wallet
        Timestamp createdTs = Timestamp.from(now.minus(14, ChronoUnit.DAYS));
        jdbc.update(
                "INSERT INTO customers (id, name, phone, email, verification_level) "
                        + "VALUES (?, ?, ?, ?, ?)",
                PREVIEW_CUSTOMER_ID,
                PREVIEW_NAME,
                PREVIEW_PHONE,
                PREVIEW_EMAIL,
                PREVIEW_VERIFICATION_LEVEL);

        jdbc.update(
                "INSERT INTO wallets (id, owner_id, owner_type, status) "
                        + "VALUES (?, ?, 'CUSTOMER', 'ACTIVE')",
                PREVIEW_WALLET_ID,
                PREVIEW_CUSTOMER_ID);

        // 2. Seed 4 realistic top-ups totaling 42,000.00 EGP
        seedTopUp(
                1,
                new BigDecimal("15000.00"),
                "PRV-TOPUP-202612-001",
                "Initial bank card top-up (Visa •••• 4242)",
                now.minus(10, ChronoUnit.DAYS));
        seedTopUp(
                2,
                new BigDecimal("12500.00"),
                "PRV-TOPUP-202612-002",
                "Visa Platinum top-up (•••• 4242)",
                now.minus(6, ChronoUnit.DAYS));
        seedTopUp(
                3,
                new BigDecimal("8000.00"),
                "PRV-TOPUP-202612-003",
                "Mastercard top-up (•••• 8819)",
                now.minus(2, ChronoUnit.DAYS));
        seedTopUp(
                4,
                new BigDecimal("6500.00"),
                "PRV-TOPUP-202612-004",
                "Instant wallet reload (Visa •••• 4242)",
                now.minus(8, ChronoUnit.HOURS));

        // 3. Look up real catalog biller/service IDs when available (Flyway-seeded DBs)
        BillerRef electro = findBiller("ELECTROCO");
        BillerRef aqua = findBiller("AQUACO");
        BillerRef topup = findBiller("TOPUPNET");

        if (electro != null && aqua != null && topup != null) {
            // 8 Completed payments totaling 14,492.50 EGP
            seedCompletedPayment(
                    1,
                    electro,
                    "PRV-PAY-ELECTROCO-001",
                    "{\"meterNumber\":\"441029384\"}",
                    new BigDecimal("2450.00"),
                    new BigDecimal("2.50"),
                    "ElectroCo — Meter 441029384",
                    now.minus(9, ChronoUnit.DAYS));
            seedCompletedPayment(
                    2,
                    aqua,
                    "PRV-PAY-AQUACO-001",
                    "{\"accountNo\":\"8804129\"}",
                    new BigDecimal("890.00"),
                    new BigDecimal("2.50"),
                    "AquaCo — Account 8804129",
                    now.minus(8, ChronoUnit.DAYS));
            seedCompletedPayment(
                    3,
                    topup,
                    "PRV-PAY-TOPUPNET-001",
                    "{\"mobileNumber\":\"01012345678\",\"amount\":\"500.00\"}",
                    new BigDecimal("500.00"),
                    new BigDecimal("7.50"),
                    "TopUpNet — Mobile top-up 01012345678",
                    now.minus(7, ChronoUnit.DAYS));
            seedCompletedPayment(
                    4,
                    electro,
                    "PRV-PAY-ELECTROCO-002",
                    "{\"meterNumber\":\"782190445\"}",
                    new BigDecimal("3840.00"),
                    new BigDecimal("2.50"),
                    "ElectroCo — Meter 782190445",
                    now.minus(5, ChronoUnit.DAYS));
            seedCompletedPayment(
                    5,
                    aqua,
                    "PRV-PAY-AQUACO-002",
                    "{\"accountNo\":\"3190482\"}",
                    new BigDecimal("1150.00"),
                    new BigDecimal("2.50"),
                    "AquaCo — Account 3190482",
                    now.minus(4, ChronoUnit.DAYS));
            seedCompletedPayment(
                    6,
                    topup,
                    "PRV-PAY-TOPUPNET-002",
                    "{\"mobileNumber\":\"01298765432\",\"amount\":\"1200.00\"}",
                    new BigDecimal("1200.00"),
                    new BigDecimal("18.00"),
                    "TopUpNet — Mobile top-up 01298765432",
                    now.minus(3, ChronoUnit.DAYS));
            seedCompletedPayment(
                    7,
                    electro,
                    "PRV-PAY-ELECTROCO-003",
                    "{\"meterNumber\":\"553918207\"}",
                    new BigDecimal("4120.00"),
                    new BigDecimal("2.50"),
                    "ElectroCo — Meter 553918207",
                    now.minus(30, ChronoUnit.HOURS));
            seedCompletedPayment(
                    8,
                    topup,
                    "PRV-PAY-TOPUPNET-003",
                    "{\"mobileNumber\":\"01155543210\",\"amount\":\"300.00\"}",
                    new BigDecimal("300.00"),
                    new BigDecimal("4.50"),
                    "TopUpNet — Mobile top-up 01155543210",
                    now.minus(14, ChronoUnit.HOURS));

            // 1 Failed + Released payment (622.50 EGP held and released back to AVAILABLE)
            seedFailedReleasedPayment(
                    9,
                    aqua,
                    "PRV-PAY-AQUACO-004",
                    "{\"accountNo\":\"9912047\"}",
                    new BigDecimal("620.00"),
                    new BigDecimal("2.50"),
                    "AquaCo — Account 9912047",
                    "Biller gateway declined account reference",
                    now.minus(20, ChronoUnit.HOURS));

            // 2 Pending (UNKNOWN) payments with ACTIVE holds totaling 1,713.75 EGP
            seedPendingUnknownPayment(
                    10,
                    aqua,
                    "PRV-PAY-AQUACO-003",
                    "{\"accountNo\":\"6452180\"}",
                    new BigDecimal("950.00"),
                    new BigDecimal("2.50"),
                    "AquaCo — Account 6452180",
                    now.minus(45, ChronoUnit.MINUTES));
            seedPendingUnknownPayment(
                    11,
                    topup,
                    "PRV-PAY-TOPUPNET-004",
                    "{\"mobileNumber\":\"01544332211\",\"amount\":\"750.00\"}",
                    new BigDecimal("750.00"),
                    new BigDecimal("11.25"),
                    "TopUpNet — Mobile top-up 01544332211",
                    now.minus(12, ChronoUnit.MINUTES));
        }

        // Give the preview workspace real, isolated history and inbox rows.
        List<Map<String, Object>> previewPayments = jdbc.queryForList(
                "SELECT id, state, created_at, reference, bill_amount, biller_external_ref FROM payments WHERE wallet_id = ? ORDER BY reference",
                PREVIEW_WALLET_ID);
        int sequence = 0;
        for (Map<String, Object> payment : previewPayments) {
            UUID paymentId = (UUID) payment.get("id");
            String state = String.valueOf(payment.get("state"));
            Object created = payment.get("created_at");
            Timestamp at = created instanceof Timestamp timestamp ? timestamp
                    : Timestamp.from(((java.time.OffsetDateTime) created).toInstant());
            List<String> states = switch (state) {
                case "REFUNDED" -> List.of("INITIATED", "FUNDS_HELD", "SENT_TO_BILLER", "FAILED", "REFUNDED");
                case "COMPLETED", "FAILED", "UNKNOWN" -> List.of("INITIATED", "FUNDS_HELD", "SENT_TO_BILLER", state);
                default -> List.of("INITIATED", state);
            };
            String previous = null;
            for (int step = 0; step < states.size(); step++) {
                String next = states.get(step);
                jdbc.update("INSERT INTO payment_state_transitions (id, payment_id, from_state, to_state, reason, occurred_at) "
                                + "VALUES (?, ?, ?, ?, ?, ?)",
                        deterministicUuid(20000 + sequence * 5 + step), paymentId, previous, next,
                        payment.get("reference") + " — " + next,
                        new Timestamp(at.getTime() + step * 1000L));
                previous = next;
            }
            String reference = String.valueOf(payment.get("reference"));
            jdbc.update("INSERT INTO biller_calls (id, payment_id, reference, operation, outcome, failure_code, external_reference, amount, duration_millis, called_at) "
                            + "VALUES (?, ?, ?, 'PAY', ?, ?, ?, ?, ?, ?)",
                    deterministicUuid(22000 + sequence), paymentId, reference, state,
                    state.equals("REFUNDED") ? "BILLER_REFUSED" : state.equals("UNKNOWN") ? "BILLER_TIMEOUT" : null,
                    state.equals("COMPLETED") ? "EXT-" + reference : null,
                    payment.get("bill_amount"), state.equals("UNKNOWN") ? 10000 : 250, at);
            String outcome = state.toLowerCase(java.util.Locale.ROOT);
            String description = switch (state) {
                case "UNKNOWN" -> " is awaiting biller confirmation";
                case "REFUNDED" -> " failed and the held funds were returned";
                default -> " was completed";
            };
            jdbc.update("INSERT INTO notification_messages "
                            + "(id, event_id, event_name, payment_id, customer_id, channel, template_key, recipient, body, status, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, 'PUSH', 'preview', ?, ?, 'DELIVERED', ?, ?)",
                    deterministicUuid(9700 + sequence), deterministicUuid(9800 + sequence),
                    "payment." + outcome, paymentId, PREVIEW_CUSTOMER_ID, PREVIEW_CUSTOMER_ID.toString(),
                    "Payment " + reference + description + " (" + payment.get("bill_amount") + " EGP bill amount).",
                    at, at);
            if (at.toInstant().isBefore(now.minus(2, ChronoUnit.DAYS))) {
                jdbc.update("UPDATE notification_messages SET read_at = ? WHERE id = ?", Timestamp.from(now.minus(1, ChronoUnit.DAYS)), deterministicUuid(9700 + sequence));
            }
            sequence++;
        }

        List<Map<String, Object>> topups = jdbc.queryForList(
                "SELECT id, correlation_id, amount, created_at FROM ledger_entries WHERE wallet_id = ? AND entry_type = 'TOP_UP' AND direction = 'CREDIT' ORDER BY created_at",
                PREVIEW_WALLET_ID);
        for (Map<String, Object> topupRow : topups) {
            UUID ledgerId = (UUID) topupRow.get("id");
            Object created = topupRow.get("created_at");
            Timestamp at = created instanceof Timestamp timestamp ? timestamp
                    : Timestamp.from(((java.time.OffsetDateTime) created).toInstant());
            jdbc.update("INSERT INTO notification_messages "
                            + "(id, event_id, event_name, payment_id, customer_id, channel, template_key, recipient, body, status, created_at, updated_at) "
                            + "VALUES (?, ?, 'wallet.topup', NULL, ?, 'PUSH', 'preview', ?, ?, 'DELIVERED', ?, ?)",
                    UUID.randomUUID(), ledgerId, PREVIEW_CUSTOMER_ID, PREVIEW_CUSTOMER_ID.toString(),
                    "Top-up " + topupRow.get("correlation_id") + " received: " + topupRow.get("amount") + " EGP.", at, at);
        }

        // 4. Seed verification & audit trail entries for full traceability
        UUID verReqId = deterministicUuid(9001);
        jdbc.update(
                "INSERT INTO verification_requests (id, customer_id, document_ref, status, decided_by, created_at, decided_at) "
                        + "VALUES (?, ?, 'NID-29204150104829', 'APPROVED', 'admin-kyc', ?, ?)",
                verReqId,
                PREVIEW_CUSTOMER_ID,
                Timestamp.from(now.minus(13, ChronoUnit.DAYS)),
                Timestamp.from(now.minus(13, ChronoUnit.DAYS)));

        insertAudit(
                9101,
                "PREVIEW_WALLET_SEEDED",
                "WALLET",
                PREVIEW_WALLET_ID,
                "Seeded isolated preview wallet with traceable ledger entries",
                now);

        this.lastSeededAt = now;
        log.info(
                "Seeded isolated PayLink preview wallet {} (customer {})",
                PREVIEW_WALLET_ID,
                PREVIEW_CUSTOMER_ID);

        return new PreviewAccountView(
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID,
                PREVIEW_VERIFICATION_LEVEL,
                PREVIEW_NAME,
                PREVIEW_PHONE,
                PREVIEW_EMAIL,
                now,
                true);
    }

    private void seedTopUp(
            int index, BigDecimal amount, String correlationId, String reason, Instant at) {
        UUID entryId = deterministicUuid(3000 + index);
        jdbc.update(
                "INSERT INTO ledger_entries (id, wallet_id, payment_id, hold_id, entry_type, direction, bucket, amount, reason, actor_type, actor_id, created_at, correlation_id) "
                        + "VALUES (?, ?, NULL, NULL, 'TOP_UP', 'CREDIT', 'AVAILABLE', ?, ?, 'SYSTEM', ?, ?, ?)",
                entryId,
                PREVIEW_WALLET_ID,
                amount,
                reason + " (" + correlationId + ")",
                SEED_ACTOR_ID,
                Timestamp.from(at),
                correlationId);
        insertAudit(
                4000 + index,
                "PREVIEW_TOP_UP",
                "WALLET",
                PREVIEW_WALLET_ID,
                correlationId + " (" + amount + " EGP)",
                at);
    }

    private void seedCompletedPayment(
            int index,
            BillerRef biller,
            String reference,
            String customerInputJson,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            String reason,
            Instant at) {
        BigDecimal total = billAmount.add(feeAmount);
        UUID paymentId = deterministicUuid(1000 + index);
        UUID holdId = deterministicUuid(2000 + index);
        Timestamp ts = Timestamp.from(at);
        Timestamp capturedTs = Timestamp.from(at.plus(2, ChronoUnit.SECONDS));

        jdbc.update(
                "INSERT INTO payments (id, reference, idempotency_key, customer_id, wallet_id, service_id, biller_id, customer_input, bill_amount, fee_amount, total_amount, state, biller_external_ref, retry_count, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, 0, ?, ?)",
                paymentId,
                reference,
                "IDEM-" + reference,
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID,
                biller.serviceId(),
                biller.billerId(),
                customerInputJson,
                billAmount,
                feeAmount,
                total,
                "EXT-" + reference,
                ts,
                capturedTs);

        jdbc.update(
                "INSERT INTO holds (id, wallet_id, payment_id, amount, status, created_at, captured_at) "
                        + "VALUES (?, ?, ?, ?, 'CAPTURED', ?, ?)",
                holdId,
                PREVIEW_WALLET_ID,
                paymentId,
                total,
                ts,
                capturedTs);

        insertLedger(
                3100 + index * 3,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "DEBIT",
                "AVAILABLE",
                total,
                reason,
                reference,
                ts);
        insertLedger(
                3100 + index * 3 + 1,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "CREDIT",
                "HELD",
                total,
                reason,
                reference,
                ts);
        insertLedger(
                3100 + index * 3 + 2,
                paymentId,
                holdId,
                "HOLD_CAPTURED",
                "DEBIT",
                "HELD",
                total,
                "Captured: " + reason,
                reference,
                capturedTs);

        insertAudit(
                4100 + index,
                "PREVIEW_PAYMENT_COMPLETED",
                "PAYMENT",
                paymentId,
                reference + " (" + total + " EGP)",
                at.plus(2, ChronoUnit.SECONDS));
    }

    private void seedFailedReleasedPayment(
            int index,
            BillerRef biller,
            String reference,
            String customerInputJson,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            String reason,
            String failureReason,
            Instant at) {
        BigDecimal total = billAmount.add(feeAmount);
        UUID paymentId = deterministicUuid(1000 + index);
        UUID holdId = deterministicUuid(2000 + index);
        Timestamp ts = Timestamp.from(at);
        Timestamp releasedTs = Timestamp.from(at.plus(5, ChronoUnit.SECONDS));

        jdbc.update(
                "INSERT INTO payments (id, reference, idempotency_key, customer_id, wallet_id, service_id, biller_id, customer_input, bill_amount, fee_amount, total_amount, state, failure_reason, retry_count, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'REFUNDED', ?, 0, ?, ?)",
                paymentId,
                reference,
                "IDEM-" + reference,
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID,
                biller.serviceId(),
                biller.billerId(),
                customerInputJson,
                billAmount,
                feeAmount,
                total,
                failureReason,
                ts,
                releasedTs);

        jdbc.update(
                "INSERT INTO holds (id, wallet_id, payment_id, amount, status, created_at, released_at) "
                        + "VALUES (?, ?, ?, ?, 'RELEASED', ?, ?)",
                holdId,
                PREVIEW_WALLET_ID,
                paymentId,
                total,
                ts,
                releasedTs);

        insertLedger(
                3500,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "DEBIT",
                "AVAILABLE",
                total,
                reason,
                reference,
                ts);
        insertLedger(
                3501,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "CREDIT",
                "HELD",
                total,
                reason,
                reference,
                ts);
        insertLedger(
                3502,
                paymentId,
                holdId,
                "HOLD_RELEASED",
                "DEBIT",
                "HELD",
                total,
                "Released: " + reason,
                reference,
                releasedTs);
        insertLedger(
                3503,
                paymentId,
                holdId,
                "HOLD_RELEASED",
                "CREDIT",
                "AVAILABLE",
                total,
                "Payment failed; held funds returned: " + reason,
                reference,
                releasedTs);

        insertAudit(
                4200 + index,
                "PREVIEW_PAYMENT_FAILED_RELEASED",
                "PAYMENT",
                paymentId,
                reference + " (" + failureReason + ")",
                at.plus(5, ChronoUnit.SECONDS));
    }

    private void seedPendingUnknownPayment(
            int index,
            BillerRef biller,
            String reference,
            String customerInputJson,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            String reason,
            Instant at) {
        BigDecimal total = billAmount.add(feeAmount);
        UUID paymentId = deterministicUuid(1000 + index);
        UUID holdId = deterministicUuid(2000 + index);
        Timestamp ts = Timestamp.from(at);

        jdbc.update(
                "INSERT INTO payments (id, reference, idempotency_key, customer_id, wallet_id, service_id, biller_id, customer_input, bill_amount, fee_amount, total_amount, state, retry_count, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'UNKNOWN', 0, ?, ?)",
                paymentId,
                reference,
                "IDEM-" + reference,
                PREVIEW_CUSTOMER_ID,
                PREVIEW_WALLET_ID,
                biller.serviceId(),
                biller.billerId(),
                customerInputJson,
                billAmount,
                feeAmount,
                total,
                ts,
                ts);

        jdbc.update(
                "INSERT INTO holds (id, wallet_id, payment_id, amount, status, created_at) "
                        + "VALUES (?, ?, ?, ?, 'ACTIVE', ?)",
                holdId,
                PREVIEW_WALLET_ID,
                paymentId,
                total,
                ts);

        insertLedger(
                3600 + index * 2,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "DEBIT",
                "AVAILABLE",
                total,
                reason,
                reference,
                ts);
        insertLedger(
                3600 + index * 2 + 1,
                paymentId,
                holdId,
                "HOLD_CREATED",
                "CREDIT",
                "HELD",
                total,
                reason,
                reference,
                ts);

        insertAudit(
                4300 + index,
                "PREVIEW_PAYMENT_UNKNOWN",
                "PAYMENT",
                paymentId,
                reference + " (held " + total + " EGP)",
                at);
    }

    private void insertLedger(
            int seq,
            UUID paymentId,
            UUID holdId,
            String entryType,
            String direction,
            String bucket,
            BigDecimal amount,
            String reason,
            String correlationId,
            Timestamp ts) {
        jdbc.update(
                "INSERT INTO ledger_entries (id, wallet_id, payment_id, hold_id, entry_type, direction, bucket, amount, reason, actor_type, actor_id, created_at, correlation_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'SYSTEM', ?, ?, ?)",
                deterministicUuid(seq),
                PREVIEW_WALLET_ID,
                paymentId,
                holdId,
                entryType,
                direction,
                bucket,
                amount,
                reason,
                SEED_ACTOR_ID,
                ts,
                correlationId);
    }

    private void insertAudit(
            int seq, String action, String entityType, UUID entityId, String reason, Instant at) {
        jdbc.update(
                "INSERT INTO audit_log (id, actor_type, actor_id, action, entity_type, entity_id, reason, created_at) "
                        + "VALUES (?, 'SYSTEM', ?, ?, ?, ?, ?, ?)",
                deterministicUuid(seq),
                SEED_ACTOR_ID,
                action,
                entityType,
                entityId,
                reason,
                Timestamp.from(at));
    }

    private BillerRef findBiller(String code) {
        try {
            List<Map<String, Object>> rows =
                    jdbc.queryForList(
                            "SELECT b.id AS biller_id, s.id AS service_id "
                                    + "FROM billers b JOIN services s ON s.biller_id = b.id "
                                    + "WHERE b.code = ? AND b.is_active = TRUE AND s.is_active = TRUE "
                                    + "ORDER BY s.id LIMIT 1",
                            code);
            if (rows.isEmpty()) {
                return null;
            }
            Map<String, Object> row = rows.getFirst();
            return new BillerRef(
                    UUID.fromString(String.valueOf(row.get("biller_id"))),
                    UUID.fromString(String.valueOf(row.get("service_id"))));
        } catch (DataAccessException ex) {
            log.debug("Biller catalog tables unavailable during preview seed: {}", ex.getMessage());
            return null;
        }
    }

    private static UUID deterministicUuid(int code) {
        return UUID.fromString(String.format("00000000-0000-4000-8000-%012d", code));
    }

    private record BillerRef(UUID billerId, UUID serviceId) {}
}
