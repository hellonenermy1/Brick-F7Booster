"""Use the ephemeral Android debug key only as an offline signing rehearsal."""
from pathlib import Path
import re
import tempfile
from sign_private import sign

cert=re.search('certificate SHA-256 digest: ([0-9a-f]{64})',Path('dist/APK_SIGNATURE.txt').read_text())[1]
with tempfile.TemporaryDirectory() as folder:
    unsigned=Path('app/build/outputs/apk/release/app-release-unsigned.apk')
    out=Path(folder)/'test.apk'
    args=(unsigned,out,Path.home()/'.android/debug.keystore','androiddebugkey')
    try:
        sign(*args,'0'*64)
    except ValueError as e:
        if str(e)!='signing certificate mismatch':raise
    else:
        raise AssertionError('wrong pin accepted')
    assert not out.exists()
    sign(*args,cert)
    assert out.exists()
print('PASS disposable signer continuity and mismatch refusal. No release key used.')
