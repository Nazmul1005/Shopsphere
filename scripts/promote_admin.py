#!/usr/bin/env python3
"""Grant administrator access to an explicitly named, active local development account."""
import argparse
from pathlib import Path
import shutil
import subprocess
import sys

ROOT=Path(__file__).resolve().parents[1]

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('email',help='Email of an existing registered customer in shopsphere_local')
    args=parser.parse_args()
    email=args.email.strip().lower()
    if len(email)>254 or email.count('@')!=1 or any(c.isspace() for c in email):
        parser.error('Enter the email of an existing registered account.')
    mysql=shutil.which('mysql')
    socket=ROOT/'.tools/mysql-local/mysql.sock'
    if not mysql or not socket.exists():
        parser.error('Start python3 scripts/dev.py serve first; the local MySQL instance is required.')
    # A hex literal keeps arbitrary email characters out of SQL syntax.
    literal="CONVERT(0x"+email.encode('utf-8').hex()+" USING utf8mb4)"
    command=[mysql,'--no-defaults','--protocol=SOCKET','--socket='+str(socket),'-u','root','--batch','--skip-column-names','shopsphere_local']
    result=subprocess.run(command,input="SELECT role,active FROM users WHERE email="+literal+";",text=True,capture_output=True,check=True).stdout.strip()
    if not result:
        parser.error('No matching account. Register through the storefront first.')
    role,active=result.split('	')
    if active!='1':parser.error('The account is inactive. This command does not reactivate accounts.')
    if role=='ADMIN':
        print('This account already has administrator access.');return
    statement="UPDATE users SET role='ADMIN' WHERE email="+literal+" AND role='CUSTOMER' AND active=TRUE; SELECT ROW_COUNT();"
    changed=subprocess.run(command,input=statement,text=True,capture_output=True,check=True).stdout.strip()
    if changed!='1':raise RuntimeError('The account changed. Review it and retry.')
    print('Administrator access granted to '+email+'. Sign in and open /shopsphere/admin.')

if __name__=='__main__':
    try:main()
    except (subprocess.CalledProcessError,RuntimeError) as error:
        print('Administrator setup failed: '+str(error),file=sys.stderr);sys.exit(1)
