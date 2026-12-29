"""Regression check for direct interference with native gaming controls in shipped Java."""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
blocked=re.compile(
    r'\b(?:cmd\s+(?:game|power|thermalservice|device_config)|settings\s+(?:put|delete|reset)|'
    r'device_config\s+(?:put|delete|reset)|am\s+(?:kill|force-stop)|pm\s+(?:disable|suspend)|'
    r'appops\s+(?:set|reset))\b|\b(?:setGameMode|setGameState|setApplicationEnabledSetting|'
    r'setComponentEnabledSetting|setSustainedPerformanceMode|setFrameRate|setPowerSaveModeEnabled)\s*\(|'
    r'Settings\.(?:System|Secure|Global)\.put|>+\s*/sys/',re.I)
for sample in ['cmd game mode','settings put global','am force-stop','cmd thermalservice',
               'pm disable-user','setGameMode(','Settings.System.putInt','echo 0 > /sys/']:
    assert blocked.search(sample)
paths=[p for folder in ('app/src/main/java','core/src') for p in (root/folder).rglob('*.java')]
assert paths
for file in paths:
    hit=blocked.search(file.read_text())
    assert not hit,(file,hit.group())
print('PASS native gaming control checks',len(paths),'Java files')
