CREATE TABLE completed_payment_refunds (
 id UUID PRIMARY KEY, payment_id UUID NOT NULL UNIQUE, customer_id UUID NOT NULL, payment_reference VARCHAR(100) NOT NULL,
 amount NUMERIC(18,2) NOT NULL CHECK (amount > 0), status VARCHAR(20) NOT NULL,
 reason VARCHAR(500) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 decided_at TIMESTAMP WITH TIME ZONE, decided_by VARCHAR(255), decision_reason VARCHAR(500)
);
CREATE INDEX idx_refunds_customer ON completed_payment_refunds(customer_id);
