"""Negative tests for the merged-manifest gate; no Android SDK needed."""
import pathlib
import subprocess
import sys
import tempfile
import unittest

BASE = '''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.brick.f7booster.cadencegpu">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />
<application android:allowBackup="false">
        <service android:foregroundServiceType="shortService" android:name="com.brick.f7booster.FrameCheck" android:exported="false" />
        <service android:foregroundServiceType="shortService" android:name="com.brick.f7booster.PairReply" android:exported="false" />
<activity android:hardwareAccelerated="false" android:name="com.brick.f7booster.MainActivity" android:exported="true"/>
</application></manifest>'''


class ManifestGate(unittest.TestCase):
    def accepted(self, xml):
        with tempfile.TemporaryDirectory() as directory:
            target = pathlib.Path(directory) / 'AndroidManifest.xml'
            target.write_text(xml)
            result = subprocess.run([sys.executable, str(pathlib.Path(__file__).with_name('verify_manifest.py')), str(target)], capture_output=True, timeout=5)
            return result.returncode == 0

    def test_minimal_read_only_manifest(self):
        self.assertTrue(self.accepted(BASE))

    def test_extra_permissions_are_rejected(self):
        for tag in ('uses-permission', 'uses-permission-sdk-23'):
            with self.subTest(tag=tag):
                self.assertFalse(self.accepted(BASE.replace('<application', f'<{tag} android:name="android.permission.CAMERA"/><application')))

    def test_extra_components_are_rejected(self):
        self.assertFalse(self.accepted(BASE.replace("shortService","dataSync")))
        self.assertFalse(self.accepted(BASE.replace('exported="false"','exported="true"')))
        for tag in ('service', 'receiver', 'activity', 'provider', 'activity-alias'):
            with self.subTest(tag=tag):
                self.assertFalse(self.accepted(BASE.replace('</application>', f'<{tag} android:name="untrusted.Extra" android:exported="true"/></application>')))

    def test_required_permissions(self):
        self.assertFalse(self.accepted(BASE.replace('android.permission.QUERY_ALL_PACKAGES', 'android.permission.INTERNET')))

    def test_backup_and_shared_uid_are_rejected(self):
        self.assertFalse(self.accepted(BASE.replace('allowBackup="false"', 'allowBackup="true"')))
        self.assertFalse(self.accepted(BASE.replace('package=', 'android:sharedUserId="android.uid.system" package=')))


if __name__ == '__main__':
    unittest.main()
