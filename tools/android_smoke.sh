#!/bin/bash
set -euo pipefail
mkdir -p app/build/outputs/androidTest-results/direct
sha256sum app/build/outputs/apk/debug/app-debug.apk > app/build/outputs/androidTest-results/direct/installed-apk.sha256
mkdir -p build/probe-policy
javac --release 17 -Xlint:all -Werror -d build/probe-policy core/src/f7/core/*.java tools/FixturePolicy.java
adb wait-for-device
# Verify the actual Android Perfetto transport without claiming Adreno hardware.
javac --release 17 -d build/probe-policy app/src/main/java/com/brick/f7booster/GpuTrace.java tools/GpuTraceSmoke.java
java -cp build/probe-policy com.brick.f7booster.GpuTraceSmoke | tee app/build/outputs/androidTest-results/direct/gpu-trace.txt

trap 'adb logcat -d -s BroadcastQueue:W BroadcastQueueImpl:W ActivityManager:W | grep -F "com.brick.f7booster.cadencegpu" | cut -c1-220 | tail -12 || true' ERR
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_test() {
  local selection="$1"
  local expected="$2"
  local name="$3"
  adb shell am instrument -w -r -e class "$selection" com.brick.f7booster.cadencegpu.test/androidx.test.runner.AndroidJUnitRunner | tee "app/build/outputs/androidTest-results/direct/$name.txt"
  python3 - "$expected" "$name" <<'PYTEST'
from pathlib import Path
import re,sys
expected=int(sys.argv[1]); name=sys.argv[2]
text=Path(f'app/build/outputs/androidTest-results/direct/{name}.txt').read_text()
assert 'FAILURES!!!' not in text and 'INSTRUMENTATION_FAILED' not in text, text
assert re.search(r'OK \('+str(expected)+r' tests?\)',text),text
assert 'INSTRUMENTATION_CODE: -1' in text,text
print(f'PASS: {expected} Android instrumentation tests actually executed ({name})')
PYTEST
}
adb shell pm grant com.brick.f7booster.cadencegpu android.permission.POST_NOTIFICATIONS
run_test com.brick.f7booster.DiagnosticsTest 12 diagnostics
run_test com.brick.f7booster.InterruptionTest 3 interruptions
# Start the window transition test from the emulator home screen.
adb shell input keyevent KEYCODE_WAKEUP
adb shell input keyevent KEYCODE_HOME
sleep 1
run_test com.brick.f7booster.BoundaryTest 4 boundary
run_test com.brick.f7booster.AdaptiveDeviceTest 3 adaptive
run_test com.brick.f7booster.LibraryDeviceTest 4 library
run_test com.brick.f7booster.FieldDeviceTest 63 field
run_test com.brick.f7booster.GuardTest 11 guard
run_test com.brick.f7booster.AssessmentTest 11 assessment
run_test com.brick.f7booster.RehearsalTest 8 rehearsal
run_test com.brick.f7booster.OrbitTest 5 orbit
adb exec-out run-as com.brick.f7booster.cadencegpu cat files/field-control.json > app/build/outputs/androidTest-results/direct/field-control.json
run_test com.brick.f7booster.CleanupReviewTest 3 review
run_test com.brick.f7booster.WindowReviewTest 2 window
run_test 'com.brick.f7booster.AuthorityProcessTests#prepareBeforeProcessDeath' 1 before-process-death
# CI-only termination of this disposable debug application, never a shipped command.
adb shell am force-stop com.brick.f7booster.cadencegpu
run_test 'com.brick.f7booster.AuthorityProcessTests#recoverInNewProcess' 1 after-process-death
F7_TEST_ONCE=com.brick.f7booster.cadencegpu.test python3 tools/disposable_probe.py
# PiP negative control finishes after 12 seconds. Recheck focus independently.
sleep 13
F7_RESTRICT_ONCE=com.brick.f7booster.cadencegpu.test python3 tools/restriction_probe.py
# Launching the fixture can keep its launcher task around after Back.
# Exercise launch only after the independent cold-cache and window probes.
run_test com.brick.f7booster.PlayCheckTest 11 play
run_test com.brick.f7booster.ApexTest 24 apex
run_test com.brick.f7booster.GpuProbeTest 15 gpu
# Capture the disposable emulator dashboard only, after all fixture probes.
adb shell am start -W -n com.brick.f7booster.cadencegpu/com.brick.f7booster.MainActivity
sleep 3
adb exec-out screencap -p > app/build/outputs/androidTest-results/direct/orbit-home.png
