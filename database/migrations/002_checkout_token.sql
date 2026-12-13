-- Additive migration for existing v1 databases. Apply once.
-- Nullable tokens preserve historical orders; uniqueness protects new checkout submissions.
ALTER TABLE orders
 ADD COLUMN checkout_token CHAR(43) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER user_id,
 ADD CONSTRAINT uq_orders_checkout UNIQUE (user_id, checkout_token);
