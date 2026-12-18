# Phase A4 verified evidence

Date: 19 December 2026, Asia/Singapore.
Verified implementation revision: `86bcbdb358a43822b08a29b4ea9bd3afc4c64555`.
Later documentation changes do not alter that APK/source pair.

| Check | Result and evidence |
| --- | --- |
| Java 17 strict compile and JVM suite | PASS, 1822 assertions; [run 50342719274](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50342719274), job 155299232945 |
| Manifest gate negative tests | PASS, 5 unittest methods with subcases in the same JVM workflow |
| Android compilation, APK and test-APK assembly | PASS; [run 50342719300](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50342719300), build job 155299233183 |
| Android lint | PASS, text report says `No issues found.` OldTargetApi and narrowly scoped package-visibility policy warning are intentionally documented; code/permission errors are not suppressed. |
| Merged manifest | PASS; only launcher activity and permission-guarded Shizuku provider, explicit package-visibility scope, no Internet/boot/FGS/overlay components |
| APK identity | `com.brick.f7booster.diagnostics`, versionCode 10004, versionName `1.0-phaseA4`, minimum API 33, target/compile API 35 |
| APK signature | apksigner verified v2; ephemeral CI debug certificate, not production signing |
| Downloaded artifact bytes | PASS; downloaded artifact 17247123629 and checked ZIP integrity and GitHub SHA-256 digest |
| Exact source archive | PASS; source revision marker matches; archived implementation/build/test files match local audited bytes |
| Initial emulator smoke | FAILED before tests: job 155300297181 booted the emulator but Gradle UTP/DDMLib lost ADB (`AdbCommandRejectedException: closed`); zero tests executed. This is not an app assertion result. |
| Revised emulator smoke | Pending: prebuild APKs before emulator startup, install via adb and invoke AndroidJUnitRunner directly; require an explicit four-test successful result, retain raw instrumentation output. |
| Actual POCO F7 / Shizuku / HyperOS | NOT RUN; privileged transport and device semantics remain unqualified |
| Gameplay, battery, thermal and combined overhead | NOT RUN; no FPS/boost/overhead benefit claimed |

## Checksums and artifact

Artifact: [phase-a-diagnostics-and-reports](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50342719300/artifacts/17247123629). GitHub artifact retention ends 1 January 2027; do not treat that URL as permanent release hosting.

| File | SHA-256 |
| --- | --- |
| Actions artifact ZIP | `cf13a5bb394aa2f2e812ad803bcfb810b5c03213700fa87c630259c45a43443a` |
| Brick-F7Booster-PhaseA-Diagnostics.apk (214452 bytes) | `5abb2a54a947ca9b57a29bab0bd93907515b1f9491ce966d1e4b544b4452e518` |
| PhaseA-Exact-Source.zip | `edaa65d804735ef5e5dd3ca742ae8d9c51a1dd20a69a5cf38a68bf320be67a85` |
| Debug signing certificate | `86314d248d6a1fe980b0783feb052f7b0b9056e4d5f62acf812f092762b3bc9a` |

The APK is a separate read-only diagnostics application. It cannot close/restrict apps or restore another booster application's journal. Do not replace the old booster or clear its data to install this diagnostics build. Restoring old active sessions remains the original application's responsibility.

## Sign-off

Full Phase A remains open for live protected-role/activity/media collection, Android session/coordinator integration, independent executor-owned transaction authority and Shizuku/device fault qualification. Those gaps remain explicit and no persistent mutation path is enabled to work around them. All 24 original findings have a current disposition in [the A4 audit](2026-12-19-a4.md).
