#!/bin/bash
set -euo pipefail
mkdir -p app/build/outputs/androidTest-results/direct
adb wait-for-device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.brick.f7booster.diagnostics.test/androidx.test.runner.AndroidJUnitRunner | tee app/build/outputs/androidTest-results/direct/instrumentation.txt
python3 - <<'PY'
from pathlib import Path
import re
text = Path('app/build/outputs/androidTest-results/direct/instrumentation.txt').read_text()
assert 'FAILURES!!!' not in text and 'INSTRUMENTATION_FAILED' not in text, text
assert re.search(r'OK \(4 tests?\)', text), text
assert 'INSTRUMENTATION_CODE: -1' in text, text
print('PASS: 4 Android instrumentation tests actually executed')
PY
