-- Yehia (Biller Integration): keep stable provider-neutral codes separate from readable reasons.
ALTER TABLE payments
    ADD COLUMN failure_code VARCHAR(64);
