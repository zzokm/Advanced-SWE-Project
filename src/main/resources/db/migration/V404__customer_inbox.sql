-- Customer workspace sessions and per-message inbox read state.
CREATE TABLE customer_workspace_sessions (
    token_hash VARCHAR(64) PRIMARY KEY,
    customer_id UUID NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_workspace_sessions_expiry ON customer_workspace_sessions (expires_at);
ALTER TABLE notification_messages ADD COLUMN read_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX idx_notification_customer_inbox
    ON notification_messages (customer_id, channel, created_at DESC);
