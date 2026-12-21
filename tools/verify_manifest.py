"""Check the merged manifest, including dependency contributions."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
assert root.get('package') == 'com.brick.f7booster.paircheck'
assert root.get(a + 'sharedUserId') is None
permissions = {x.get(a + 'name') for tag in ('uses-permission', 'uses-permission-sdk-23') for x in root.findall(tag)}
assert permissions == {'android.permission.POST_NOTIFICATIONS', 'android.permission.INTERNET', 'android.permission.QUERY_ALL_PACKAGES'}, permissions
app = root.find('application')
assert app.get(a + 'allowBackup') == 'false'
for tag in ('service', 'activity-alias'):
    assert not app.findall(tag), tag
assert not app.findall('provider')
receivers=app.findall('receiver')
assert len(receivers)==1 and receivers[0].get(a+'name')=='com.brick.f7booster.PairReply'
assert receivers[0].get(a+'exported')=='false' and not list(receivers[0])
activities = app.findall('activity')
assert len(activities) == 1 and activities[0].get(a + 'name') == 'com.brick.f7booster.MainActivity'
assert activities[0].get(a + 'exported') == 'true'
print('PASS: exact permissions and private direct reply receiver')
