# ShopSphere

A Java e-commerce application built incrementally with Java 25, Jakarta Servlets, JSP, JDBC, MySQL, and Maven. Deployable as a WAR on Tomcat 10.1.

## Implemented

- Phase 1: Maven WAR foundation, home servlet, JSP views, and responsive CSS.
- Phase 2: Six MySQL tables with foreign keys, indexes, monetary DECIMAL columns, check constraints, three categories, and nine sample products.
- Phase 3 foundation: Environment-based JDBC configuration; user, category, product, address, order, and order-item models; category/product queries, account lookup, customer order lookup, and catalog service validation.
- Phase 4: Registration with BCrypt hashes, login/logout, session ID rotation, CSRF tokens, account pages, administrator access control, and live account/role revalidation.
- Phase 6: Guest/customer session carts, add/update/remove/clear forms, current-price totals, stock reconciliation, and cart counts.
- Phase 7: Authenticated shipping checkout, transactional orders and inventory updates, duplicate-submission protection, saved addresses, receipts, order history, and status tracking.
- Phase 8: Administrator dashboard, product creation/editing/archiving, category CRUD, version-protected inventory, customer activation, and transactional order fulfillment/cancellation.
- Phase 9: Responsive/accessibility polish, security response headers, generic container error pages, Tomcat form limits, and bounded login throttling.
- Read-only catalog from Phase 5: Search, category filtering, pagination, product details, stock labels, empty results, and friendly HTTP 400/404/503 pages.

Administrator management and the customer shopping flow are implemented. Checkout places real database orders but does not collect online payment or calculate shipping/tax charges. No demo accounts are created. Register a customer through the site. Sign-in opens the customer account or admin dashboard according to the stored role. Checkout and order history links return to the requested page. See [catalog sources](database/catalog.md) for photo credits and sample details.

## Run locally

Requirements: JDK 25, Python 3, MySQL 8.4 server/client binaries (`mysqld` and `mysql` on PATH), and Maven 3.9+. The local Maven installation under `.tools/apache-maven-3.9.11` is also supported.

```sh
python3 scripts/dev.py serve
```

Open `http://localhost:8080/shopsphere/` or `http://localhost:8080/shopsphere/products`.

The runner downloads checksum-verified Tomcat 10.1.63, starts an isolated MySQL instance on loopback port 3307, creates development and test databases, builds the WAR, runs Java/MySQL integration tests and HTTP smoke checks, then starts the development storefront on loopback port 8080. HTTP checks use shopsphere_test and a separate Tomcat base; the storefront uses shopsphere_local. Product data and sessions from the development storefront are not used by automated checks. Ctrl+C stops both servers. It does not change system services. Both ports must be available.

Generated tools, logs, data, and a random development database password stay in gitignored `.tools/`. Credentials are saved in a file with owner-only permissions. Preserve this folder to keep local data. The runner chooses matching MySQL binaries and checks the data directory against its last successful server version before startup; set `SHOPSPHERE_MYSQL_HOME` to an installation’s root directory if you have multiple MySQL versions installed. The runner applies schema/seed scripts only to empty databases, applies missing additive checkout-token and administrator edit-version migrations to existing databases, and stops on partial schemas. The integration test database is reserved for automated tests and must retain the original sample data.

The runner is a local development helper; its isolated database bootstrap uses a local administrator account. Production should use a separately provisioned database, a restricted application account, TLS, connection pooling, and managed credentials.

## Verify

```sh
python3 scripts/dev.py check
```

This starts isolated MySQL and Tomcat, runs 72 Java tests (including 34 real-MySQL integration tests), checks 15 catalog, 59 authentication, 46 cart, 55 checkout/order, and 83 administrator HTTP scenarios plus six database-outage scenarios, and stops both servers. Authentication checks include the sign-in throttle, content-security/security headers, accessible landmarks, and rejected excessive form parameters. Checks include schema constraints, literal search wildcards, pagination, preserved purchase prices, rollback, HTML output escaping, protected JSPs, and error statuses. Authentication checks cover duplicate email, server-assigned customer roles, invalid credentials, deactivated users, session and CSRF rotation, old-session replay, cross-session CSRF rejection, administrator access and role revocation, POST-only logout, cookies, credential redaction, and friendly database errors. Cart checks cover session isolation, tampered price fields, malformed quantities, POST-only actions, stock/price changes, cart preservation through login, clearing on logout, and database failures. Java tests also check concurrent adds, exact decimal totals, transaction rollback after partial writes, competing purchases of the last unit, concurrent duplicate submissions, deterministic product lock ordering, and recovery after a committed transaction loses its response. Checkout HTTP checks cover shipping validation, authenticated ownership, quoted price/stock/cart conflicts, saved addresses, duplicate forms, immutable receipts, status changes, and history pagination. Administrator checks exercise page rendering, product/category CRUD, version conflicts, stock changes racing with checkout, customer activation, role revocation, order progression, cancellation/restocking, output escaping, and pagination. Java tests also cover concurrent inventory edits, concurrent cancellation, and rollback after a failed restock or status update. Temporary HTTP test accounts are removed and temporary test product changes are restored after each run. Stop a running `serve` process first.

