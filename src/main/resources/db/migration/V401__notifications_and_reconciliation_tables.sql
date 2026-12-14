-- V401__notifications_and_reconciliation_tables.sql
-- Owner: Member D (Notifications, Reconciliation). Additive only.
-- Requirements: FR-22, FR-23 (notifications), FR-26 (reconciliation). Tables as assigned by ADR-003.
-- No foreign keys to other modules' tables (ADR-003): payment_id and customer_id are plain UUIDs.
-- The audit_log table already exists in V1 and is not touched here.

-- One row per message per channel for a payment event (FR-22).
CREATE TABLE IF NOT EXISTS notification_messages (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_id UUID NOT NULL,
    event_name VARCHAR(100) NOT NULL,
    payment_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    channel VARCHAR(20) NOT NULL, -- SMS, EMAIL, PUSH
    template_key VARCHAR(100) NOT NULL,
    recipient VARCHAR(255), -- phone or email, null until resolved
    body TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- PENDING, DELIVERED, UNDELIVERED
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- A duplicate outcome produces one message per channel (FR-22, criterion 4).
    CONSTRAINT uq_notification_once UNIQUE (payment_id, event_name, channel)
);

-- Every delivery attempt with its time and result (FR-23, criterion 5).
CREATE TABLE IF NOT EXISTS notification_attempts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    message_id UUID NOT NULL REFERENCES notification_messages(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL, -- 1 is the first attempt, 2 to 4 are the retries
    result VARCHAR(20) NOT NULL, -- SUCCESS, FAILED
    error_message VARCHAR(500),
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_notification_attempt UNIQUE (message_id, attempt_number)
);

-- One accepted settlement file per biller and day (settlement-file-contract.md).
-- A rejected (malformed or empty) file is not stored, so a corrected file can be imported.
CREATE TABLE IF NOT EXISTS settlement_files (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    biller_code VARCHAR(50) NOT NULL,
    settlement_date DATE NOT NULL,
    source VARCHAR(20) NOT NULL, -- PULL, MANUAL_IMPORT
    status VARCHAR(20) NOT NULL DEFAULT 'RECEIVED', -- RECEIVED, PROCESSED
    row_count INTEGER NOT NULL DEFAULT 0,
    content TEXT NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_settlement_biller_day UNIQUE (biller_code, settlement_date)
);

-- One report per settlement file, so processing the same file again gives the same report (FR-26, criterion 7).
CREATE TABLE IF NOT EXISTS reconciliation_reports (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    settlement_file_id UUID NOT NULL UNIQUE REFERENCES settlement_files(id) ON DELETE CASCADE,
    matched_count INTEGER NOT NULL DEFAULT 0,
    difference_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- One row per difference found. Matched payments are only counted in the report.
CREATE TABLE IF NOT EXISTS reconciliation_items (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    report_id UUID NOT NULL REFERENCES reconciliation_reports(id) ON DELETE CASCADE,
    payment_reference VARCHAR(100) NOT NULL,
    payment_id UUID, -- null when the reference is unknown to PayLink
    outcome VARCHAR(40) NOT NULL, -- FAILED_BUT_LISTED, COMPLETED_NOT_LISTED, AMOUNT_MISMATCH,
                                  -- UNKNOWN_TO_PAYLINK, UNKNOWN_RESOLVED_COMPLETED, UNKNOWN_RESOLVED_FAILED
    expected_amount DECIMAL(18, 2), -- bill amount held by PayLink
    listed_amount DECIMAL(18, 2), -- amount in the settlement file
    detail VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_reconciliation_items_report ON reconciliation_items(report_id);
CREATE INDEX IF NOT EXISTS idx_reconciliation_items_reference ON reconciliation_items(payment_reference);
