-- Earlier orders have no recorded payment method.
ALTER TABLE orders
 ADD COLUMN payment_method VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER status,
 ADD CONSTRAINT ck_orders_payment_method CHECK (payment_method IN ('COD','BKASH','NAGAD'));
