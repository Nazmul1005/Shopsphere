#!/usr/bin/env python3
"""Isolated local MySQL + Tomcat. Requires Java 25, Maven, and MySQL 8.4 binaries.
check: build, integration-test, smoke-test, stop. serve: same checks, then serve until Ctrl+C.
All data and downloaded tools stay under .tools; no system services are changed.
"""
import argparse
import hashlib
import io
import json
import os
import re
from pathlib import Path
import secrets
import shutil
import signal
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile
import xml.etree.ElementTree as ET

from auth_smoke import run_auth_smoke, check_auth_outage
from checkout_smoke import run_checkout_smoke
from admin_smoke import run_admin_smoke
from cart_smoke import run_cart_smoke, prepare_cart_outage, check_cart_outage

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / '.tools'
MYSQL_HOME_LOCAL = TOOLS / 'mysql-local'
TOMCAT_VERSION = '10.1.63'


def fetch_verified(url, algorithm):
    data = urllib.request.urlopen(url, timeout=60).read()
    checksum = urllib.request.urlopen(url + '.' + algorithm, timeout=30).read().decode().split()[0]
    if hashlib.new(algorithm, data).hexdigest() != checksum:
        raise RuntimeError('Distribution checksum verification failed')
    return data


def wait_for(probe, process, description):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError(description + ' exited; inspect .tools logs')
        if probe():
            return
        time.sleep(0.25)
    raise RuntimeError(description + ' did not become ready; inspect .tools logs')


def require_free_port(port):
    with socket.socket() as sock:
        try:
            sock.bind(('127.0.0.1', port))
        except OSError:
            raise RuntimeError(f'Port {port} is already in use; stop the other process first') from None


def http(path):
    try:
        with urllib.request.urlopen('http://127.0.0.1:8080/shopsphere' + path, timeout=5) as r:
            return r.status, r.read().decode('utf-8')
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode('utf-8')


