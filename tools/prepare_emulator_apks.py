"""Use the exact verified build APKs; emulator jobs never rebuild dependencies."""
import hashlib
import os
import pathlib
import shutil

root = pathlib.Path(__file__).resolve().parents[1]
build = root / 'prebuilt/dist'
assert (build / 'SOURCE_COMMIT.txt').read_text().strip() == os.environ['GITHUB_SHA']
for line in (build / 'SHA256SUMS').read_text().splitlines():
    expected, name = line.split(maxsplit=1)
    assert hashlib.sha256((build / pathlib.Path(name).name).read_bytes()).hexdigest() == expected
for source, destination in [
    ('Brick-F7Booster-PhaseA-Diagnostics.apk', 'app/build/outputs/apk/debug/app-debug.apk'),
    ('PhaseA5-AndroidTest.apk', 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'),
]:
    path = root / destination
    path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(build / source, path)
print('PASS: app and test APK bytes/source verified and reused without a Gradle rebuild')
