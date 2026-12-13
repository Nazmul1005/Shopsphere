"""Cart HTTP checks. Database mutations affect only the isolated runner and are restored."""
from decimal import Decimal
from html.parser import HTMLParser
import secrets
from auth_smoke import Client, token


class TotalParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.reading = False
        self.value = ''

    def handle_starttag(self, tag, attrs):
        if dict(attrs).get('id') == 'cart-total':
            self.reading = True

    def handle_endtag(self, tag):
        if tag == 'strong':
            self.reading = False

    def handle_data(self, value):
        if self.reading:
            self.value += value


def total(body):
    parser = TotalParser()
    parser.feed(body)
    if parser.value:
        assert parser.value.strip().startswith('৳'), 'Missing taka symbol on cart total'
    return Decimal(parser.value.strip().removeprefix('৳').replace(',', '')) if parser.value else Decimal('0.00')


def run_cart_smoke(sql):
    client = Client()
    other = Client()
    email = 'cart-' + secrets.token_hex(8) + '@example.test'
    password = 'Valid cart password ' + secrets.token_hex(8)
    checks = 0
    originals = []

    def check(condition, message):
        nonlocal checks
        assert condition, message
        checks += 1

    def db(statement):
        return sql(statement, 'shopsphere_test').stdout.strip()

    def page():
        status, _, body = client.request('/cart')
        assert status == 200, 'Cart page failed'
        return body

    def action(path, fields=None, csrf=None):
        fields = dict(fields or {})
        cart_body = page()
        if 'name="csrfToken"' not in cart_body:
            cart_body = client.request('/products')[2]
        fields['csrfToken'] = csrf or token(cart_body)
        status, headers, body = client.request('/cart/' + path, fields)
        assert status == 303 and headers.get('Location') == '/shopsphere/cart', 'Cart POST redirect failed'
        return page()

    for row in db('SELECT id,price,stock,active FROM products WHERE id IN (4,8) ORDER BY id').splitlines():
        product_id, price, stock, active = row.split('	')
        originals.append((int(product_id), Decimal(price), int(stock), int(active)))
    try:
        body = page()
        check('Your cart is waiting for a good find.' in body and total(body) == 0, 'Empty cart failed')
        other_body = other.request('/products')[2]
        check(client.request('/cart/add', {'productId': 4, 'quantity': 1})[0] == 403, 'Cart accepted missing CSRF')
        check(client.request('/cart/add', {'csrfToken': token(other_body), 'productId': 4, 'quantity': 1})[0] == 403, 'Cart accepted another session CSRF')
        body = action('add', {'productId': 6, 'quantity': 1})
        check('out of stock' in body and total(body) == 0, 'Out-of-stock add accepted')
        body = action('add', {'productId': 4, 'quantity': 2, 'price': '0.01', 'subtotal': '0.02'})
        check(total(body) == Decimal('4392.00') and 'added to your cart.' in body, 'Add or canonical price failed')
        check('class="cart-count">2</span>' in body, 'Cart count failed')
        check('added to your cart.' not in page(), 'Flash message did not clear after first display')
        check('Your cart is waiting for a good find.' in other.request('/cart')[2], 'Session carts are not isolated')
        body = action('add', {'productId': 4, 'quantity': 1})
        check(total(body) == Decimal('6588.00') and body.count('class="cart-row"') == 1, 'Repeated add did not merge')
        body = action('update', {'productId': 4, 'quantity': 5})
        check(total(body) == Decimal('10980.00'), 'Quantity update was not a replacement')
        for quantity in ['0', '-1', '100', 'abc', '1.5', '99999999999999999999', '33']:
            body = action('update', {'productId': 4, 'quantity': quantity})
            check(total(body) == Decimal('10980.00') and 'role="alert"' in body, 'Invalid quantity changed cart: ' + quantity)
        for product_id in ['0', '-1', 'abc', '99999999']:
            body = action('add', {'productId': product_id, 'quantity': 1})
            check(total(body) == Decimal('10980.00') and 'role="alert"' in body, 'Invalid product changed cart')
        body = action('update', {'productId': 8, 'quantity': 1})
        check(total(body) == Decimal('10980.00') and 'no longer in your cart' in body, 'Update introduced absent item')
        for path in ['/cart/add', '/cart/update', '/cart/remove', '/cart/clear']:
            status, headers, _ = client.request(path)
            check(status == 405 and headers.get('Allow') == 'POST', 'GET allowed a cart mutation')
        check(total(page()) == Decimal('10980.00'), 'GET mutation changed cart')
        check(client.request('/cart/clear', {})[0] == 403 and total(page()) == Decimal('10980.00'), 'Clear accepted missing CSRF')
        body = action('add', {'productId': 8, 'quantity': 1})
        check(total(body) == Decimal('12444.00') and body.count('class="cart-row"') == 2, 'Multi-item total failed')
        body = action('remove', {'productId': 8})
        check(total(body) == Decimal('10980.00') and body.count('class="cart-row"') == 1, 'Removal failed')
        action('add', {'productId': 8, 'quantity': 1})
        db('UPDATE products SET price=2501.00 WHERE id=4')
        check(total(page()) == Decimal('13969.00'), 'Cart did not refresh database price')
        db('UPDATE products SET stock=2 WHERE id=4')
        body = page()
        check(total(body) == Decimal('6466.00') and 'quantity was reduced to 2' in body, 'Stock reduction did not reconcile')
        db('UPDATE products SET active=FALSE WHERE id=8')
        body = page()
        check(total(body) == Decimal('5002.00') and 'unavailable product was removed' in body, 'Inactive product was retained')
        db('UPDATE products SET stock=0 WHERE id=4')
        body = page()
        check(total(body) == 0 and 'removed because it is out of stock' in body, 'Sold-out product was retained')
        for product_id, price, stock, active in originals:
            db(f'UPDATE products SET price={price},stock={stock},active={active} WHERE id={product_id}')
        body = action('add', {'productId': 4, 'quantity': 2})
        before_login = client.session_id()
        csrf = token(client.request('/register')[2])
        status, _, _ = client.request('/register', {'csrfToken': csrf, 'name': 'Temporary cart customer', 'email': email, 'password': password, 'confirmPassword': password})
        check(status == 303, 'Cart customer registration failed')
        login_token = token(client.request('/login')[2])
        status, _, _ = client.request('/login', {'csrfToken': login_token, 'email': email, 'password': password})
        check(status == 303 and client.session_id() != before_login, 'Cart login failed to rotate session')
        check(total(page()) == Decimal('4392.00'), 'Login lost guest cart')
        current_token = token(page())
        check(client.request('/cart/add', {'csrfToken': login_token, 'productId': 4, 'quantity': 1})[0] == 403, 'Old login token changed cart')
        check(client.request('/logout', {'csrfToken': current_token})[0] == 303, 'Cart logout failed')
        check('Your cart is waiting for a good find.' in page(), 'Logout did not clear session cart')
        other_token = token(other.request('/products')[2])
        other.request('/cart/add', {'csrfToken': other_token, 'productId': 4, 'quantity': 1})
        check(total(other.request('/cart')[2]) == Decimal('2196.00'), 'Other session add failed')
        check('Your cart is waiting for a good find.' in page(), 'Other session changed current cart')
        check(other.request('/cart/clear', {'csrfToken': other_token})[0] == 303, 'Clear failed')
        check('Your cart is waiting for a good find.' in other.request('/cart')[2], 'Clear retained products')
        check(db('SELECT stock FROM products WHERE id=4') == str(originals[0][2]), 'Cart reserved or changed inventory')
        check(Client().request('/WEB-INF/views/cart.jsp')[0] == 404, 'Cart JSP is exposed')
        print(f'PASS: {checks} cart HTTP checks', flush=True)
        return checks
    finally:
        for product_id, price, stock, active in originals:
            db(f'UPDATE products SET price={price},stock={stock},active={active} WHERE id={product_id}')
        db("DELETE FROM users WHERE email='" + email + "'")


def prepare_cart_outage():
    client = Client()
    csrf = token(client.request('/products')[2])
    assert client.request('/cart/add', {'csrfToken': csrf, 'productId': 4, 'quantity': 2})[0] == 303
    assert total(client.request('/cart')[2]) == Decimal('4392.00')
    return client, csrf


def check_cart_outage(prepared):
    client, csrf = prepared
    status, _, body = client.request('/cart')
    assert status == 503 and 'Cart temporarily unavailable' in body and 'SQLException' not in body
    assert 'class="cart-count">2</span>' in body, 'Database failure lost cart quantities'
    status, _, body = client.request('/cart/add', {'csrfToken': csrf, 'productId': 4, 'quantity': 1})
    assert status == 503 and 'class="cart-count">2</span>' in body, 'Failed add changed cart'
    status, _, _ = client.request('/cart/clear', {'csrfToken': csrf})
    assert status == 303 and 'Your cart is waiting for a good find.' in client.request('/cart')[2], 'Clear depends on database'
    print('PASS: 3 cart database-outage checks', flush=True)
