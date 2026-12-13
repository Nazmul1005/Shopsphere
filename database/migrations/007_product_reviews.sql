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
