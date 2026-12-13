"""Authentication checks for the isolated local runner. Temporary accounts are removed."""
from html.parser import HTMLParser
import http.cookiejar
import secrets
import urllib.error
import urllib.parse
import urllib.request

BASE = 'http://127.0.0.1:8080/shopsphere'


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, msg, headers, newurl):
        return None


class TokenParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.token = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == 'input' and attrs.get('name') == 'csrfToken':
            self.token = attrs.get('value')


def token(body):
    parser = TokenParser()
    parser.feed(body)
    assert parser.token, 'CSRF token missing from form'
    return parser.token


class Client:
    def __init__(self):
        self.cookies = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies), NoRedirect())

    def request(self, path, fields=None, cookie=None):
        headers = {'Cookie': cookie} if cookie else {}
        data = None if fields is None else urllib.parse.urlencode(fields, doseq=True).encode()
        request = urllib.request.Request(BASE + path, data=data, headers=headers)
        try:
            response = self.opener.open(request, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            return response.code, response.headers, response.read().decode('utf-8')

    def session_id(self):
        return next((cookie.value for cookie in self.cookies if cookie.name == 'JSESSIONID'), None)


def run_auth_smoke(sql):
    suffix = secrets.token_hex(8)
    email = 'http-' + suffix + '@example.test'
    admin_email = 'admin-' + suffix + '@example.test'
    password = 'Valid smoke password ' + suffix
    unsafe_name = 'Customer <script>alert(1)</script>'
    client = Client()
    checks = 0

    def check(condition, message):
        nonlocal checks
        assert condition, message
        checks += 1

    def db(statement):
        return sql(statement, 'shopsphere_test').stdout.strip()

    try:
        for path in ['/account', '/admin', '/admin/', '/admin/products']:
            status, headers, _ = client.request(path)
            expected = '/shopsphere/login?panel=admin' if path.startswith('/admin') else '/shopsphere/login'
            check(status == 303 and headers.get('Location') == expected, 'Guest protection failed: ' + path)
        client = Client()
        status, headers, body = client.request('/register')
        original_token = token(body)
        check(status == 200 and len(original_token) == 43, 'Registration form failed')
        cookie_header = headers.get('Set-Cookie', '')
        check('HttpOnly' in cookie_header and 'SameSite=Lax' in cookie_header, 'Cookie flags missing')
        check(headers.get('Cache-Control') == 'no-store, max-age=0' and "form-action 'self'" in headers.get('Content-Security-Policy', ''), 'Security headers missing')
        check(headers.get('X-Content-Type-Options') == 'nosniff' and headers.get('X-Frame-Options') == 'DENY' and headers.get('Referrer-Policy') == 'strict-origin-when-cross-origin', 'Core response headers missing')
        check(headers.get('Permissions-Policy') == 'camera=(), microphone=(), geolocation=(), payment=()' and headers.get('Cross-Origin-Opener-Policy') == 'same-origin' and headers.get('Cross-Origin-Resource-Policy') == 'same-origin', 'Additional security headers missing')
        check(headers.get('Content-Security-Policy') == "default-src 'self'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'; object-src 'none'", 'Content security policy changed unexpectedly')
        check(headers.get('Strict-Transport-Security') is None, 'HSTS must not be set over local HTTP')
        check('Skip to content' in body and '<main id="main-content"' in body, 'Accessible page landmarks missing')
        form = {'name': unsafe_name, 'email': email.upper(), 'password': password, 'confirmPassword': password, 'role': 'ADMIN', 'active': 'false'}
        check(client.request('/register', form)[0] == 403, 'Missing CSRF accepted')
        check(client.request('/register', dict(form, csrfToken='x' * 43))[0] == 403, 'Invalid CSRF accepted')
        other = Client()
        other_token = token(other.request('/register')[2])
        check(client.request('/register', dict(form, csrfToken=other_token))[0] == 403, 'Another session token accepted')
        status, _, invalid = client.request('/register', dict(form, csrfToken=original_token, confirmPassword='wrong'))
        check(status == 400 and 'Customer &lt;script&gt;' in invalid and unsafe_name not in invalid and password not in invalid, 'Validation or form escaping failed')
        status, headers, _ = client.request('/register', dict(form, csrfToken=original_token))
        check(status == 303 and headers.get('Location') == '/shopsphere/login?registered=1', 'Registration failed')
        saved = db("SELECT CONCAT(role,':',active,':',LEFT(password_hash,7),':',LENGTH(password_hash)) FROM users WHERE email='" + email + "'")
        check(saved == 'CUSTOMER:1:$2a$12$:60', 'Role assignment or BCrypt hash is wrong')
        check(client.request('/register', dict(form, csrfToken=original_token))[0] == 409, 'Duplicate email accepted')
        status, _, body = client.request('/login?registered=1')
        login_token = token(body)
        check(status == 200 and 'Your account is ready' in body, 'Registration success message missing')
        status, _, bad = client.request('/login', {'csrfToken': login_token, 'email': email, 'password': 'incorrect password'})
        check(status == 401 and 'Email or password is incorrect.' in bad, 'Bad password accepted')
        status, _, unknown = client.request('/login', {'csrfToken': login_token, 'email': 'unknown-' + email, 'password': password})
        check(status == 401 and 'Email or password is incorrect.' in unknown, 'Unknown account handling failed')
        check(client.request('/login', {'csrfToken': login_token, 'email': email, 'password': 'incorrect password'})[0] == 401, 'Repeated incorrect password handling failed')
        check(client.request('/login', {'csrfToken': login_token, 'email': email, 'password': 'incorrect password'})[0] == 401, 'Repeated incorrect password handling failed')
        check(client.request('/login', {'csrfToken': login_token, 'email': email, 'password': 'x' * 73})[0] == 401, 'Oversized password accepted')
        before_login = client.session_id()
        status, headers, _ = client.request('/login', {'csrfToken': login_token, 'email': email.upper(), 'password': password})
        logged_in_id = client.session_id()
        check(status == 303 and headers.get('Location') == '/shopsphere/account', 'Sign-in redirect failed')
        check(before_login != logged_in_id, 'Session ID did not rotate')
        status, _, account = client.request('/account')
        new_token = token(account)
        check(status == 200 and 'Account details' in account and 'Recent orders' in account and 'Administrator navigation' not in account and 'Customer &lt;script&gt;' in account and unsafe_name not in account, 'Account rendering failed')
        check(email in account and '$2a$12$' not in account and password not in account, 'Account leaked credentials')
        check(new_token != login_token, 'CSRF token did not rotate on login')
        check(Client().request('/account', cookie='JSESSIONID=' + before_login)[0] == 303, 'Old session still authenticates')
        for path in ['/admin', '/admin/', '/admin/products']:
            check(client.request(path)[0] == 403, 'Customer accessed admin page')
        check(client.request('/logout')[0] == 405 and client.request('/account')[0] == 200, 'GET changed authentication')
        check(client.request('/logout', {})[0] == 403 and client.request('/account')[0] == 200, 'Missing logout CSRF accepted')
        check(client.request('/logout', {'csrfToken': login_token})[0] == 403, 'Pre-login CSRF token survived')
        check(client.request('/login')[0] == 303 and client.request('/register')[0] == 303, 'Authenticated auth-form redirect failed')
        # Administrator status is assigned through trusted local test setup, never a registration parameter.
        admin = Client()
        registration_token = token(admin.request('/register')[2])
        status, _, _ = admin.request('/register', {'csrfToken': registration_token, 'name': 'Temporary administrator', 'email': admin_email, 'password': password, 'confirmPassword': password})
        check(status == 303, 'Temporary admin registration failed')
        db("UPDATE users SET role='ADMIN' WHERE email='" + admin_email + "'")
        panel = admin.request('/login?panel=admin')[2]
        check('Admin panel' in panel and 'cart-link' not in panel, 'Admin login view missing')
        admin_token = token(panel)
        check(admin.request('/login?panel=admin', {'csrfToken': admin_token, 'email': email, 'password': password})[0] == 403, 'Customer entered admin sign-in')
        status, headers, _ = admin.request('/login?panel=admin', {'csrfToken': admin_token, 'email': admin_email, 'password': password})
        check(status == 303 and headers.get('Location') == '/shopsphere/admin', 'Admin sign-in redirect failed')
        status, _, admin_body = admin.request('/admin')
        check(status == 200 and 'Store overview' in admin_body and 'Administrator navigation' in admin_body and 'cart-link' not in admin_body, 'Admin authorization failed')
        db("UPDATE users SET role='CUSTOMER' WHERE email='" + admin_email + "'")
        check(admin.request('/admin')[0] == 403, 'Role revocation did not take effect')
        db("UPDATE users SET active=FALSE WHERE email='" + admin_email + "'")
        check(admin.request('/account')[0] == 303, 'Deactivated account retained session')
        login_body = admin.request('/login')[2]
        status, _, disabled = admin.request('/login', {'csrfToken': token(login_body), 'email': admin_email, 'password': password})
        check(status == 401 and 'Email or password is incorrect.' in disabled, 'Deactivated account signed in')
        status, headers, _ = client.request('/logout', {'csrfToken': new_token})
        check(status == 303 and headers.get('Location') == '/shopsphere/login?loggedOut=1', 'Logout failed')
        check('Max-Age=0' in headers.get('Set-Cookie', ''), 'Session cookie not expired')
        check(client.request('/account')[0] == 303, 'Signed-out session still authenticates')
        check(Client().request('/account', cookie='JSESSIONID=' + logged_in_id)[0] == 303, 'Invalidated session replay accepted')
        check('You have signed out.' in client.request('/login?loggedOut=1')[2], 'Sign-out confirmation missing')
        throttle = Client()
        throttle_token = token(throttle.request('/login')[2])
        for attempt in range(5):
            status, _, throttled = throttle.request('/login', {'csrfToken': throttle_token, 'email': 'throttle-' + suffix + '@example.test', 'password': 'incorrect password'})
            check(status == 401 and 'Email or password is incorrect.' in throttled, 'Sign-in attempt was blocked too early')
        status, headers, throttled = throttle.request('/login', {'csrfToken': throttle_token, 'email': 'THROTTLE-' + suffix + '@example.test', 'password': password})
        check(status == 429 and int(headers.get('Retry-After', '0')) > 0 and 'Too many sign-in attempts.' in throttled, 'Login rate limit did not block a repeated account')
        check(headers.get('Cache-Control') == 'no-store', 'Rate-limit response was cacheable')
        oversized = Client()
        csrf = token(oversized.request('/login')[2])
        fields = [('csrfToken', csrf), ('email', 'large@example.test'), ('password', 'not a password')] + [('extra'+str(i), 'x') for i in range(110)]
        status, _, rejected = oversized.request('/login', fields)
        check(status == 400 and 'Let&rsquo;s check that request.' in rejected and 'Exception' not in rejected and 'maxParameterCount' not in rejected, 'Excessive request parameters were accepted or exposed a container error')
        print(f'PASS: {checks} authentication HTTP checks', flush=True)
        return checks
    finally:
        # Only the random accounts created by this run are removed.
        db("DELETE FROM users WHERE email IN ('" + email + "','" + admin_email + "')")


def check_auth_outage():
    client = Client()
    csrf = token(client.request('/login')[2])
    status, _, body = client.request('/login', {'csrfToken': csrf, 'email': 'outage@example.test', 'password': 'valid outage password'})
    assert status == 503 and 'temporarily unavailable' in body and 'SQLException' not in body
    csrf = token(client.request('/register')[2])
    status, _, body = client.request('/register', {'csrfToken': csrf, 'name': 'Outage test', 'email': 'outage@example.test', 'password': 'valid outage password', 'confirmPassword': 'valid outage password'})
    assert status == 503 and 'temporarily unavailable' in body and 'SQLException' not in body
    print('PASS: registration and login database-outage checks', flush=True)
