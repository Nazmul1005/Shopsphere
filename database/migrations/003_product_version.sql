-- Apply once to databases created before administrator management.
ALTER TABLE products ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
