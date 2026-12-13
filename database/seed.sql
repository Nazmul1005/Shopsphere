-- Run once after schema.sql. No demo accounts or passwords are created.
INSERT INTO categories (name,slug) VALUES
 ('Electronics','electronics'),('Home & Living','home-living'),('Accessories','accessories');
INSERT INTO products (category_id,name,description,photo_key,price,stock) VALUES
 ((SELECT id FROM categories WHERE slug='electronics'),'Studio Wireless Headphones','Apple AirPods Max in blue. The mesh headband spreads the weight across your head, and active noise cancellation helps quiet the room around you.','headphones',79.00,24),
 ((SELECT id FROM categories WHERE slug='electronics'),'Compact Bluetooth Speaker','IKEA VAPPEBY pairs a portable Bluetooth speaker with an outdoor lamp. Carry it by the handle and start a playlist with Spotify Tap.','speaker',39.00,18),
 ((SELECT id FROM categories WHERE slug='electronics'),'Everyday Wireless Mouse','Apple Magic Mouse connects over Bluetooth and recharges via USB-C. Swipe between pages or scroll with a finger on the white Multi-Touch surface.','mouse',24.50,40),
 ((SELECT id FROM categories WHERE slug='home-living'),'Ceramic Coffee Mug','The IKEA FÄRGKLAR mug holds 14 fl oz. Its pink glazed stoneware is safe for both the microwave and dishwasher.','mug',18.00,32),
 ((SELECT id FROM categories WHERE slug='home-living'),'Minimal Desk Lamp','Turn the dial on the base of the IKEA KORVSNÖRE to dim its LED. The orange shade and stem are made of powder-coated steel.','lamp',45.00,12),
 ((SELECT id FROM categories WHERE slug='home-living'),'Cotton Throw Blanket','The gray-green IKEA VALLKRASSING measures 59 × 79 inches. Two layers of cotton muslin give this machine-washable throw a light, crinkled texture.','throw',35.00,0),
 ((SELECT id FROM categories WHERE slug='accessories'),'Canvas Everyday Tote','This MUJI tote has long shoulder straps and a 12 cm gusset that leaves room for books and groceries. The organic cotton is washed after sewing for a softer feel.','tote',22.00,30),
 ((SELECT id FROM categories WHERE slug='accessories'),'Classic Notebook','Inside this MUJI paperboard cover are 30 sheets of recycled paper with 7 mm ruling. Made in Japan.','notebook',12.00,50),
 ((SELECT id FROM categories WHERE slug='accessories'),'Travel Organizer','The MUJI Double Fastener Case is a polyester pouch with a mesh pocket so you can spot cables, cards and other travel essentials at a glance.','organizer',16.50,20);
