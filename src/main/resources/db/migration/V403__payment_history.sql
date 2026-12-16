-- V403__payment_history.sql
-- Owner: Member B (Payment). Additive only: earlier migrations are not modified.
-- Requirements: FR-20 criteria 2 and 3 (state transitions and biller calls in payment history).

CREATE TABLE IF NOT EXISTS payment_state_transitions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    payment_id UUID NOT NULL REFERENCES payments(id),
    from_state VARCHAR(50),
    to_state VARCHAR(50) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_payment_transitions_payment
    ON payment_state_transitions (payment_id, occurred_at);

CREATE TABLE IF NOT EXISTS biller_calls (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    payment_id UUID NOT NULL REFERENCES payments(id),
    reference VARCHAR(100) NOT NULL,
    operation VARCHAR(50) NOT NULL,
    outcome VARCHAR(50) NOT NULL,
    failure_code VARCHAR(50),
    external_reference VARCHAR(100),
    amount NUMERIC(18, 2),
    duration_millis INTEGER NOT NULL,
    called_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_biller_calls_payment
    ON biller_calls (payment_id, called_at);
