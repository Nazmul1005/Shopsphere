<h1 align="center"><img src="docs/images/shopsphere.svg" width="100%" alt="ShopSphere — Storefront and admin dashboard"></h1>

<p align="center">
  <a href="#run-locally"><strong>Run locally</strong></a> ·
  <a href="#database-schema">Database schema</a> ·
  <a href="#project-structure">Project structure</a> ·
  <a href="#verify">Tests</a> ·
  <a href="#deploy">Deployment</a> ·
  <a href="#project-guide">Project guide</a> ·
  <a href="SECURITY.md">Security</a>
</p>

**ShopSphere** is a Java e-commerce app. Shoppers can browse as guests, sign in with their cart intact and track an order through delivery. Anyone can read product ratings and reviews before buying. After delivery, a buyer can use the order receipt or product page to post or edit one review per product. Public reviews show a verified buyer label without account details. Store managers can follow the same order from the dashboard, check stock and handle cancellations.

| Customer storefront | Admin dashboard |
| :---: | :---: |
| [![Minimalist storefront with a featured product, price and carousel controls](docs/images/storefront.jpg)](docs/images/storefront.jpg) | [![Aurora dashboard with an order status chart, inventory levels and a low-stock alert](docs/images/dashboard.jpg)](docs/images/dashboard.jpg) |

<details>
<summary><strong>View both panels on mobile</strong></summary>

| Customer storefront | Admin dashboard |
| :---: | :---: |
| [![Mobile storefront showing the featured headphones and product links](docs/images/storefront-mobile.jpg)](docs/images/storefront-mobile.jpg) | [![Mobile admin dashboard with compact navigation, store totals and order status breakdown](docs/images/dashboard-mobile.jpg)](docs/images/dashboard-mobile.jpg) |

</details>

The sample catalog includes [18 products across three categories](database/catalog.md). Checkout saves orders and updates stock in one transaction. Totals cover items only, with no online payments, shipping fees or tax calculations.

## Run locally

You’ll need **JDK 25**, **Maven 3.9+**, **Python 3** and **MySQL 8.4**. Put both `mysqld` and `mysql` on your `PATH` and leave ports `3307` and `8080` free.

```sh
git clone https://github.com/Nazmul1005/Shopsphere.git
cd Shopsphere
python3 scripts/dev.py serve
```

