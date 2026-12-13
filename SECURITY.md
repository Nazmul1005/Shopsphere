# ShopSphere security review

Review scope: source configuration, servlet/filter routing, SQL parameter binding, JSP output handling, session behavior, checkout transactions, administrator controls, and isolated MySQL/Tomcat HTTP tests. This is an engineering review, not an independent penetration test or certification.

## Controls implemented and verified

- Passwords are hashed with BCrypt cost 12; email/password mismatch responses are generic. Registration always assigns CUSTOMER. Passwords longer than BCrypt's 72-byte input limit are rejected.
- Sign-in attempts are capped at five per normalized client-address/email pair per 15-minute window. Keys are SHA-256 digests. The map is bounded to 10,000 buckets and expired buckets are reclaimed. The throttle runs before BCrypt. A successful login resets its bucket.
- Dynamic POST actions require a session-bound CSRF token. Login rotates the session ID and CSRF token; logout invalidates the session. Session cookies use HttpOnly and SameSite=Lax. Secure is opt-in for HTTPS through SHOPSPHERE_SECURE_COOKIES.
- Every authenticated request rechecks account status/role against MySQL. Administrator writes also lock and recheck the active administrator within each transaction. Customers cannot alter roles or disable administrator accounts.
- Product, category, order, and customer searches use prepared statements. Database prices, roles, status, ownership, and stock are authoritative. JSP content from users/database is rendered with JSTL escaping.
- Checkout locks account and products, verifies price/stock, and commits stock, order, item snapshots, and optional address in one transaction. Administration checks edit versions; order cancellation restores inventory and updates status atomically.
- Responses set CSP, frame/content-type protections, referrer and permissions policies, COOP/CORP, and no-store on dynamic pages. HSTS is sent only when `request.isSecure()` is true. Container error pages do not render exception details.
- Tomcat's HTTP connector in the local runner rejects requests with more than 100 parameters or more than 65,536 form-body bytes through `FailedRequestFilter`. `maxParameterCount` limits parsed parameters and `maxPostSize` limits form data converted to request parameters; neither replaces a general request-body/network limit. Tomcat's `maxPostSize` applies to parameter parsing rather than being a general request-body cap; uploaded files are not supported.
- Java unit tests, isolated MySQL transaction/concurrency tests, and end-to-end servlet tests exercise these controls. Run `python3 scripts/dev.py check`.

## Production deployment requirements

1. Use HTTPS end-to-end where possible. If TLS ends at a reverse proxy, configure Tomcat's Remote IP Valve or trusted proxy settings so `request.isSecure()` and client address handling reflect only the verified proxy. Set SHOPSPHERE_SECURE_COOKIES=true. HSTS is emitted only after Tomcat recognizes the request as HTTPS.
2. Set Tomcat connector `maxParameterCount`, `maxPostSize`, and suitable header/connection timeouts for your application; install Tomcat's `FailedRequestFilter` before filters that read request parameters. The local runner applies 100 parameters and 65,536 form bytes. Size limits must fit expected forms.
3. The login limiter is in-memory and specific to one JVM; restarts clear it, and separate instances do not share it. Use a shared, atomic Redis/database limiter with monitoring for a clustered or public deployment. Use a trusted proxy configuration and network-level abuse protection.
4. Use a dedicated database identity with least privilege, managed secrets, encrypted database connections, and a production connection pool. Current short-lived `DriverManager` connections are suitable only for this small learning application. Do not run application SQL as database root.
5. Restrict the local `scripts/promote_admin.py` helper to the isolated development environment. Promote production administrators through an audited, privileged provisioning process. Keep test utilities, local `.tools` data, and development credentials out of production.
6. Take encrypted, tested database backups. Order addresses and customer emails are personal information. Define access, retention, deletion, monitoring, incident response, and legal/privacy requirements before production use.
7. Configure request, access, and database logs with rotation and restricted access. Do not log passwords, CSRF tokens, cookies, checkout tokens, or full shipping addresses. Monitor repeated throttling, authorization failures, and transaction conflicts.
8. Add account recovery/email verification, payment provider integration, shipping/tax rules, a documented privacy/retention policy, operational health/metrics, and a separate security assessment before a public launch. The current checkout does not collect payment, calculate tax, or charge shipping.

## Remaining risks and known limitations

- This project is a learning storefront, not payment-ready. No payment provider, fraud workflow, tax/shipping calculations, or refund mechanism is integrated.
- Rate-limit state is process-local. Registration has no automated email verification, account recovery, or signup throttle. Unknown email lookup still runs a dummy BCrypt hash, but this is not a full account-enumeration timing assessment.
- TLS, MySQL TLS, database pooling, secret rotation, backups, and production proxy configuration are deployment responsibilities and were not exercised in local HTTP tests.
- Security tests cover known paths and cases but cannot establish absence of vulnerabilities. Review dependencies and deployment configuration regularly; arrange an independent penetration test before public launch.
