-- V402__runtime_config.sql
-- Owner: Member D (config module). Additive only.
-- Requirement: FR-24. Values an admin changes at runtime. A key with no row uses the value from
-- the configuration files. The row id is also the entity id of the audit records of that key.

CREATE TABLE IF NOT EXISTS runtime_config (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    config_key VARCHAR(100) NOT NULL UNIQUE,
    config_value VARCHAR(255) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