For a build and service unit tests without starting MySQL:

```sh
.tools/apache-maven-3.9.11/bin/mvn clean verify
```

Database integration tests skip explicitly unless the local runner enables them with the isolated test database. A successful standalone Maven build does not establish database or HTTP correctness.

## Deploy to your own MySQL and Tomcat

Follow [database setup](database/README.md). Export the three variables shown in `.env.example` in the shell that starts Tomcat. Java does not load `.env` automatically. Use JDK 25 to run Tomcat because the WAR targets Java 25.

```sh
.tools/apache-maven-3.9.11/bin/mvn clean package
cp target/shopsphere.war "$CATALINA_HOME/webapps/"
"$CATALINA_HOME/bin/catalina.sh" run
```

The welcome page omits featured products when MySQL is unavailable. Catalog requests return a generic 503 if the database is missing or unavailable; detailed errors remain in server logs.

## Structure

```text
database/                 Initial schema, additive migrations, seed data, setup notes
scripts/dev.py            Isolated development server and verification
src/main/java/com/shopsphere/
  config/                 Environment-based JDBC connection setup
  model/                  Data objects with BigDecimal prices
  dao/                    Prepared SQL statements and resource cleanup
  service/                Catalog, identity, BCrypt, cart, transactional orders
  controller/             Catalog, auth, cart, checkout, orders, account, admin routes
  filter/                 Ordered encoding, request limits, headers, CSRF, login, and role checks
  security/               Session authentication, CSRF, checkout reviews, sign-in throttling
src/main/webapp/WEB-INF/   Private JSP templates and servlet configuration
src/main/webapp/assets/   Local responsive styles
src/test/java/            Service and real-database integration tests
```

## Authentication behavior

Create an account at `/shopsphere/register` and sign in at `/shopsphere/login`. Registration always creates an active CUSTOMER, regardless of submitted role fields. Email addresses are trimmed and normalized to lowercase; MySQL enforces uniqueness. Passwords are not trimmed. Use at least 10 characters and no more than 72 UTF-8 bytes; oversized values are rejected to prevent BCrypt truncation. Hashes use an independent random salt and work factor 12. Hashes never enter JSPs or sessions.

Account, checkout, order-history, receipt, and administrator pages require login. Every authenticated request reloads the account status and role from MySQL so deactivation and role changes take effect immediately. Sessions expire after 30 minutes of inactivity, rotate their ID and CSRF token on login, and are invalidated on POST logout. Sign-in is throttled after five attempts for the same client-address/email pair within 15 minutes; a successful sign-in clears that bucket. The in-memory bucket is bounded and stores a SHA-256 key rather than the address/email pair. All state-changing requests require a session-bound CSRF token, including login and registration. Session cookies use HttpOnly and SameSite=Lax. For HTTPS deployments set SHOPSPHERE_SECURE_COOKIES=true, and configure trusted proxy handling as appropriate. HSTS is emitted only when the container marks the request as HTTPS. The local limiter is single-process and restarts clear its counters; a multi-instance deployment needs a shared rate-limit store. Local development uses HTTP and explicitly leaves Secure disabled.

There is no public administrator registration or seeded administrator account. To grant administrator access in development, register your own account through the site, keep the local server running, and run this command with that account's email:

```sh
python3 scripts/promote_admin.py your@email.com
```

The helper only promotes an explicitly named, active account in shopsphere_local using the isolated local MySQL socket. It does not create accounts, set passwords, reactivate accounts, or access another database. The next request recognizes the new role. Open `http://localhost:8080/shopsphere/admin`. For your own deployment, grant roles through a trusted database administrator.

## Shopping cart behavior

