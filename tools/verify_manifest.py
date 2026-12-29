"""Check the merged manifest, including dependency contributions."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
assert root.get('package') == 'com.brick.f7booster.cadencegpu'
assert root.get(a + 'sharedUserId') is None
permissions = {x.get(a + 'name') for tag in ('uses-permission', 'uses-permission-sdk-23') for x in root.findall(tag)}
assert permissions == {'android.permission.FOREGROUND_SERVICE', 'android.permission.POST_NOTIFICATIONS', 'android.permission.INTERNET', 'android.permission.QUERY_ALL_PACKAGES'}, permissions
app = root.find('application')
assert app.get(a + 'allowBackup') == 'false'
for tag in ('receiver', 'activity-alias'):
    assert not app.findall(tag), tag
assert not app.findall('provider')
services=app.findall('service')
assert len(services)==2 and {s.get(a+"name") for s in services}=={"com.brick.f7booster.PairReply","com.brick.f7booster.FrameCheck"}
assert all(s.get(a+"foregroundServiceType")=="shortService" and s.get(a+"exported")=="false" and not list(s) for s in services)
activities = app.findall('activity')
assert len(activities) == 1 and activities[0].get(a + 'name') == 'com.brick.f7booster.MainActivity'
assert activities[0].get(a + "hardwareAccelerated") == "false"
assert activities[0].get(a + 'exported') == 'true'
print('PASS: exact permissions and private pairing and benchmark services')
