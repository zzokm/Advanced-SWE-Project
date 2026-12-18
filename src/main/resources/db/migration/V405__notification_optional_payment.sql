-- Wallet notifications may reference a top-up without a bill payment.
ALTER TABLE notification_messages ALTER COLUMN payment_id DROP NOT NULL;
