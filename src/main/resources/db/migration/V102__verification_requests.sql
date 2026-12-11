-- V102__verification_requests.sql
-- Owner: Member A (Accounts & Wallet). FR-2: upgrade a customer from BASIC to VERIFIED.

CREATE TABLE verification_requests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    customer_id UUID NOT NULL REFERENCES customers(id),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    document_ref VARCHAR(255) NOT NULL,
    rejection_reason VARCHAR(255),
    decided_by VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_vr_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

-- A customer can have only one pending request at a time.
CREATE UNIQUE INDEX uq_vr_one_pending_per_customer
    ON verification_requests (customer_id) WHERE status = 'PENDING';
CREATE INDEX idx_vr_customer ON verification_requests (customer_id);
