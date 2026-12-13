-- ShopSphere schema v3. Apply to a new MySQL 8.4+ database.
-- Deliberately fails if tables already exist; never drops existing data.
CREATE TABLE users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 name VARCHAR(100) NOT NULL,
 email VARCHAR(254) NOT NULL,
 password_hash CHAR(60) NOT NULL,
 role VARCHAR(16) NOT NULL DEFAULT 'CUSTOMER',
 active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_users_email UNIQUE (email),
 CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER','ADMIN'))
) ENGINE=InnoDB;
CREATE TABLE categories (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 name VARCHAR(100) NOT NULL,
 slug VARCHAR(120) NOT NULL,
 version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_categories_name UNIQUE (name),
 CONSTRAINT uq_categories_slug UNIQUE (slug)
) ENGINE=InnoDB;
CREATE TABLE products (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 category_id BIGINT NOT NULL,
 name VARCHAR(180) NOT NULL,
 description TEXT NOT NULL,
 photo_key VARCHAR(40) NULL,
 price DECIMAL(12,2) NOT NULL,
 stock INT NOT NULL DEFAULT 0,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
 CONSTRAINT ck_products_price CHECK (price >= 0),
 CONSTRAINT ck_products_stock CHECK (stock >= 0),
 INDEX idx_products_catalog (active, category_id, id)
) ENGINE=InnoDB;
CREATE TABLE addresses (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 recipient VARCHAR(100) NOT NULL,
 phone VARCHAR(30) NOT NULL,
 line1 VARCHAR(200) NOT NULL,
 line2 VARCHAR(200) NOT NULL DEFAULT '',
 city VARCHAR(100) NOT NULL,
 region VARCHAR(100) NOT NULL DEFAULT '',
 postal_code VARCHAR(20) NOT NULL,
 country_code CHAR(2) NOT NULL,
 CONSTRAINT fk_addresses_user FOREIGN KEY (user_id) REFERENCES users(id),
 INDEX idx_addresses_user (user_id)
) ENGINE=InnoDB;
CREATE TABLE coupons (
 code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 percent_off TINYINT UNSIGNED NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 CONSTRAINT ck_coupon_percent CHECK (percent_off BETWEEN 1 AND 100)
) ENGINE=InnoDB;
CREATE TABLE orders (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 checkout_token CHAR(43) CHARACTER SET ascii COLLATE ascii_bin NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
 payment_method VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NULL,
 coupon_code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
 discount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
 currency CHAR(3) NOT NULL DEFAULT 'BDT',
 total DECIMAL(14,2) NOT NULL,
 shipping_recipient VARCHAR(100) NOT NULL,
 shipping_phone VARCHAR(30) NOT NULL,
 shipping_line1 VARCHAR(200) NOT NULL,
 shipping_line2 VARCHAR(200) NOT NULL DEFAULT '',
 shipping_city VARCHAR(100) NOT NULL,
 shipping_region VARCHAR(100) NOT NULL DEFAULT '',
 shipping_postal_code VARCHAR(20) NOT NULL,
 shipping_country_code CHAR(2) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_orders_checkout UNIQUE (user_id, checkout_token),
 CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT ck_orders_status CHECK (status IN ('PENDING','PROCESSING','SHIPPED','DELIVERED','CANCELLED')),
 CONSTRAINT ck_orders_payment_method CHECK (payment_method IN ('COD','BKASH','NAGAD')),
 CONSTRAINT ck_orders_discount CHECK (discount >= 0 AND (coupon_code IS NOT NULL OR discount = 0)),
 CONSTRAINT ck_orders_total CHECK (total >= 0),
 INDEX idx_orders_user_created (user_id, created_at),
 INDEX idx_orders_status_created (status, created_at)
) ENGINE=InnoDB;
CREATE TABLE order_items (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 order_id BIGINT NOT NULL,
 product_id BIGINT NOT NULL,
 product_name VARCHAR(180) NOT NULL,
 unit_price DECIMAL(12,2) NOT NULL,
 quantity INT NOT NULL,
 CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id),
 CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products(id),
 CONSTRAINT ck_order_items_price CHECK (unit_price >= 0),
 CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
 CONSTRAINT uq_order_items_product UNIQUE (order_id, product_id),
 INDEX idx_order_items_product (product_id)
) ENGINE=InnoDB;
CREATE TABLE product_reviews (
 product_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 rating TINYINT NOT NULL,
 body VARCHAR(1000) NOT NULL,
 updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY (product_id, user_id),
 CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
 CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
 CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
 CONSTRAINT ck_reviews_body CHECK (CHAR_LENGTH(TRIM(body)) > 0),
 INDEX idx_reviews_recent (product_id, updated_at, user_id)
) ENGINE=InnoDB;
