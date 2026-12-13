-- Apply once to databases created before administrator management.
ALTER TABLE categories ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
