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
        require({n for n in archive.namelist() if n.startswith('lib/')}=={f'lib/{abi}/{lib}.so' for lib in ('libconscrypt_jni','libspake2') for abi in ('arm64-v8a','x86_64')},'unexpected native library')
    manifest=run('aapt','dump','badging',source)
    require("package: name='com.brick.f7booster.paircheck' versionCode='10017' versionName='1.0-phaseF4'" in manifest
            and 'application-debuggable' not in manifest,'wrong release variant')
    run('zipalign','-c','4',source)
    with tempfile.TemporaryDirectory(dir=destination.parent) as folder:
        apk=Path(folder)/'signed.apk'
        run('apksigner','sign','--ks',keystore,'--ks-key-alias',alias,'--ks-pass','env:F7_STORE_PASSWORD',
            '--key-pass','env:F7_KEY_PASSWORD','--min-sdk-version','24','--v2-signing-enabled','true',
            '--v3-signing-enabled','true','--out',apk,source)
        report=run('apksigner','verify','--verbose','--print-certs',apk)
        require(re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]+)$',report,re.M)==[pin],
                'signing certificate mismatch')
        # The default verification range begins at the actual manifest minSdk
        # (33), where verification can skip the older v2 block. Exercise that
        # block separately. This does not change the APK install requirements.
        legacy=run('apksigner','verify','--min-sdk-version','24','--max-sdk-version','27',
                   '--verbose','--print-certs',apk)
        require(re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([a-f0-9]+)$',legacy,re.M)==[pin],
                'legacy certificate mismatch')
        for version,result in [(2,legacy),(3,report)]:
            expected=f'Verified using v{version} scheme (APK Signature Scheme v{version}): true'
            require(expected in result,'signature check failed: '+result[:500])
            print(expected)
        require("sdkVersion:'33'" in run('aapt','dump','badging',apk),'unexpected minimum SDK')
        run('zipalign','-c','4',apk)
        digest=hashlib.sha256(apk.read_bytes()).hexdigest()
        os.link(apk,destination)
        print('Verified signer',pin,'APK SHA-256',digest)


if __name__=='__main__':
    sign(Path(sys.argv[1]),Path(sys.argv[2]),Path(sys.argv[3]),sys.argv[4],sys.argv[5])