def smoke_tests():
    status, home = http('/')
    assert status == 200 and 'Explore the collection' in home, 'Welcome page failed'
    status, catalog = http('/products')
    assert status == 200 and catalog.count('class="product-card"') == 6 and '18 products' in catalog, 'Catalog failed'
    status, page2 = http('/products?page=2')
    assert status == 200 and page2.count('class="product-card"') == 6 and 'Page 2 of 3' in page2, 'Pagination failed'
    status, accessories = http('/products?category=3&page=2')
    assert status == 200 and '12 products' in accessories and 'Slim Leather Card Holder' in accessories, 'Accessories failed'
    status, search = http('/products?q=coffee')
    assert status == 200 and search.count('class="product-card"') == 1 and 'Ceramic Coffee Mug' in search, 'Search failed'
    status, category = http('/products?category=2')
    assert status == 200 and category.count('class="product-card"') == 3, 'Category filter failed'
    status, detail = http('/product?id=4')
    assert status == 200 and 'Ceramic Coffee Mug' in detail and '৳2,196.00' in detail and 'BDT' in detail, 'Detail failed'
    assert http('/product?id=99999999')[0] == 404, 'Missing product failed'
    assert http('/product')[0] == 400, 'Missing ID failed'
    assert http('/products?page=-1')[0] == 400, 'Invalid page failed'
    assert http('/products?category=bad')[0] == 400, 'Invalid category failed'
    assert http('/products?q=' + 'x' * 121)[0] == 400, 'Long search failed'
    status, literal = http('/products?q=%25')
    assert status == 200 and 'No matches yet' in literal, 'Literal wildcard search failed'
    status, escaped = http('/products?q=' + urllib.parse.quote('<script>alert(1)</script>'))
    assert status == 200 and '<script>alert(1)</script>' not in escaped and '&lt;script&gt;' in escaped, 'Output escaping failed'
    assert http('/WEB-INF/views/home.jsp')[0] == 404, 'Private JSP was exposed'
    assert http('/assets/css/style.css')[0] == 200, 'CSS failed'
    missing_status, missing_page = http('/unexpected-route')
    assert missing_status == 404 and 'We couldn&rsquo;t find that page.' in missing_page, 'Friendly not-found page failed'
    print('PASS: 16 HTTP checks (catalog, filters, details, validation, escaping, protected views, CSS)', flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['check', 'serve'], default='check', nargs='?')
    args = parser.parse_args()
    def stop_requested(*_):
        raise KeyboardInterrupt
    signal.signal(signal.SIGTERM, stop_requested)
    TOOLS.mkdir(exist_ok=True)
    preferred_mysql_home = os.environ.get('SHOPSPHERE_MYSQL_HOME')
    candidates = []
    if preferred_mysql_home:
        candidates.append(Path(preferred_mysql_home) / 'bin')
    homebrew_mysql = Path('/opt/homebrew/opt/mysql/bin')
    if homebrew_mysql.is_dir():
        candidates.append(homebrew_mysql)
    path_mysqld = shutil.which('mysqld')
    if path_mysqld:
        candidates.append(Path(path_mysqld).resolve().parent)
    mysql_bin = next((directory for directory in candidates if (directory / 'mysqld').is_file() and (directory / 'mysql').is_file()), None)
    mysqld = str(mysql_bin / 'mysqld') if mysql_bin else None
    mysql = str(mysql_bin / 'mysql') if mysql_bin else None
    maven = shutil.which('mvn') or str(TOOLS / 'apache-maven-3.9.11/bin/mvn')
    if not mysqld or not mysql or not Path(maven).is_file():
        raise RuntimeError('Install MySQL 8.4 server/client and Maven, or use the local Maven installation')
    require_free_port(3307)
    require_free_port(8080)
    MYSQL_HOME_LOCAL.mkdir(exist_ok=True)
    data = MYSQL_HOME_LOCAL / 'data'
    socket_path = str(MYSQL_HOME_LOCAL / 'mysql.sock')
    if len(socket_path.encode()) > 100:
        raise RuntimeError('Project path too long for a MySQL socket; move the checkout to a shorter path')
    server_log = MYSQL_HOME_LOCAL / 'server.log'
    candidate_version = subprocess.run([mysqld, '--version'], capture_output=True, text=True, check=True).stdout
    client_version = subprocess.run([mysql, '--version'], capture_output=True, text=True, check=True).stdout
    server_match = re.search(r'Ver (\d+)\.(\d+)\.', candidate_version)
    client_match = re.search(r'Ver (\d+)\.(\d+)\.', client_version)
    if not server_match or not client_match or server_match.groups() != client_match.groups():
        raise RuntimeError('Choose matching MySQL server and client binaries (same major/minor version).')
    if server_log.exists():
        successful_versions = re.findall(r"ready for connections\. Version: '([^']+)'", server_log.read_text(errors='replace'))
        if successful_versions:
            previous_match = re.match(r'(\d+)\.(\d+)\.', successful_versions[-1])
            if previous_match and previous_match.groups() != server_match.groups():
                raise RuntimeError('The existing local database last ran on MySQL ' + successful_versions[-1] + '. Select a compatible matching server/client pair with SHOPSPHERE_MYSQL_HOME; database files were left untouched.')
    if not (data / 'mysql').is_dir():
        with (MYSQL_HOME_LOCAL / 'initialize.log').open('w') as log:
            subprocess.run([mysqld, '--no-defaults', '--initialize-insecure', '--datadir=' + str(data)], stdout=log, stderr=log, check=True)
    creds_path = TOOLS / 'dev-credentials.json'
    if creds_path.exists():
        password = json.loads(creds_path.read_text())['password']
    else:
        password = secrets.token_hex(24)
        descriptor = os.open(creds_path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(descriptor, 'w') as stream:
            json.dump({'password': password}, stream)
    tomcat = TOOLS / ('apache-tomcat-' + TOMCAT_VERSION)
    if not tomcat.is_dir():
        print('Downloading checksum-verified Tomcat ' + TOMCAT_VERSION, flush=True)
        url = f'https://repo.maven.apache.org/maven2/org/apache/tomcat/tomcat/{TOMCAT_VERSION}/tomcat-{TOMCAT_VERSION}.zip'
        distribution = fetch_verified(url, 'sha512')
        with zipfile.ZipFile(io.BytesIO(distribution)) as bundle:
            bundle.extractall(TOOLS)
        for script in (tomcat / 'bin').glob('*.sh'):
            script.chmod(0o755)
    processes = []
    logs = []
    try:
        log = server_log.open('a'); logs.append(log)
        db = subprocess.Popen([mysqld, '--no-defaults', '--datadir=' + str(data), '--socket=' + socket_path,
            '--port=3307', '--bind-address=127.0.0.1', '--mysqlx=OFF', '--pid-file=' + str(MYSQL_HOME_LOCAL / 'mysql.pid')], stdout=log, stderr=log)
        processes.append(db)
        def sql(text, database=None, check=True):
            command = [mysql, '--no-defaults', '--protocol=SOCKET', '--socket=' + socket_path, '-u', 'root', '--batch', '--skip-column-names']
            if database:
                command.append(database)
            return subprocess.run(command, input=text, text=True, capture_output=True, check=check)
        wait_for(lambda: sql('SELECT 1', check=False).returncode == 0, db, 'MySQL')
        # Password is generated hex; no user-controlled SQL identifiers are interpolated.
        sql("CREATE USER IF NOT EXISTS 'shopsphere_local'@'127.0.0.1' IDENTIFIED BY '" + password + "';")
        for name in ['shopsphere_local', 'shopsphere_test']:
            sql(f'CREATE DATABASE IF NOT EXISTS {name} CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;')
            sql(f"GRANT SELECT, INSERT, UPDATE, DELETE ON {name}.* TO 'shopsphere_local'@'127.0.0.1';")
            tables = set(sql('SHOW TABLES', name).stdout.splitlines())
            core = {'users', 'categories', 'products', 'addresses', 'orders', 'order_items'}
            if not tables:
                sql((ROOT / 'database/schema.sql').read_text(), name)
                sql((ROOT / 'database/seed.sql').read_text(), name)
            elif not core <= tables <= core | {'product_reviews', 'coupons'}:
                raise RuntimeError(f'{name} has a partial or unexpected schema; inspect it before continuing')
            columns = int(sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='orders' AND column_name='checkout_token'", name).stdout.strip())
            if columns == 0:
                sql((ROOT / 'database/migrations/002_checkout_token.sql').read_text(), name)
            indexes = int(sql("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='orders' AND index_name='uq_orders_checkout'", name).stdout.strip())
            if indexes != 2:
                raise RuntimeError(f'{name} has an incomplete checkout migration; inspect it before continuing')
            for table,migration in [('products','003_product_version.sql'),('categories','004_category_version.sql')]:
                version_columns=int(sql(f"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='{table}' AND column_name='version'",name).stdout.strip())
                if version_columns==0:
                    sql((ROOT/'database/migrations'/migration).read_text(),name)
            photos = sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='products' AND column_name='photo_key'", name)
            if int(photos.stdout.strip()) == 0:
                sql((ROOT / 'database/migrations/005_product_photos.sql').read_text(), name)
            payment = sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='orders' AND column_name='payment_method'", name)
            if int(payment.stdout.strip()) == 0:
                sql((ROOT / 'database/migrations/006_payment_method.sql').read_text(), name)
            if tables and 'product_reviews' not in tables:
                sql((ROOT / 'database/migrations/007_product_reviews.sql').read_text(), name)
            if tables and 'coupons' not in tables:
                sql((ROOT / 'database/migrations/008_coupons.sql').read_text(), name)
            if tables:
                sql((ROOT / 'database/migrations/009_sample_accessories.sql').read_text(), name)
                currency = sql("SELECT column_default FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='orders' AND column_name='currency'", name).stdout.strip()
                if currency == 'USD':
                    sql((ROOT / 'database/migrations/010_taka.sql').read_text(), name)
        env = os.environ.copy()
        env['SHOPSPHERE_DB_USER'] = 'shopsphere_local'
        env['SHOPSPHERE_DB_PASSWORD'] = password
        suffix = '?connectionTimeZone=UTC&connectTimeout=5000&socketTimeout=10000'
        env['SHOPSPHERE_DB_URL'] = 'jdbc:mysql://127.0.0.1:3307/shopsphere_test' + suffix
        env['SHOPSPHERE_TEST_DB'] = '1'
        print('Running Java and real-MySQL integration tests', flush=True)
        subprocess.run([maven, '-B', '-ntp', 'clean', 'verify'], cwd=ROOT, env=env, check=True)
        env.pop('SHOPSPHERE_TEST_DB', None)
        env['SHOPSPHERE_SECURE_COOKIES'] = 'false'
        # HTTP verification uses the dedicated test database and a separate Tomcat base.
        # Real development sessions and product data are never used by smoke tests.
        def start_tomcat(name, database):
            app_env = env.copy()
            app_env['SHOPSPHERE_DB_URL'] = 'jdbc:mysql://127.0.0.1:3307/' + database + suffix
            base = TOOLS / name
            for folder in ['conf', 'logs', 'temp', 'webapps', 'work']:
                (base / folder).mkdir(parents=True, exist_ok=True)
            shutil.copytree(tomcat / 'conf', base / 'conf', dirs_exist_ok=True)
            server = base / 'conf/server.xml'
            tree=ET.parse(server)
            tree.getroot().set('port','-1')
            for connector in tree.findall('.//Connector'):
                if connector.get('port')=='8080':
                    for key,value in {'address':'127.0.0.1','maxParameterCount':'100','maxPostSize':'65536','maxSwallowSize':'65536'}.items():
                        connector.set(key,value)
            tree.write(server,encoding='utf-8',xml_declaration=True)
            shutil.copyfile(ROOT / 'target/shopsphere.war', base / 'webapps/shopsphere.war')
            app_env['CATALINA_HOME'] = str(tomcat)
            app_env['CATALINA_BASE'] = str(base)
            log = (base / 'logs/console.log').open('a'); logs.append(log)
            process = subprocess.Popen([str(tomcat / 'bin/catalina.sh'), 'run'], env=app_env, stdout=log, stderr=log)
            processes.append(process)
            def ready():
                try:
                    return http('/')[0] == 200
                except (OSError, urllib.error.URLError):
                    return False
            wait_for(ready, process, 'Tomcat')
            return process

        app = start_tomcat('tomcat-check', 'shopsphere_test')
        smoke_tests()
        run_auth_smoke(sql)
        run_cart_smoke(sql)
        run_checkout_smoke(sql)
        run_admin_smoke(sql)
        if args.mode == 'serve':
            app.terminate(); app.wait(timeout=20)
            app = start_tomcat('tomcat-local', 'shopsphere_local')
            if http('/products')[0] != 200:
                raise RuntimeError('Development catalog did not become available')
            print('ShopSphere is running at http://localhost:8080/shopsphere/ — Ctrl+C to stop.', flush=True)
            while True:
                if app.poll() is not None or db.poll() is not None:
                    raise RuntimeError('A local server stopped; inspect .tools logs')
                time.sleep(1)
        else:
            cart_client = prepare_cart_outage()
            db.terminate(); db.wait(timeout=20)
            status, body = http('/products')
            assert status == 503 and 'Catalog temporarily unavailable' in body and 'SQLException' not in body, 'Database outage handling failed'
            print('PASS: database outage returns a friendly 503', flush=True)
            check_auth_outage()
            check_cart_outage(cart_client)
    finally:
        for process in reversed(processes):
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    process.kill(); process.wait()
        for stream in logs:
            stream.close()


if __name__ == '__main__':
    try:
        main()
    except KeyboardInterrupt:
        print('Local services stopped.')
    except Exception as error:
        print('Local setup failed: ' + str(error), file=sys.stderr)
        sys.exit(1)