Once the checks finish, open the [storefront](http://localhost:8080/shopsphere/) or [product catalog](http://localhost:8080/shopsphere/products). Press **Ctrl+C** to stop both servers.

### Try both sides of an order

1. **Shop as a guest.** Search for a product, add it to the cart and continue to checkout.
2. **Create a customer account.** [Register](http://localhost:8080/shopsphere/register), sign in and complete checkout. Open [order history](http://localhost:8080/shopsphere/orders) to see the receipt. The seed data includes no accounts.
3. **Manage the order.** Register a second account for administration. Keep the server running and use that account’s email in another terminal from the project directory.

```sh
python3 scripts/promote_admin.py your@email.com
```

Sign in with the promoted account at the [admin dashboard](http://localhost:8080/shopsphere/admin). Move the order from **Pending → Processing → Shipped → Delivered**, or cancel it before shipping to restore stock.

<details>
<summary><strong>Local databases, migrations and generated files</strong></summary>

The runner uses `mvn` on your path or falls back to `.tools/apache-maven-3.9.11/bin/mvn`.

The runner downloads checksum-verified Tomcat 10.1.63, starts an isolated MySQL instance on loopback port 3307, creates development and test databases, builds the WAR, runs Java/MySQL integration tests and HTTP smoke checks, then starts the development storefront on loopback port 8080. HTTP checks use shopsphere_test and a separate Tomcat base; the storefront uses shopsphere_local. Product data and sessions from the development storefront are not used by automated checks. Ctrl+C stops both servers. It does not change system services. Both ports must be available.

Generated tools, logs, data, and a random development database password stay in gitignored `.tools/`. Credentials are saved in a file with owner-only permissions. Preserve this folder to keep local data. The runner chooses matching MySQL binaries and checks the data directory against its last successful server version before startup; set `SHOPSPHERE_MYSQL_HOME` to an installation’s root directory if you have multiple MySQL versions installed. The runner applies schema/seed scripts only to empty databases, applies missing checkout, administrator, product photo and payment method migrations to existing databases, and stops on partial schemas. The integration test database is reserved for automated tests and must retain the original sample data.

The runner is a local development helper; its isolated database bootstrap uses a local administrator account. Production should use a separately provisioned database, a restricted application account, TLS, connection pooling, and managed credentials.

</details>

## Database schema

Follow `users` → `orders` → `order_items` to see what a customer bought. Each item keeps the product name and price at checkout, so later catalog edits leave receipts unchanged.

[![ShopSphere’s eight MySQL tables with selected columns, seven foreign keys and the copied coupon code](docs/images/database-schema.svg)](docs/images/database-schema.svg)

[Full SQL schema](database/schema.sql) · [Sample data](database/seed.sql) · [Migrations](database/migrations) · [Database setup](database/README.md)

<details>
<summary><strong>Table relationships in text</strong></summary>

| Parent key | Referenced by | What it connects |
| --- | --- | --- |
| `users.id` | `addresses.user_id` | A customer’s saved addresses |
| `users.id` | `orders.user_id` | A customer’s order history |
| `orders.id` | `order_items.order_id` | The items on a receipt |
| `products.id` | `order_items.product_id` | Each item’s catalog entry |
| `categories.id` | `products.category_id` | Products in a category |
| `users.id` | `product_reviews.user_id` | The buyer who wrote a review |
| `products.id` | `product_reviews.product_id` | The product being reviewed |

The primary key on `product_reviews` combines `product_id` and `user_id`, allowing one review per buyer per product. The dashed line shows how checkout copies `coupons.code` into `orders.coupon_code`. The order keeps the discount even if an administrator disables the coupon.

</details>

## Project structure

ShopSphere packages the storefront and admin dashboard in one Maven WAR. To trace a checkout, start with [CheckoutServlet](src/main/java/com/shopsphere/controller/CheckoutServlet.java). It passes the order to [OrderService](src/main/java/com/shopsphere/service/OrderService.java), which uses [ProductDAO](src/main/java/com/shopsphere/dao/ProductDAO.java) and [OrderDAO](src/main/java/com/shopsphere/dao/OrderDAO.java) to update stock and save the order in one transaction.

[![ShopSphere directory tree showing Java packages, JSP views, assets, tests, database scripts and the Maven build](docs/images/project-structure.svg)](docs/images/project-structure.svg)

<details>
<summary><strong>Browse the source by task</strong></summary>

| Task | Start here |
| --- | --- |
| Handle a request | [Servlets](src/main/java/com/shopsphere/controller) · [Filters](src/main/java/com/shopsphere/filter) · [Filter order](src/main/webapp/WEB-INF/web.xml) |
| Change business rules | [Services](src/main/java/com/shopsphere/service) · [Models](src/main/java/com/shopsphere/model) · [Session security](src/main/java/com/shopsphere/security) |
| Work with MySQL | [Connection setup](src/main/java/com/shopsphere/config) · [Queries](src/main/java/com/shopsphere/dao) · [Database scripts](database) |
| Edit a page | [Storefront](src/main/webapp/WEB-INF/views) · [Admin](src/main/webapp/WEB-INF/views/admin) · [Shared tags](src/main/webapp/WEB-INF/tags) · [Styles and images](src/main/webapp/assets) |
| Build and test | [Maven](pom.xml) · [Java tests](src/test/java) · [Development and HTTP checks](scripts) |

</details>

## Verify

Stop the development server before running the full suite. The runner starts isolated MySQL and Tomcat instances and stops both when it finishes.

```sh
python3 scripts/dev.py check
```

| Suite | Coverage |
| --- | --- |
| Java | 73 tests, including 34 MySQL integration tests |
| Storefront HTTP | 16 catalog, 59 authentication, 46 cart and 66 checkout and order scenarios |
| Administration HTTP | 116 scenarios for inventory, products, categories, customers, coupons and orders |
| Database outages | 6 scenarios for unavailable data and error handling |

<details>
<summary><strong>What the checks cover</strong></summary>

Authentication checks include the sign-in throttle, content-security/security headers, accessible landmarks, and rejected excessive form parameters. Checks include schema constraints, literal search wildcards, pagination, preserved purchase prices, rollback, HTML output escaping, protected JSPs, and error statuses. Authentication checks cover duplicate email, server-assigned customer roles, invalid credentials, deactivated users, session and CSRF rotation, old-session replay, cross-session CSRF rejection, administrator access and role revocation, POST-only logout, cookies, credential redaction, and friendly database errors.

Cart checks cover session isolation, tampered price fields, malformed quantities, POST-only actions, stock/price changes, cart preservation through login, clearing on logout, and database failures.

Java tests also check concurrent adds, exact decimal totals, transaction rollback after partial writes, competing purchases of the last unit, concurrent duplicate submissions, deterministic product lock ordering, and recovery after a committed transaction loses its response.

Checkout HTTP checks cover shipping validation, authenticated ownership, quoted price/stock/cart conflicts, saved addresses, duplicate forms, immutable receipts, status changes, and history pagination.

Administrator checks exercise page rendering, product/category CRUD, version conflicts, stock changes racing with checkout, customer activation, role revocation, order progression, cancellation/restocking, output escaping, and pagination. Java tests also cover concurrent inventory edits, concurrent cancellation, and rollback after a failed restock or status update.

Temporary HTTP test accounts are removed and temporary test product changes are restored after each run.

</details>

To build and run unit tests without starting MySQL, use Maven. This skips the database and HTTP checks.

```sh
mvn clean verify
```

## Deploy

Use Tomcat 10.1 with JDK 25. Follow [database setup](database/README.md). Export the three variables shown in [the environment template](.env.example) in the shell that starts Tomcat. Java does not load `.env` automatically.

```sh
mvn clean package
cp target/shopsphere.war "$CATALINA_HOME/webapps/"
"$CATALINA_HOME/bin/catalina.sh" run
```

The welcome page omits featured products when MySQL is unavailable. Catalog requests return a generic 503 if the database is missing or unavailable; detailed errors remain in server logs.

Read the [security review](SECURITY.md) before deployment. It lists tested controls, production requirements and remaining risks. Automated checks cannot replace an independent security review.

## Project guide

<details>
<summary><strong>Authentication behavior</strong></summary>

Create an account at `/shopsphere/register` and sign in at `/shopsphere/login`. Registration always creates an active CUSTOMER, regardless of submitted role fields. Email addresses are trimmed and normalized to lowercase; MySQL enforces uniqueness. Passwords are not trimmed. Use at least 10 characters and no more than 72 UTF-8 bytes; oversized values are rejected to prevent BCrypt truncation. Hashes use an independent random salt and work factor 12. Hashes never enter JSPs or sessions.

Account, checkout, order-history, receipt, and administrator pages require login. Every authenticated request reloads the account status and role from MySQL so deactivation and role changes take effect immediately. Sessions expire after 30 minutes of inactivity, rotate their ID and CSRF token on login, and are invalidated on POST logout. Sign-in is throttled after five attempts for the same client-address/email pair within 15 minutes; a successful sign-in clears that bucket. The in-memory bucket is bounded and stores a SHA-256 key rather than the address/email pair. All state-changing requests require a session-bound CSRF token, including login and registration. Session cookies use HttpOnly and SameSite=Lax. For HTTPS deployments set SHOPSPHERE_SECURE_COOKIES=true, and configure trusted proxy handling as appropriate. HSTS is emitted only when the container marks the request as HTTPS. The local limiter is single-process and restarts clear its counters; a multi-instance deployment needs a shared rate-limit store. Local development uses HTTP and explicitly leaves Secure disabled.

There is no public administrator registration or seeded administrator account. See [local admin setup](#try-both-sides-of-an-order).

The helper only promotes an explicitly named, active account in shopsphere_local using the isolated local MySQL socket. It does not create accounts, set passwords, reactivate accounts, or access another database. The next request recognizes the new role. Open `http://localhost:8080/shopsphere/admin`. For your own deployment, grant roles through a trusted database administrator.

</details>

<details>
<summary><strong>Shopping cart behavior</strong></summary>

Add products from the collection or product detail page and open `/shopsphere/cart`. Guests and signed-in customers can use their own session cart. Additions merge quantities; Update replaces the quantity. Remove and Empty cart work through CSRF-protected POST forms. Successful actions redirect to the cart so refreshing the page does not repeat a change.

Only product IDs and quantities are stored in the session. Prices and availability come from MySQL, and money uses BigDecimal. The cart supports up to 25 different products and 99 units per product, subject to current stock. A view refresh removes inactive or sold-out products and reduces quantities that exceed remaining stock, with an explanatory notice. Price changes appear in the refreshed totals. A failed database read preserves cart quantities; removal/clearing does not require a database connection.

The cart survives login session rotation. Logout invalidates the session and clears the cart. Cart actions do not reserve or decrement inventory; stock changes only after a successful checkout transaction. There is no persistent cart across sessions or shipping/tax calculation.

</details>

<details>
<summary><strong>Checkout and orders</strong></summary>

Add products, open the cart, and choose Continue to checkout. Guests return to checkout after signing in. Enter a shipping address, review the total in Bangladeshi taka (BDT) and select Cash on Delivery (default), bKash or Nagad. The store arranges mobile transfers manually after checkout. The selected method appears in order history, receipts and admin orders. It does not confirm payment. The optional saved-address checkbox stores the address only after successful placement and prefills the next checkout. Order totals include items only: no online payment, shipping charge, or tax calculation is implemented.

Create percentage codes under **Admin → Coupons**. Customers can apply or remove one code on the checkout page before placing an order. Codes are case-insensitive and reusable until disabled. The store calculates the discount on the item subtotal and rounds once to the nearest poisha. The saved receipt and admin order show the code, savings and final total.

A checkout review lasts 30 minutes and belongs to its account and cart revision. CSRF protection also applies to submission. Changing cart quantities after review, or a product price/availability change, returns a conflict that requires a fresh review. Client-supplied prices, totals, status, currency, and user IDs cannot control an order.

OrderService performs placement on one JDBC connection and transaction. It locks the active account, checks the account/token unique key for a completed submission, locks all product rows in ascending ID order, rechecks prices and stock, updates inventory conditionally, and inserts the order, item snapshots, and optional address. Any failure rolls back the entire transaction and retains the cart. Only a successful commit clears the purchased cart. Repeated submissions return the same order, including recovery from a lost commit response; replaying an older successful form does not clear newly added cart items.

View `/shopsphere/orders` for paginated history and `/shopsphere/order?id=...` for an owned receipt and current status. Both queries scope ownership using the authenticated account. Product names, prices, and shipping details are copied into each order and stay unchanged when current product/address records change. Status progresses through Pending, Processing, Shipped, and Delivered, or Cancelled. Administrators manage allowed status changes at `/shopsphere/admin/orders`.

For an existing database, follow the upgrade notes in database/README.md before deploying this WAR. The local runner applies missing migrations automatically. Fresh installations use the complete schema and must not reapply migrations.

</details>

<details>
<summary><strong>Administrator management</strong></summary>

Open `/shopsphere/admin` for administrator sign-in, or choose Admin sign-in on the customer login page. The dashboard links to products, inventory, customers and orders. Each order status opens its filtered list. Inventory totals group active products by available units. The Customers page links to the orders for each account. The dashboard also shows the value of delivered orders in taka, including earlier dollar orders converted at the fixed catalog rate of ৳122 per US dollar. This metric describes delivered order value; no payment collection is implemented.

Products can be created, edited, archived, and reactivated. Archiving hides a product from the storefront while retaining its order references. Metadata edits never change stock. Inventory adjustments use positive or negative deltas and an expected product version, so a stale form cannot overwrite a sale or another edit. Product versions also advance during checkout and cancellation. The initial stock field applies only to newly created products.

Categories support creation, renaming, slug editing, and deletion when empty. Products, including archived products, must be moved before deleting a category. Category versions prevent stale edits. Customers can be searched, activated, and deactivated without exposing password hashes. These controls cannot change roles or disable administrator accounts.

Orders move Pending → Processing → Shipped → Delivered. Pending and Processing orders may instead be cancelled. Cancellation locks the order and its products, restores quantities once (including archived products), and updates status in one transaction. Repeated cancellation does not restore stock again. Shipped, Delivered, and Cancelled orders cannot be cancelled through this flow. Saved names, prices, and shipping details remain unchanged.

Every management action requires an active administrator, POST, and a valid CSRF token. The service rechecks and locks administrator access within each write transaction. Invalid input returns 400, permission failures 403, missing records 404, stale edits/business conflicts 409, and database failures a generic 503. Successful writes redirect to their management page.

</details>

<details>
<summary><strong>Implementation milestones</strong></summary>

- Phase 1: Maven WAR foundation, home servlet, JSP views, and responsive CSS.
- Phase 2: Six MySQL tables with foreign keys, indexes, monetary DECIMAL columns, check constraints, three categories, and nine sample products.
- Phase 3 foundation: Environment-based JDBC configuration; user, category, product, address, order, and order-item models; category/product queries, account lookup, customer order lookup, and catalog service validation.
- Phase 4: Registration with BCrypt hashes, login/logout, session ID rotation, CSRF tokens, account pages, administrator access control, and live account/role revalidation.
- Phase 5: Search, category filtering, pagination, product details, stock labels, empty results, and friendly HTTP 400/404/503 pages.
- Phase 6: Guest/customer session carts, add/update/remove/clear forms, current-price totals, stock reconciliation, and cart counts.
- Phase 7: Authenticated shipping checkout, transactional orders and inventory updates, duplicate-submission protection, saved addresses, receipts, order history, and status tracking.
- Phase 8: Administrator dashboard, product creation/editing/archiving, category CRUD, version-protected inventory, customer activation, and transactional order fulfillment/cancellation.
- Phase 9: Responsive/accessibility polish, security response headers, generic container error pages, Tomcat form limits, and bounded login throttling.

**Next steps** — Complete the production security review, deployment checks and deployment documentation.

</details>

[Run locally](#run-locally) · [Database setup](database/README.md) · [Photo credits](database/catalog.md) · [Security](SECURITY.md)
