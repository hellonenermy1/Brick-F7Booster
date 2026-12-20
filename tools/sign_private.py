"""Offline signing for the read-only release variant. Do not commit key material."""
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile


def require(condition,message):
    if not condition:
        raise ValueError(message)


def sign(source,destination,keystore,alias,pin):
    build=Path(os.environ['ANDROID_HOME'])/'build-tools'/'35.0.0'
    def run(name,*args):
        return subprocess.run([str(build/name),*map(str,args)],check=True,capture_output=True,text=True).stdout
    require(re.fullmatch('[0-9a-f]{64}',pin),'certificate SHA-256 must be 64 lowercase hex digits')
    require(not destination.exists() and keystore.is_file(),'output exists or missing key')
    require(os.environ.get('F7_STORE_PASSWORD') and os.environ.get('F7_KEY_PASSWORD'),'missing local passwords')
    with zipfile.ZipFile(source) as archive:
        require(archive.testzip() is None and len(set(archive.namelist()))==len(archive.namelist()),'APK inventory')
        require(not any(name.startswith('lib/') for name in archive.namelist()),'unexpected native library')
    manifest=run('aapt','dump','badging',source)
    require("package: name='com.brick.f7booster.diagnostics' versionCode='10013' versionName='1.0-phaseE1'" in manifest
            and 'application-debuggable' not in manifest,'wrong release variant')
    run('zipalign','-c','4',source)
    with tempfile.TemporaryDirectory(dir=destination.parent) as folder:
        apk=Path(folder)/'signed.apk'
        run('apksigner','sign','--ks',keystore,'--ks-key-alias',alias,'--ks-pass','env:F7_STORE_PASSWORD',
            '--key-pass','env:F7_KEY_PASSWORD','--v2-signing-enabled','true','--out',apk,source)
        report=run('apksigner','verify','--verbose','--print-certs',apk)
        require(re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]+)$',report,re.M)==[pin],
                'signing certificate mismatch')
        require('Verified using v2 scheme (APK Signature Scheme v2): true' in report,'v2 required')
        run('zipalign','-c','4',apk)
        digest=hashlib.sha256(apk.read_bytes()).hexdigest()
        os.link(apk,destination)
        print('Verified signer',pin,'APK SHA-256',digest)


if __name__=='__main__':
    sign(Path(sys.argv[1]),Path(sys.argv[2]),Path(sys.argv[3]),sys.argv[4],sys.argv[5])
