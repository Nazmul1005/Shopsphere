-- Add missing sample accessories without changing edited or archived products.
INSERT INTO products (category_id,name,description,photo_key,price,stock)
SELECT c.id, a.name, a.description, a.photo_key, a.price, a.stock
FROM categories c
CROSS JOIN (VALUES
 ROW(1,'Water-Repellent Backpack','Padded shoulder straps help distribute the weight of this gray MUJI backpack. An inner pocket keeps your laptop separate from the rest of your gear.','backpack',5978.00,21),
 ROW(2,'Cotton Twill Cap','A curved brim and soft cotton twill give this burgundy MUJI cap a relaxed fit. The adjustable strap tucks away at the back.','cap',2379.00,32),
 ROW(3,'Compact Folding Umbrella','This sand-colored MUJI umbrella folds down to fit in a bag. The strap fastens in either direction, so you can roll the canopy up either way.','umbrella',3050.00,28),
 ROW(4,'Flat Water Bottle','The flat sides of this clear MUJI bottle let it slip between books in a bag. It holds 11.1 fl oz and has a black screw cap.','bottle',1037.00,45),
 ROW(5,'Wool Blend Touchscreen Gloves','A brushed lining keeps hands warm inside these rust-colored MUJI gloves. The fingertips work with touchscreens so you can use your phone outdoors.','gloves',2196.00,24),
 ROW(6,'Braided Leather Belt','The buckle on this black MUJI belt fastens through the woven leather, letting you adjust the fit without fixed holes.','belt',4758.00,18),
 ROW(7,'Travel Neck Cushion','Soft microbeads shift to support your neck on long journeys. A small buckle holds this charcoal MUJI travel pillow in place.','cushion',3599.00,16),
 ROW(8,'Cotton Triangle Scarf','A light openwork knit gives this soft green MUJI scarf an airy texture. Tie the ends at the neck or drape the triangle over your shoulders.','scarf',2684.00,26),
 ROW(9,'Slim Leather Card Holder','Made from repurposed leather, this slim khaki MUJI card holder keeps travel passes and everyday cards together in a pocket.','cardholder',1708.00,35)
) AS a (position_number,name,description,photo_key,price,stock)
LEFT JOIN products p ON p.photo_key=a.photo_key OR p.name=a.name
WHERE c.slug='accessories' AND p.id IS NULL
ORDER BY a.position_number;
