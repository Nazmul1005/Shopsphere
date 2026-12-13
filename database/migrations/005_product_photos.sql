-- Attach photos only to the original samples. Keep custom descriptions and prices.
ALTER TABLE products ADD COLUMN photo_key VARCHAR(40) NULL AFTER description;

UPDATE products SET photo_key='headphones', version=version+1,
 description=IF(BINARY description=BINARY 'Comfortable over-ear headphones with balanced sound and up to 30 hours of listening.',
 'Apple AirPods Max in blue. The mesh headband spreads the weight across your head, and active noise cancellation helps quiet the room around you.', description)
 WHERE id=1 AND BINARY name=BINARY 'Studio Wireless Headphones';
UPDATE products SET photo_key='speaker', version=version+1,
 description=IF(BINARY description=BINARY 'Portable sound for your desk, your kitchen, and your next adventure.',
 'IKEA VAPPEBY pairs a portable Bluetooth speaker with an outdoor lamp. Carry it by the handle and start a playlist with Spotify Tap.', description)
 WHERE id=2 AND BINARY name=BINARY 'Compact Bluetooth Speaker';
UPDATE products SET photo_key='mouse', version=version+1,
 description=IF(BINARY description=BINARY 'A quiet, comfortable mouse with a compact shape and wireless connectivity.',
 'Apple Magic Mouse connects over Bluetooth and recharges via USB-C. Swipe between pages or scroll with a finger on the white Multi-Touch surface.', description)
 WHERE id=3 AND BINARY name=BINARY 'Everyday Wireless Mouse';
UPDATE products SET photo_key='mug', version=version+1,
 description=IF(BINARY description=BINARY 'A simple, generously sized ceramic mug for slow mornings.',
 'The IKEA FÄRGKLAR mug holds 14 fl oz. Its pink glazed stoneware is safe for both the microwave and dishwasher.', description)
 WHERE id=4 AND BINARY name=BINARY 'Ceramic Coffee Mug';
UPDATE products SET photo_key='lamp', version=version+1,
 description=IF(BINARY description=BINARY 'Warm, focused light and an understated design for your workspace.',
 'Turn the dial on the base of the IKEA KORVSNÖRE to dim its LED. The orange shade and stem are made of powder-coated steel.', description)
 WHERE id=5 AND BINARY name=BINARY 'Minimal Desk Lamp';
UPDATE products SET photo_key='throw', version=version+1,
 description=IF(BINARY description=BINARY 'Soft woven cotton with a subtle texture for your favorite corner.',
 'The gray-green IKEA VALLKRASSING measures 59 × 79 inches. Two layers of cotton muslin give this machine-washable throw a light, crinkled texture.', description)
 WHERE id=6 AND BINARY name=BINARY 'Cotton Throw Blanket';
UPDATE products SET photo_key='tote', version=version+1,
 description=IF(BINARY description=BINARY 'A durable canvas carryall with room for your daily essentials.',
 'This MUJI tote has long shoulder straps and a 12 cm gusset that leaves room for books and groceries. The organic cotton is washed after sewing for a softer feel.', description)
 WHERE id=7 AND BINARY name=BINARY 'Canvas Everyday Tote';
UPDATE products SET photo_key='notebook', version=version+1,
 description=IF(BINARY description=BINARY 'A cloth-bound notebook with 160 pages for ideas, plans, and sketches.',
 'Inside this MUJI paperboard cover are 30 sheets of recycled paper with 7 mm ruling. Made in Japan.', description)
 WHERE id=8 AND BINARY name=BINARY 'Classic Notebook';
UPDATE products SET photo_key='organizer', version=version+1,
 description=IF(BINARY description=BINARY 'Keep small essentials together with a lightweight zippered organizer.',
 'The MUJI Double Fastener Case is a polyester pouch with a mesh pocket so you can spot cables, cards and other travel essentials at a glance.', description)
 WHERE id=9 AND BINARY name=BINARY 'Travel Organizer';
