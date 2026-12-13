-- Reprice the original sample catalog once. Preserve custom prices and all order snapshots.
UPDATE products AS p
JOIN (VALUES
 ROW('headphones',79.00),
 ROW('speaker',39.00),
 ROW('mouse',24.50),
 ROW('mug',18.00),
 ROW('lamp',45.00),
 ROW('throw',35.00),
 ROW('tote',22.00),
 ROW('notebook',12.00),
 ROW('organizer',16.50),
 ROW('backpack',49.00),
 ROW('cap',19.50),
 ROW('umbrella',25.00),
 ROW('bottle',8.50),
 ROW('gloves',18.00),
 ROW('belt',39.00),
 ROW('cushion',29.50),
 ROW('scarf',22.00),
 ROW('cardholder',14.00)
) AS sample (photo_key,usd_price) ON p.photo_key=sample.photo_key AND p.price=sample.usd_price
SET p.price=sample.usd_price*122, p.version=p.version+1;

ALTER TABLE orders ALTER COLUMN currency SET DEFAULT 'BDT';
