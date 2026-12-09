-- V101__ledger_buckets_and_hold_uniqueness.sql
-- Owner: Member A (Accounts & Wallet). Additive only: V1 is not modified.
-- Requirements: FR-3, FR-5, FR-12, FR-10 (hard cases #1 and #4).

-- Every ledger line affects exactly one bucket (AVAILABLE or HELD).
-- balance(bucket) = SUM(CREDIT amounts) - SUM(DEBIT amounts). No balance column exists.
ALTER TABLE ledger_entries
    ADD COLUMN bucket VARCHAR(10) NOT NULL DEFAULT 'AVAILABLE';

ALTER TABLE ledger_entries
    ADD CONSTRAINT chk_ledger_bucket CHECK (bucket IN ('AVAILABLE', 'HELD'));
ALTER TABLE ledger_entries
    ADD CONSTRAINT chk_ledger_direction CHECK (direction IN ('CREDIT', 'DEBIT'));
ALTER TABLE ledger_entries
    ADD CONSTRAINT chk_ledger_amount_positive CHECK (amount > 0);
ALTER TABLE holds
    ADD CONSTRAINT chk_holds_amount_positive CHECK (amount > 0);

-- One hold per payment (a payment cannot reserve its money twice).
CREATE UNIQUE INDEX uq_holds_payment ON holds (payment_id);

-- Idempotency: the same business operation cannot write the same ledger line twice.
CREATE UNIQUE INDEX uq_ledger_idempotency
    ON ledger_entries (wallet_id, correlation_id, entry_type, bucket, direction)
    WHERE correlation_id IS NOT NULL;

-- Fast balance sums and hold lookups.
CREATE INDEX idx_ledger_wallet_bucket ON ledger_entries (wallet_id, bucket);
CREATE INDEX idx_holds_wallet_status ON holds (wallet_id, status);
