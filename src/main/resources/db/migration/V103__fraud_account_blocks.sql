-- V103__fraud_account_blocks.sql
-- Owner: Member B (Fraud checks / velocity rule). Additive only.
-- Requirements: FR-19 (more than 5 payments in 60 seconds blocks the account for 10 minutes).

CREATE TABLE IF NOT EXISTS fraud_account_blocks (
    customer_id UUID PRIMARY KEY REFERENCES customers(id) ON DELETE CASCADE,
    blocked_until TIMESTAMP WITH TIME ZONE NOT NULL,
    reason VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
