CREATE TABLE coupons (
 code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 percent_off TINYINT UNSIGNED NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 CONSTRAINT ck_coupon_percent CHECK (percent_off BETWEEN 1 AND 100)
) ENGINE=InnoDB;
ALTER TABLE orders
 ADD COLUMN coupon_code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
 ADD COLUMN discount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
 ADD CONSTRAINT ck_orders_discount CHECK (discount >= 0 AND (coupon_code IS NOT NULL OR discount = 0));