Add products from the collection or product detail page and open `/shopsphere/cart`. Guests and signed-in customers can use their own session cart. Additions merge quantities; Update replaces the quantity. Remove and Empty cart work through CSRF-protected POST forms. Successful actions redirect to the cart so refreshing the page does not repeat a change.

Only product IDs and quantities are stored in the session. Prices and availability come from MySQL, and money uses BigDecimal. The cart supports up to 25 different products and 99 units per product, subject to current stock. A view refresh removes inactive or sold-out products and reduces quantities that exceed remaining stock, with an explanatory notice. Price changes appear in the refreshed totals. A failed database read preserves cart quantities; removal/clearing does not require a database connection.

The cart survives login session rotation. Logout invalidates the session and clears the cart. Cart actions do not reserve or decrement inventory; stock changes only after a successful checkout transaction. There is no persistent cart across sessions or shipping/tax calculation.

## Checkout and orders

Add products, open the cart, and choose Continue to checkout. Guests return to checkout after signing in. Enter a shipping address and review the server-generated USD total. The optional saved-address checkbox stores the address only after successful placement and prefills the next checkout. Order totals include items only: no online payment, shipping charge, or tax calculation is implemented.

A checkout review lasts 30 minutes and belongs to its account and cart revision. CSRF protection also applies to submission. Changing cart quantities after review, or a product price/availability change, returns a conflict that requires a fresh review. Client-supplied prices, totals, status, currency, and user IDs cannot control an order.

OrderService performs placement on one JDBC connection and transaction. It locks the active account, checks the account/token unique key for a completed submission, locks all product rows in ascending ID order, rechecks prices and stock, updates inventory conditionally, and inserts the order, item snapshots, and optional address. Any failure rolls back the entire transaction and retains the cart. Only a successful commit clears the purchased cart. Repeated submissions return the same order, including recovery from a lost commit response; replaying an older successful form does not clear newly added cart items.

View `/shopsphere/orders` for paginated history and `/shopsphere/order?id=...` for an owned receipt and current status. Both queries scope ownership using the authenticated account. Product names, prices, and shipping details are copied into each order and stay unchanged when current product/address records change. Status progresses through Pending, Processing, Shipped, and Delivered, or Cancelled. Administrators manage allowed status changes at `/shopsphere/admin/orders`.

For an existing database, follow the upgrade notes in database/README.md before deploying this WAR. The local runner applies missing migrations automatically. Fresh installations use the complete schema and must not reapply migrations.

## Administrator management

Open `/shopsphere/admin` for administrator sign-in, or choose Admin sign-in on the customer login page. The dashboard links to products, inventory, customers and orders. Each order status opens its filtered list. Inventory totals group active products by available units. The Customers page links to the orders for each account. The dashboard also shows the USD value of delivered orders. This metric describes delivered order value; no payment collection is implemented.

Products can be created, edited, archived, and reactivated. Archiving hides a product from the storefront while retaining its order references. Metadata edits never change stock. Inventory adjustments use positive or negative deltas and an expected product version, so a stale form cannot overwrite a sale or another edit. Product versions also advance during checkout and cancellation. The initial stock field applies only to newly created products.

Categories support creation, renaming, slug editing, and deletion when empty. Products, including archived products, must be moved before deleting a category. Category versions prevent stale edits. Customers can be searched, activated, and deactivated without exposing password hashes. These controls cannot change roles or disable administrator accounts.

Orders move Pending → Processing → Shipped → Delivered. Pending and Processing orders may instead be cancelled. Cancellation locks the order and its products, restores quantities once (including archived products), and updates status in one transaction. Repeated cancellation does not restore stock again. Shipped, Delivered, and Cancelled orders cannot be cancelled through this flow. Saved names, prices, and shipping details remain unchanged.

Every management action requires an active administrator, POST, and a valid CSRF token. The service rechecks and locks administrator access within each write transaction. Invalid input returns 400, permission failures 403, missing records 404, stale edits/business conflicts 409, and database failures a generic 503. Successful writes redirect to their management page.

## Next milestone

Phase 9: frontend polish, consistent error handling, validation, and production security review. Then Phase 10: full deployment checks and deployment documentation.

## Security review and deployment limits

See [security review](SECURITY.md) for tested controls, deployment requirements, and remaining risks. Login throttle, CSRF, role checks, database transaction tests, and HTTP smoke checks are automated; these checks do not replace an independent penetration test.
