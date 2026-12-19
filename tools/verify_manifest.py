"""Check the merged manifest, including dependency contributions."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
assert root.get('package') == 'com.brick.f7booster.diagnostics'
assert root.get(a + 'sharedUserId') is None
permissions = {x.get(a + 'name') for tag in ('uses-permission', 'uses-permission-sdk-23') for x in root.findall(tag)}
assert permissions <= {'moe.shizuku.manager.permission.API_V23', 'android.permission.QUERY_ALL_PACKAGES'}, permissions
app = root.find('application')
assert app.get(a + 'allowBackup') == 'false'
for tag in ('service', 'receiver', 'activity-alias'):
    assert not app.findall(tag), tag
providers = app.findall('provider')
assert len(providers) == 1
provider = providers[0]
assert provider.get(a + 'name') == 'rikka.shizuku.ShizukuProvider'
assert provider.get(a + 'permission') == 'android.permission.INTERACT_ACROSS_USERS_FULL'
assert provider.get(a + 'exported') == 'true'
activities = app.findall('activity')
assert len(activities) == 1 and activities[0].get(a + 'name') == 'com.brick.f7booster.MainActivity'
assert activities[0].get(a + 'exported') == 'true'
print('PASS: merged manifest has no network, boot receiver, FGS, overlay or unguarded IPC provider')
