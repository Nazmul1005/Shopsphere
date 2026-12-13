# Database setup

Use MySQL 8.4 or later. Connect with a privileged account and create a fresh database with `CREATE DATABASE shopsphere CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`.

From the project directory, run the two scripts in order (the client prompts for your password):

```sh
mysql -u root -p shopsphere < database/schema.sql
mysql -u root -p shopsphere < database/seed.sql
```

Create a separate application account with a strong password and grant only SELECT, INSERT, UPDATE, DELETE on shopsphere.*. Export SHOPSPHERE_DB_URL, SHOPSPHERE_DB_USER, and SHOPSPHERE_DB_PASSWORD before starting Tomcat; see .env.example. Do not use root for the web application. Java does not load .env files automatically.

Scripts are initial migrations, applied exactly once. They intentionally fail on existing tables or duplicate seeds. They do not drop existing data. Stop and investigate any SQL error before retrying. Eighteen sample products and three categories are seeded. No accounts are seeded. Prices are in Bangladeshi taka (BDT) for this initial catalog.

Users and products are deactivated instead of deleted. Foreign keys preserve order relationships. Orders copy the shipping address; order items copy the product name and purchase price. An order remains historically accurate when addresses, names, or prices change. OrderService now places an order, decrements stock, inserts purchase snapshots, and optionally saves the address in a single transaction. It locks the active account and product rows, verifies prices/stock against the server review, and rolls back every change on failure.

The application currently uses short-lived JDBC connections closed by try-with-resources. A production connection pool is a later deployment task.

Customer registration now creates BCrypt hashes through UserService; never insert plaintext passwords into password_hash. Public registration always assigns CUSTOMER. Administrator privileges require an explicit change by a trusted database administrator. No administrator is seeded. Account deactivation and role changes are checked on each authenticated dynamic request.


## Upgrade an existing v1 database

Back up the database and stop the application before changing its schema. Apply this additive migration exactly once:

```sh
mysql -u root -p shopsphere < database/migrations/002_checkout_token.sql
```

The migration adds nullable checkout_token and a unique (user_id, checkout_token) constraint. Existing orders keep NULL tokens and remain readable. Fresh schema.sql already contains these changes; do not apply this migration to a fresh database. The local development runner checks for the column and complete unique index and upgrades its isolated databases automatically.

Tokens are generated on the server and bound to an authenticated checkout review. The database constraint and account row lock prevent repeated submissions from inserting another order. Product rows are locked in ascending ID order, with conditional stock decrements as an additional check. Tests use a dedicated shopsphere_test database; development records in shopsphere_local are kept separate.

New orders store BDT totals after any coupon discount. There is no payment-gateway integration, shipping fee, or tax calculation. Optional saved addresses are inserted only when the same order transaction commits; receipt addresses and purchase prices are independent snapshots.


## Administrator edit versions

For an existing database created before Phase 8, apply the following additive migrations once:

```sh
mysql -u root -p shopsphere < database/migrations/003_product_version.sql
mysql -u root -p shopsphere < database/migrations/004_category_version.sql
```

A v1 database needs migration 002 first. A v2 database already has 002 and needs only 003/004. Fresh v3 schema.sql includes all three changes and needs no upgrade scripts. The local runner checks each version column separately and applies missing migrations without deleting data.

Product metadata updates, inventory adjustments, checkout decrements, and cancellation restocks advance products.version. Category edits advance categories.version. Administrator forms carry expected versions; stale versions are rejected. Product archiving preserves foreign keys and receipts. Categories can only be deleted after all product references are moved.

Cancelling a Pending or Processing order locks its status row and product rows in ascending ID order, then restores stock and marks the order Cancelled atomically. Replaying a cancellation is idempotent. Overflow, stock-write failures, or status-write failures roll back every restoration. Shipped/Delivered/Cancelled orders have no cancellation transition.

Use scripts/promote_admin.py with the exact email of an existing active development account to grant local administrator access. It targets only shopsphere_local and does not create or reactivate accounts. The application never allows public role assignment or administrator deactivation through customer controls.

## Upgrade existing catalogs with sample photos

Apply 005_product_photos.sql once after migration 004 and before deploying this WAR. The local runner handles this automatically. Fresh installations include the column and photos. This migration matches original IDs and names, and updates descriptions only where the original text remains.

```sh
mysql -u root -p shopsphere < database/migrations/005_product_photos.sql
```

## Add payment methods to existing orders

Apply migration 006 once to an existing database after migration 005. The local runner applies it automatically. Fresh installations already have the column.

```sh
mysql -u root -p shopsphere < database/migrations/006_payment_method.sql
```

Checkout stores COD, BKASH or NAGAD in orders.payment_method. Previous orders retain NULL and display “Not recorded”. Payment collection and verification happen outside the app.

## Product reviews

For an existing database with migration 006, apply the following once before deploying the new WAR.

```sh
mysql -u root -p shopsphere < database/migrations/007_product_reviews.sql
```

The local runner adds the table automatically. Fresh installations include it in schema.sql. Reviews start empty, with one rating and comment per buyer and product.

## Discount coupons

For an existing installation, apply migration 008 after 007. The local runner upgrades both databases automatically. The fresh schema already includes the coupons table and order discount fields.

    mysql -u root -p shopsphere < database/migrations/008_coupons.sql

Existing orders retain their original total and have zero discount. No coupon codes are seeded.

## Extra sample accessories

Fresh installations include 12 accessories. To add the nine new items to an existing sample catalog, run the following after migration 008. The local runner does this automatically.

    mysql -u root -p shopsphere < database/migrations/009_sample_accessories.sql

The script uses the accessories category slug and skips existing names or photo keys, including archived products. See [catalog sources](catalog.md) for product links. Prices and stock are sample values.

## Bangladeshi taka

For existing USD installations, run migration 010 once after 009 with the app stopped. The local runner checks the order currency default before applying the migration. Fresh installations already use BDT.

    mysql -u root -p shopsphere < database/migrations/010_taka.sql

The sample prices use a fixed demo conversion of ৳122 per US dollar. The migration matches each sample photo key and its original USD price. Set any custom product prices in taka before reopening the store. Existing orders keep their recorded currency, totals and line prices. Order history, receipts and admin totals display older purchases in taka using the same fixed rate.
