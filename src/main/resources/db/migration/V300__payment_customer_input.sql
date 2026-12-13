-- Yehia (Biller Integration): retain the validated biller fields needed for idempotent retries.
ALTER TABLE payments
    ADD COLUMN customer_input TEXT NOT NULL DEFAULT '{}';
