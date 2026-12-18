"""Check the merged manifest, including dependency contributions."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
assert root.get('package') == 'com.brick.f7booster.diagnostics'
permissions = {x.get(a + 'name') for x in root.findall('uses-permission')}
assert permissions <= {'moe.shizuku.manager.permission.API_V23'}, permissions
app = root.find('application')
assert app.get(a + 'allowBackup') == 'false'
for tag in ('service', 'receiver'):
    assert not app.findall(tag), tag
providers = app.findall('provider')
assert len(providers) == 1
provider = providers[0]
assert provider.get(a + 'name') == 'rikka.shizuku.ShizukuProvider'
assert provider.get(a + 'permission') == 'android.permission.INTERACT_ACROSS_USERS_FULL'
assert provider.get(a + 'exported') == 'true'
activities = app.findall('activity')
assert len(activities) == 1 and activities[0].get(a + 'name') == 'com.brick.f7booster.MainActivity'
print('PASS: merged manifest has no network, boot receiver, FGS, overlay or unguarded IPC provider')
