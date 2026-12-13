"""Real checkout HTTP flows against the dedicated test database; all fixtures are removed."""
from decimal import Decimal
from html.parser import HTMLParser
import secrets
from auth_smoke import Client, token


class ReviewParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.review = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == 'input' and attrs.get('name') == 'checkoutToken':
            self.review = attrs.get('value')


def review_token(body):
    parser = ReviewParser()
    parser.feed(body)
    assert parser.review, 'Checkout review token missing'
    return parser.review


def run_checkout_smoke(sql):
    checks = 0
    emails = []
    product_ids = []
    shipping = {'recipient': 'Buyer <img src=x onerror=alert(1)>', 'phone': '+1 555 010 1234', 'line1': 'Original street', 'line2': 'Suite 2', 'city': 'City', 'region': 'Region', 'postalCode': '1000', 'countryCode': 'US', 'saveAddress': '1'}

    def db(statement):
        return sql(statement, 'shopsphere_test').stdout.strip()

    def check(condition, message):
        nonlocal checks
        assert condition, message
        checks += 1

    def product(name, price, stock):
        # Names and numeric values are fixed test fixtures, not request inputs.
        value = db(f"INSERT INTO products(category_id,name,description,price,stock) VALUES ((SELECT MIN(id) FROM categories),'{name}','HTTP checkout fixture',{price},{stock}); SELECT LAST_INSERT_ID();")
        product_id = int(value)
        product_ids.append(product_id)
        return product_id

    def customer(client=None):
        client = client or Client()
        email = 'checkout-http-' + secrets.token_hex(8) + '@example.test'
        password = 'Checkout password ' + secrets.token_hex(8)
        emails.append(email)
        csrf = token(client.request('/register')[2])
        assert client.request('/register', {'csrfToken': csrf, 'name': 'Checkout customer', 'email': email, 'password': password, 'confirmPassword': password})[0] == 303
        csrf = token(client.request('/login')[2])
        status, headers, _ = client.request('/login', {'csrfToken': csrf, 'email': email, 'password': password})
        assert status == 303
        user_id = int(db("SELECT id FROM users WHERE email='" + email + "'"))
        return client, user_id, headers.get('Location')

    def add(client, product_id, quantity):
        csrf = token(client.request('/product?id=' + str(product_id))[2])
        assert client.request('/cart/add', {'csrfToken': csrf, 'productId': product_id, 'quantity': quantity})[0] == 303

    def quote(client):
        status, _, body = client.request('/checkout')
        assert status == 200, 'Checkout page failed'
        return body, {'csrfToken': token(body), 'checkoutToken': review_token(body), 'paymentMethod': 'COD', **shipping}

    def count_orders(user_id):
        return int(db('SELECT COUNT(*) FROM orders WHERE user_id=' + str(user_id)))

    try:
        first = product('Checkout <script>alert(1)</script>', '8.50', 12)
        second = product('Checkout notebook', '12.00', 5)
        guest = Client()
        for path in ['/orders', '/order?id=1', '/checkout']:
            status, headers, _ = guest.request(path)
            check(status == 303 and headers.get('Location') == '/shopsphere/login', 'Anonymous order access: ' + path)
        add(guest, first, 2)
        csrf = token(guest.request('/cart')[2])
        check(guest.request('/checkout', {'csrfToken': csrf, 'checkoutToken': 'x' * 43, **shipping})[0] == 303, 'Guest checkout POST was accepted')
        client, user_id, destination = customer(guest)
        check(destination == '/shopsphere/checkout', 'Checkout did not resume after login')
        other, other_id, _ = customer()
        check(other.request('/checkout')[0] == 303, 'Empty-cart checkout was allowed')
        check('Your first order starts with a good find.' in other.request('/orders')[2], 'Empty history failed')
        add(client, second, 1)
        body, form = quote(client)
        check('৳29.00' in body and 'Checkout &lt;script&gt;' in body and '<script>alert(1)</script>' not in body, 'Checkout totals or escaping failed')
        check(review_token(quote(client)[0]) == form['checkoutToken'], 'Unchanged checkout did not reuse its submission token')
        check(client.request('/checkout', {k: v for k, v in form.items() if k != 'csrfToken'})[0] == 403, 'Checkout accepted missing CSRF')
        check(client.request('/checkout', dict(form, checkoutToken='x' * 43))[0] == 409, 'Unknown checkout token accepted')
        check('value="COD" checked' in body and 'bKash' in body and 'Nagad' in body, 'Checkout payment options missing')
        for invalid_form in [dict(form, paymentMethod='OTHER'), {k: v for k, v in form.items() if k != 'paymentMethod'}]:
            status, _, invalid = client.request('/checkout', invalid_form)
            check(status == 400 and 'Choose a payment method.' in invalid, 'Invalid payment method accepted')
        form['paymentMethod'] = 'BKASH'
        other_csrf = token(other.request('/account')[2])
        check(other.request('/checkout', dict(form, csrfToken=other_csrf))[0] == 409, 'Another account used a checkout review')
        for field, value in [('recipient', ''), ('phone', 'abc1234567'), ('line1', ''), ('city', 'x' * 101), ('postalCode', ''), ('countryCode', 'ZZ'), ('line2', 'Line' + chr(10) + 'break')]:
            status, _, invalid = client.request('/checkout', dict(form, **{field: value}))
            check(status == 400 and 'role="alert"' in invalid, 'Invalid shipping accepted: ' + field)
        status, _, invalid = client.request('/checkout', dict(form, phone='invalid'))
        check(status == 400 and '&lt;img' in invalid and '<img src=x' not in invalid, 'Shipping form output was not escaped')
        check('value="BKASH" checked' in invalid, 'Payment selection lost on validation error')
        check(count_orders(user_id) == 0 and db('SELECT stock FROM products WHERE id=' + str(first)) == '12', 'Invalid checkout changed data')
        tampered = dict(form, userId=str(other_id), total='0.01', unitPrice='0.01', currency='EUR', status='DELIVERED')
        status, headers, _ = client.request('/checkout', tampered)
        location = headers.get('Location', '')
        check(status == 303 and location.startswith('/shopsphere/order?id='), 'Order placement failed')
        order_id = int(location.split('id=')[1].split('&')[0])
        relative = location.removeprefix('/shopsphere')
        status, _, receipt = client.request(relative)
        check(status == 200 and 'Your order is placed.' in receipt and '৳29.00' in receipt and 'Pending' in receipt, 'Receipt failed')
        check('Checkout &lt;script&gt;' in receipt and '&lt;img' in receipt and '<script>' not in receipt and '<img src=x' not in receipt, 'Receipt output escaping failed')
        check('bKash' in receipt and 'bKash' in client.request('/orders')[2], 'bKash missing from receipt or history')
        stored = db("SELECT CONCAT(user_id,':',status,':',currency,':',total) FROM orders WHERE id=" + str(order_id))
        check(stored == f'{user_id}:PENDING:BDT:29.00', 'Client changed order owner/status/currency/total')
        check(db('SELECT stock FROM products WHERE id=' + str(first)) == '10' and db('SELECT stock FROM products WHERE id=' + str(second)) == '4', 'Inventory was not decremented once')
        check('Your cart is waiting for a good find.' in client.request('/cart')[2], 'Successful checkout retained cart')
        check(db('SELECT COUNT(*) FROM order_items WHERE order_id=' + str(order_id)) == '2', 'Order items missing')
        check(db('SELECT COUNT(*) FROM addresses WHERE user_id=' + str(user_id)) == '1', 'Saved shipping address missing')
        status, replay_headers, _ = client.request('/checkout', form)
        check(status == 303 and replay_headers.get('Location') == location and count_orders(user_id) == 1, 'Duplicate submission made another order')
        add(client, first, 1)
        client.request('/checkout', form)
        check('class="cart-count">1</span>' in client.request('/cart')[2] and count_orders(user_id) == 1, 'Replay cleared newly added cart items')
        check(other.request('/order?id=' + str(order_id) + '&userId=' + str(user_id))[0] == 404, 'Another customer accessed receipt')
        check('Your first order starts with a good find.' in other.request('/orders?userId=' + str(user_id))[2], 'Another customer accessed history')
        for path in ['/order', '/order?id=bad', '/order?id=-1', '/orders?page=-1', '/orders?page=bad']:
            check(client.request(path)[0] == 400, 'Invalid order request accepted: ' + path)
        check(client.request('/order?id=999999999')[0] == 404, 'Missing order did not return 404')
        body, stale_price = quote(client)
        check('Original street' in body and '&lt;img' in body, 'Saved address was not prefilled')
        db('UPDATE products SET price=9.50 WHERE id=' + str(first))
        status, _, conflict = client.request('/checkout', stale_price)
        check(status == 409 and 'changed' in conflict and 'Review latest cart' in conflict, 'Changed price was accepted silently')
        check(count_orders(user_id) == 1 and db('SELECT stock FROM products WHERE id=' + str(first)) == '10', 'Price conflict changed inventory/orders')
        body, stale_stock = quote(client)
        check('৳9.50' in body and stale_stock['checkoutToken'] != stale_price['checkoutToken'], 'New price review failed')
        db('UPDATE products SET stock=0 WHERE id=' + str(first))
        status, _, conflict = client.request('/checkout', stale_stock)
        check(status == 409 and 'Stock changed' in conflict and count_orders(user_id) == 1, 'Stock conflict was accepted')
        check(client.request('/checkout')[0] == 303, 'Unavailable cart was not reconciled')
        db('UPDATE products SET stock=10 WHERE id=' + str(first))
        add(client, first, 1)
        _, stale_cart = quote(client)
        csrf = token(client.request('/cart')[2])
        client.request('/cart/update', {'csrfToken': csrf, 'productId': first, 'quantity': 2})
        status, _, conflict = client.request('/checkout', stale_cart)
        check(status == 409 and 'Your cart changed' in conflict and count_orders(user_id) == 1, 'Stale cart review was accepted')
        _, fresh = quote(client)
        fresh['paymentMethod'] = 'NAGAD'
        fresh.pop('saveAddress', None)
        status, headers, _ = client.request('/checkout', fresh)
        check(status == 303 and count_orders(user_id) == 2 and db('SELECT stock FROM products WHERE id=' + str(first)) == '8', 'Reviewed order did not complete')
        check('Nagad' in client.request(headers['Location'].removeprefix('/shopsphere'))[2], 'Nagad missing from receipt')
        check(db('SELECT COUNT(*) FROM addresses WHERE user_id=' + str(user_id)) == '1', 'Unchecked save-address option was ignored')
        db("UPDATE products SET name='Changed product',price=99.00,active=FALSE WHERE id=" + str(first))
        db("UPDATE addresses SET line1='Changed address' WHERE user_id=" + str(user_id))
        receipt = client.request('/order?id=' + str(order_id))[2]
        check('Checkout &lt;script&gt;' in receipt and 'Original street' in receipt and '৳29.00' in receipt and 'Changed product' not in receipt, 'Order snapshots were lost')
        db("UPDATE orders SET status='SHIPPED' WHERE id=" + str(order_id))
        check('Shipped' in client.request('/order?id=' + str(order_id))[2], 'Status tracking did not refresh')
        db("UPDATE orders SET currency='USD' WHERE id=" + str(order_id))
        legacy = client.request('/order?id=' + str(order_id))[2]
        check(all(amount in legacy for amount in ['৳1,037.00', '৳2,074.00', '৳1,464.00', '৳3,538.00']), 'Old receipt amounts did not convert to taka')
        for path in ['/orders', '/account']:
            history = client.request(path)[2]
            check('৳3,538.00' in history and '$29.00' not in history, 'Old order total missing in taka on ' + path)
        check(db("SELECT CONCAT(currency,':',total) FROM orders WHERE id=" + str(order_id)) == 'USD:29.00', 'Viewing history changed the recorded amount')
        history_product = product('History fixture', '1.00', 20)
        for _ in range(9):
            add(client, history_product, 1)
            _, purchase = quote(client)
            purchase.pop('saveAddress', None)
            assert client.request('/checkout', purchase)[0] == 303
        page1 = client.request('/orders')[2]
        page2 = client.request('/orders?page=2')[2]
        check('Cash on Delivery' in page1 and 'Nagad' in page1 and 'bKash' in page2, 'Order history lost payment methods')
        check(count_orders(user_id) == 11 and page1.count('class="order-list-row"') == 10 and 'Page 1 of 2' in page1, 'First history page failed')
        check(page2.count('class="order-list-row"') == 1 and 'Page 2 of 2' in page2, 'Second history page failed')
        check(client.request('/orders?page=999')[0] == 200 and 'Page 2 of 2' in client.request('/orders?page=999')[2], 'History page clamping failed')
        check(db('SELECT stock FROM products WHERE id=' + str(history_product)) == '11', 'Repeated checkout inventory was inconsistent')
        check(client.request('/WEB-INF/views/checkout.jsp')[0] == 404 and client.request('/WEB-INF/views/order-details.jsp')[0] == 404, 'Private order views were exposed')
        print(f'PASS: {checks} checkout/order HTTP checks', flush=True)
        return checks
    finally:
        for email in emails:
            where = "(SELECT id FROM users WHERE email='" + email + "')"
            db('DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id IN ' + where + ')')
            db('DELETE FROM orders WHERE user_id IN ' + where)
            db('DELETE FROM addresses WHERE user_id IN ' + where)
            db("DELETE FROM users WHERE email='" + email + "'")
        for product_id in product_ids:
            db('DELETE FROM products WHERE id=' + str(product_id))
