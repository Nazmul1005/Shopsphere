"""Administrator CRUD and fulfillment flows in the dedicated test database."""
from html.parser import HTMLParser
import secrets
import urllib.parse
from auth_smoke import Client, token
from checkout_smoke import review_token


class Inputs(HTMLParser):
    def __init__(self):
        super().__init__()
        self.values = {}
    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == 'input' and attrs.get('name'):
            self.values[attrs['name']] = attrs.get('value', '')


def run_admin_smoke(sql):
    checks = 0
    marker = 'admin-http-' + secrets.token_hex(6)
    emails = []
    category_ids = []
    password = 'Admin fixture password ' + secrets.token_hex(8)

    def db(statement):
        return sql(statement, 'shopsphere_test').stdout.strip()

    def check(condition, message):
        nonlocal checks
        assert condition, message
        checks += 1

    def customer(name):
        client = Client()
        email = marker + '-' + str(len(emails)) + '@example.test'
        emails.append(email)
        csrf = token(client.request('/register')[2])
        assert client.request('/register', {'csrfToken': csrf, 'name': name, 'email': email, 'password': password, 'confirmPassword': password})[0] == 303
        csrf = token(client.request('/login')[2])
        assert client.request('/login', {'csrfToken': csrf, 'email': email, 'password': password})[0] == 303
        user_id = int(db("SELECT id FROM users WHERE email='" + email + "'"))
        return client, user_id, email

    admin = None
    def form(path):
        status, _, body = admin.request('/admin' + path)
        assert status == 200, 'Management form failed: ' + path
        parser = Inputs()
        parser.feed(body)
        return parser.values, body

    def action(path, fields, expected=303):
        csrf = token(admin.request('/admin')[2])
        status, headers, body = admin.request('/admin' + path, {'csrfToken': csrf, **fields})
        assert status == expected, f'Admin action {path} returned {status}, expected {expected}: ' + body[:120]
        return headers, body

    def version(product_id):
        return int(db('SELECT version FROM products WHERE id=' + str(product_id)))

    def stock(product_id):
        return int(db('SELECT stock FROM products WHERE id=' + str(product_id)))

    def buy(client, product_id, quantity, coupon=False):
        csrf = token(client.request('/product?id=' + str(product_id))[2])
        assert client.request('/cart/add', {'csrfToken': csrf, 'productId': product_id, 'quantity': quantity})[0] == 303
        status, _, body = client.request('/checkout')
        assert status == 200
        shipping = {'recipient': 'Test buyer', 'phone': '1234567890', 'line1': 'Test street', 'line2': '', 'city': 'City', 'region': '', 'postalCode': '1000', 'countryCode': 'US'}
        order = {'csrfToken': token(body), 'checkoutToken': review_token(body), 'paymentMethod': 'BKASH', **shipping}
        if coupon:
            apply = dict(order, couponCode=marker, couponAction='apply')
            check(client.request('/checkout', dict(apply, couponCode=marker + 'x'))[0] == 400, 'Unknown coupon accepted')
            status, _, preview = client.request('/checkout', apply)
            check(status == 200 and 'id="checkout-total">৳11.25' in preview and 'Test street' in preview, 'Discount preview failed')
            check(client.request('/checkout', order)[0] == 409, 'Stale checkout accepted')
            order.update(appliedCoupon=marker.upper(), discount='12.50', total='0.00')
            status, _, removed = client.request('/checkout', dict(order, couponAction='remove'))
            check(status == 200 and 'id="checkout-total">৳12.50' in removed, 'Coupon removal failed')
            assert client.request('/checkout', apply)[0] == 200
            action('/coupons/active', {'code': marker, 'active': '0'})
            check(client.request('/checkout', order)[0] == 400 and stock(product_id) == 8, 'Disabled coupon accepted')
            action('/coupons/active', {'code': marker, 'active': '1'})
        status, headers, _ = client.request('/checkout', order)
        assert status == 303
        return int(headers['Location'].split('id=')[1].split('&')[0])

    try:
        admin, admin_id, admin_email = customer('Admin fixture')
        buyer, buyer_id, buyer_email = customer('Buyer <script>alert(1)</script>')
        guest = Client()
        paths = ['/admin', '/admin/coupons', '/admin/products', '/admin/inventory', '/admin/categories', '/admin/customers', '/admin/orders', '/admin/product/new', '/admin/category/new']
        for path in paths:
            check(guest.request(path)[0] == 303, 'Guest entered management: ' + path)
            check(buyer.request(path)[0] == 403, 'Customer entered management: ' + path)
        csrf = token(admin.request('/account')[2])
        check(admin.request('/admin/category/create', {'csrfToken': csrf, 'name': 'Forbidden', 'slug': 'forbidden', 'role': 'ADMIN'})[0] == 403, 'Customer forged administrator role')
        db("UPDATE users SET role='ADMIN' WHERE id=" + str(admin_id))
        for path in paths:
            check(admin.request(path)[0] == 200, 'Admin management page failed: ' + path)
        check('Delivered order value (BDT)' in admin.request('/admin')[2], 'Dashboard metric missing')
        inputs, _ = form('/category/new')
        check(admin.request('/admin/category/create', {'name': 'Missing CSRF', 'slug': marker})[0] == 403, 'Admin write accepted missing CSRF')
        _, invalid = action('/category/create', {'name': 'Category <script>alert(1)</script>', 'slug': 'bad slug'}, 400)
        check('Category &lt;script&gt;' in invalid and '<script>alert(1)</script>' not in invalid, 'Category validation did not preserve escaped input')
        headers, _ = action('/category/create', {'name': marker, 'slug': marker})
        category = int(db("SELECT id FROM categories WHERE slug='" + marker + "'"));category_ids.append(category)
        check(headers.get('Location') == '/shopsphere/admin/categories', 'Category create redirect failed')
        check('Category created.' in admin.request('/admin/categories')[2] and 'Category created.' not in admin.request('/admin/categories')[2], 'Management flash did not clear')
        edit, _ = form('/category/edit?id=' + str(category))
        action('/category/update', {'id': category, 'version': edit['version'], 'name': marker + ' updated', 'slug': marker + '-updated'})
        _, stale = action('/category/update', {'id': category, 'version': edit['version'], 'name': 'Stale', 'slug': marker + '-stale'}, 409)
        check('Reload current category' in stale and db('SELECT version FROM categories WHERE id=' + str(category)) == '1', 'Category stale edit was accepted')
        action('/category/create', {'name': marker + ' updated', 'slug': marker + '-duplicate'}, 409)
        check(db("SELECT COUNT(*) FROM categories WHERE slug='" + marker + "-duplicate'") == '0', 'Duplicate category inserted')
        product_fields = {'categoryId': category, 'name': 'Managed <img src=x onerror=alert(1)>', 'description': 'Description </textarea><script>alert(1)</script>', 'price': '4.50', 'initialStock': '5', 'active': '1'}
        _, invalid = action('/product/create', dict(product_fields, price='1.001'), 400)
        check('&lt;img' in invalid and '&lt;/textarea&gt;' in invalid and '<script>alert(1)</script>' not in invalid, 'Product validation output escaping failed')
        action('/product/create', product_fields)
        product_id = int(db('SELECT MAX(id) FROM products WHERE category_id=' + str(category)))
        check(stock(product_id) == 5 and version(product_id) == 0, 'Product was not created correctly')
        public = buyer.request('/product?id=' + str(product_id))[2]
        check('Managed &lt;img' in public and '<img src=x' not in public, 'Public product output escaping failed')
        action('/category/delete', {'id': category, 'version': 1}, 409)
        check(db('SELECT COUNT(*) FROM categories WHERE id=' + str(category)) == '1', 'Referenced category was deleted')
        edit, _ = form('/product/edit?id=' + str(product_id))
        metadata = {'id': product_id, 'version': edit['version'], 'categoryId': category, 'name': 'Renamed & product', 'description': 'Updated description', 'price': '6.25', 'initialStock': '9999', 'active': '1'}
        action('/product/update', metadata)
        check(stock(product_id) == 5 and version(product_id) == 1, 'Metadata update overwrote stock')
        _, stale = action('/product/update', metadata, 409)
        check('Reload current product' in stale, 'Stale product edit was accepted')
        action('/inventory/adjust', {'id': product_id, 'version': 1, 'delta': 3})
        check(stock(product_id) == 8 and version(product_id) == 2, 'Inventory adjustment failed')
        action('/inventory/adjust', {'id': product_id, 'version': 1, 'delta': 3}, 409)
        check(stock(product_id) == 8, 'Repeated stock adjustment applied twice')
        action('/inventory/adjust', {'id': product_id, 'version': 2, 'delta': -9}, 409)
        action('/inventory/adjust', {'id': product_id, 'version': 2, 'delta': 0}, 400)
        action('/inventory/adjust', {'id': product_id, 'version': 2, 'delta': 'bad'}, 400)
        check(stock(product_id) == 8, 'Invalid adjustment changed stock')
        action('/product/archive', {'id': product_id, 'version': 2})
        check(buyer.request('/product?id=' + str(product_id))[0] == 404, 'Archived product remained public')
        check('Archived' in admin.request('/admin/products?visibility=archived&q=Renamed')[2], 'Archived products cannot be managed')
        edit, _ = form('/product/edit?id=' + str(product_id))
        metadata['version'] = edit['version'];action('/product/update', metadata)
        check(buyer.request('/product?id=' + str(product_id))[0] == 200, 'Product reactivation failed')
        action('/customer/active', {'id': buyer_id, 'expectedActive': 1, 'active': 0})
        check(buyer.request('/account')[0] == 303, 'Deactivated customer retained access')
        csrf = token(buyer.request('/login')[2])
        check(buyer.request('/login', {'csrfToken': csrf, 'email': buyer_email, 'password': password})[0] == 401, 'Inactive customer signed in')
        action('/customer/active', {'id': buyer_id, 'expectedActive': 0, 'active': 1, 'role': 'ADMIN'})
        check(db('SELECT role FROM users WHERE id=' + str(buyer_id)) == 'CUSTOMER', 'Customer action changed role')
        csrf = token(buyer.request('/login')[2])
        check(buyer.request('/login', {'csrfToken': csrf, 'email': buyer_email, 'password': password})[0] == 303, 'Customer reactivation failed')
        action('/customer/active', {'id': admin_id, 'expectedActive': 1, 'active': 0}, 403)
        check(db('SELECT active FROM users WHERE id=' + str(admin_id)) == '1', 'Administrator disabled itself')
        customer_body = admin.request('/admin/customers?q=' + urllib.parse.quote(buyer_email))[2]
        check('Buyer &lt;script&gt;' in customer_body and '<script>alert(1)</script>' not in customer_body and '$2a$12$' not in customer_body, 'Customer management leaked unsafe data')
        check('No customers match' in admin.request('/admin/customers?q=' + urllib.parse.quote("' OR 1=1 --"))[2], 'Customer search did not bind SQL')
        before_sale = version(product_id)
        action('/coupons/create', {'code': marker, 'percent': 101}, 400)
        action('/coupons/create', {'code': marker, 'percent': 10})
        action('/coupons/create', {'code': marker.upper(), 'percent': 50}, 409)
        check(marker.upper() in admin.request('/admin/coupons')[2], 'Coupon list missing code')
        delivered_order = buy(buyer, product_id, 2, coupon=True)
        action('/coupons/active', {'code': marker, 'active': '0'})
        receipt = buyer.request('/order?id=' + str(delivered_order))[2]
        check(marker.upper() in receipt and '৳1.25' in receipt and '৳11.25' in receipt, 'Receipt lost discount')
        check(stock(product_id) == 6, 'Checkout did not update managed inventory')
        action('/inventory/adjust', {'id': product_id, 'version': before_sale, 'delta': 100}, 409)
        check(stock(product_id) == 6, 'Stale inventory form overwrote a sale')
        status, _, details = admin.request('/admin/order?id=' + str(delivered_order))
        check(marker.upper() in details and '৳11.25' in details, 'Admin order missing coupon')
        check(status == 200 and 'bKash' in details, 'Admin order detail missing payment method')
        check('bKash' in admin.request('/admin/orders')[2], 'Admin order list missing payment method')
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'PENDING', 'status': 'SHIPPED'}, 409)
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'PENDING', 'status': 'PROCESSING'})
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'PENDING', 'status': 'CANCELLED'}, 409)
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'PROCESSING', 'status': 'SHIPPED'})
        check('Shipped' in buyer.request('/order?id=' + str(delivered_order))[2], 'Customer did not see order status')
        detail = '/product?id=' + str(product_id)
        review = {'rating': '4', 'body': 'Good <script>review</script>', 'csrfToken': token(buyer.request(detail)[2])}
        check(buyer.request(detail, review)[0] == 403, 'Shipped purchase allowed a review before delivery')
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'SHIPPED', 'status': 'DELIVERED'})
        check(detail + '#reviews' in buyer.request('/order?id=' + str(delivered_order))[2], 'Delivered receipt lacks review link')
        check('Write a review' in buyer.request(detail)[2], 'Missing buyer review form')
        check(buyer.request('/product?id=1', review)[0] == 403, 'Delivery allowed a review of a different product')
        check(buyer.request(detail, dict(review, csrfToken=''))[0] == 403, 'Review accepted without CSRF')
        for invalid in [dict(rating='6'), dict(rating='bad'), dict(body='   '), dict(body='x' * 1001)]:
            check(buyer.request(detail, {**review, **invalid})[0] == 400, 'Invalid review accepted')
        guest_token = token(guest.request('/login')[2])
        check(guest.request(detail, dict(review, csrfToken=guest_token))[1].get('Location') == '/shopsphere/login', 'Guest submitted a review')
        check(buyer.request(detail, review)[1].get('Location') == '/shopsphere' + detail + '#reviews', 'Review did not redirect to product')
        public = guest.request(detail)[2]
        check('Good &lt;script&gt;review&lt;/script&gt;' in public and '4 out of 5 stars' in public and '★★★★☆' in public and buyer_email not in public and 'Write a review' not in public, 'Guest review display failed')
        check(buyer.request(detail, dict(review, rating='5', body='Updated review'))[0] == 303, 'Review edit failed')
        public = guest.request(detail)[2]
        check('Updated review' in public and '5 out of 5 stars' in public and '1 review<' in public and 'Good &lt;' not in public, 'Editing duplicated review or left stale rating')
        check('Updated review' not in guest.request('/product?id=1')[2], 'Review appeared on another product')
        action('/order/status', {'id': delivered_order, 'expectedStatus': 'DELIVERED', 'status': 'CANCELLED'}, 409)
        check(stock(product_id) == 6 and '৳11.25' in admin.request('/admin')[2], 'Delivered status or dashboard value failed')
        db("UPDATE orders SET currency='USD' WHERE id=" + str(delivered_order))
        dashboard = admin.request('/admin')[2]
        check('৳1,372.50' in dashboard.split('Delivered order value (BDT)')[1].split('</strong>')[0], 'Dashboard omitted converted orders')
        check('৳1,372.50' in admin.request('/admin/orders')[2], 'Admin history did not convert USD')
        for client, path in [(admin, '/admin/order'), (buyer, '/order')]:
            details = client.request(path + '?id=' + str(delivered_order))[2]
            check(all(amount in details for amount in ['৳762.50', '৳1,525.00', '৳152.50', '৳1,372.50']), 'Old coupon order did not convert in ' + path)
        cancelled_order = buy(buyer, product_id, 1)
        check(stock(product_id) == 5, 'Second checkout failed')
        action('/product/archive', {'id': product_id, 'version': version(product_id)})
        check(buyer.request(detail, review)[0] == 404, 'Archived product accepted review')
        check(detail + '#reviews' not in buyer.request('/order?id=' + str(delivered_order))[2], 'Archived product linked on receipt')
        action('/order/status', {'id': cancelled_order, 'expectedStatus': 'PENDING', 'status': 'CANCELLED'})
        cancelled_version = version(product_id)
        check(stock(product_id) == 6, 'Cancellation did not restore archived stock')
        action('/order/status', {'id': cancelled_order, 'expectedStatus': 'PENDING', 'status': 'CANCELLED'})
        check(stock(product_id) == 6 and version(product_id) == cancelled_version, 'Cancellation restored inventory twice')
        receipt = buyer.request('/order?id=' + str(cancelled_order))[2]
        check('Cancelled' in receipt and 'Renamed &amp; product' in receipt, 'Cancellation damaged receipt snapshots')
        terminal = admin.request('/admin/order?id=' + str(cancelled_order))[2]
        check('final status' in terminal, 'Terminal order still offered transitions')
        filtered = admin.request('/admin/orders?status=CANCELLED&q=' + urllib.parse.quote(buyer_email))[2]
        check('#' + str(cancelled_order) in filtered and '#' + str(delivered_order) not in filtered, 'Order status filter failed')
        check(buyer.request('/admin/order?id=' + str(delivered_order))[0] == 403, 'Customer entered administrator order detail')
        customer_orders = admin.request('/admin/orders?customer=' + str(buyer_id) + '&status=DELIVERED')[2]
        check('#' + str(delivered_order) in customer_orders and '#' + str(cancelled_order) not in customer_orders, 'Customer orders ignored status')
        check('#' + str(delivered_order) not in admin.request('/admin/orders?customer=' + str(admin_id))[2], 'Customer order filter included another account')
        for index in range(16):
            action('/product/create', {'categoryId': category, 'name': marker + ' item ' + str(index), 'description': 'Pagination fixture', 'price': '1.00', 'initialStock': '0', 'active': '1'})
        prefix = '/admin/products?q=' + urllib.parse.quote(marker + ' item')
        page1 = admin.request(prefix)[2];page2 = admin.request(prefix + '&page=2')[2]
        check(page1.count('<tr>') == 16 and 'Page 1 of 2' in page1, 'Admin first product page failed')
        check(page2.count('<tr>') == 2 and 'Page 2 of 2' in page2, 'Admin second product page failed')
        check('No products match' in admin.request('/admin/products?q=%25')[2], 'Admin wildcard search was not literal')
        action('/category/create', {'name': marker + ' empty', 'slug': marker + '-empty'})
        empty_category = int(db("SELECT id FROM categories WHERE slug='" + marker + "-empty'"));category_ids.append(empty_category)
        action('/category/delete', {'id': empty_category, 'version': 0})
        check(db('SELECT COUNT(*) FROM categories WHERE id=' + str(empty_category)) == '0', 'Empty category delete failed')
        for path, expected in [('/admin/unknown', 404), ('/admin/product/edit?id=999999999', 404), ('/admin/category/edit?id=bad', 400), ('/admin/orders?status=INVALID', 400), ('/admin/products?visibility=bad', 400), ('/admin/products?page=0', 400)]:
            check(admin.request(path)[0] == expected, 'Invalid management request failed: ' + path)
        for path in ['/admin/product/create', '/admin/category/delete', '/admin/inventory/adjust', '/admin/customer/active', '/admin/order/status']:
            status, headers, _ = admin.request(path)
            check(status == 405 and headers.get('Allow') == 'POST', 'GET allowed a management mutation')
        check(admin.request('/WEB-INF/views/admin/products.jsp')[0] == 404, 'Private administrator view exposed')
        db("UPDATE users SET role='CUSTOMER' WHERE id=" + str(admin_id))
        check(admin.request('/admin')[0] == 403, 'Revoked administrator retained access')
        csrf = token(admin.request('/account')[2])
        check(admin.request('/admin/inventory/adjust', {'csrfToken': csrf, 'id': product_id, 'version': version(product_id), 'delta': 1})[0] == 403, 'Revoked administrator changed inventory')
        print(f'PASS: {checks} administrator HTTP checks', flush=True)
        return checks
    finally:
        db("DELETE FROM coupons WHERE code='" + marker.upper() + "'")
        for email in emails:
            where = "(SELECT id FROM users WHERE email='" + email + "')"
            db('DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id IN ' + where + ')')
            db('DELETE FROM orders WHERE user_id IN ' + where)
            db('DELETE FROM addresses WHERE user_id IN ' + where)
        for category in category_ids:
            db('DELETE FROM products WHERE category_id=' + str(category))
            db('DELETE FROM categories WHERE id=' + str(category))
        for email in emails:
            db("DELETE FROM users WHERE email='" + email + "'")
