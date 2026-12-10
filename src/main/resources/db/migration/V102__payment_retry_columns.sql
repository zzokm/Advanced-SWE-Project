-- V102__payment_retry_columns.sql
-- Owner: Member B (Payment Processing). Additive only: V1 is not modified.
-- Requirements: FR-11, FR-13, section 2.6 (retries after 1, 5 and 15 minutes).

-- A payment in UNKNOWN is re-queried up to 3 times. These columns remember how many
-- retries were used and when the next one is due. The scheduler scans this index.
ALTER TABLE payments
    ADD COLUMN retry_count INT NOT NULL DEFAULT 0;
ALTER TABLE payments
    ADD COLUMN next_retry_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_payments_state_next_retry ON payments (state, next_retry_at);
