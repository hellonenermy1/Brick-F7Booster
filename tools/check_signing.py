"""Generate a one-use rehearsal key outside the checkout. No operator secrets."""
from pathlib import Path
import hashlib
import os
import secrets
import subprocess
import tempfile
from sign_private import sign

with tempfile.TemporaryDirectory() as folder:
    key=Path(folder)/'test.p12'
    os.environ['F7_STORE_PASSWORD']=os.environ['F7_KEY_PASSWORD']=secrets.token_hex(24)
    args=['-keystore',str(key),'-alias','fixture','-storepass:env','F7_STORE_PASSWORD']
    subprocess.run(['keytool','-genkeypair','-storetype','PKCS12','-keyalg','RSA','-keysize','2048',
        '-validity','2','-dname','CN=Ephemeral CI Fixture',*args],check=True)
    der=subprocess.check_output(['keytool','-exportcert',*args])
    cert=hashlib.sha256(der).hexdigest()
    unsigned=Path('app/build/outputs/apk/release/app-release-unsigned.apk')
    out=Path(folder)/'test.apk'
    params=(unsigned,out,key,'fixture')
    try:
        sign(*params,'0'*64)
    except ValueError as e:
        if str(e)!='signing certificate mismatch':raise
    else:
        raise AssertionError('wrong pin accepted')
    assert not out.exists()
    sign(*params,cert)
    assert out.exists()
print('PASS disposable signer continuity and mismatch refusal. No release key used.')
