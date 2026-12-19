# Phase A5 — verified read-only software completion

Date: 19 December 2026 SGT. Final package gate passed at 21:12:58 SGT.

**Phase A's read-only safety foundation is complete against master §17, with the §09/§13 frozen fallback enforced.** This is not V1 feature completion, production mutation/restore qualification, or a real-F7 performance release. Original P0 mutation-release gates remain tracked for B/C/F.

Verified implementation/build source: `797ad4cfd5d2f7acf47a7104479e9b4195613a85`. Later documentation/progress commits change no implementation or build inputs.

| Gate | Verified result |
| --- | --- |
| JVM/manifest/spec | [Run 50491172708](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50491172708): 1948 JVM assertions, five manifest test methods, exact master SHA and all 19 sections/24 findings/64 nonempty paragraphs retained |
| Android build | [Run 50491172635](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50491172635), job 155793923866: strict lint, assembleDebug/test APK, package/signature and merged-manifest gates PASS |
| API 33 | Job 155794421104: 9 diagnostic/runtime tests + 1 pre-death stage + 1 new-process recovery stage; actual successful instrumentation counts |
| API 35 | Job 155794421156: same 9+1+1 stages; actual successful instrumentation counts |
| Identical tested binary | Both emulator jobs installed the hash-verified build-job APK; installed APK digests equal the delivery APK SHA below. No rebuild/key difference between those jobs |
| Post-test package | Job 155795323827: required both APIs, source/bytes/hash checks and raw reports; complete ZIP PASS |
| Downloaded bytes | Actions artifact digest, nested ZIP integrity, every PACKAGE_SHA256SUMS/SHA256SUMS entry, exact source archive bytes/revision and both installed-APK digests verified locally |

[Complete verified package and CI evidence](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50491172635/artifacts/17311227079). Actions retention is 14 days; source and audit stay in Git. This URL is not permanent release hosting.

| File | SHA-256 |
| --- | --- |
| Main APK (276760 bytes) | `34116320d517c76c77530c4083ecf53af7499e7c70c76bb6491ed6eba02a3c42` |
| Exact source ZIP | `bca71f684b85bba29761591eefa57451202c5babc0ebd583f03f627286a87136` |
| Complete inner package ZIP | `d160e8e2dca0c6dd27ce1f2345695f142d8bb56227026de551d81499e95425f9` |
| Actions artifact wrapper ZIP | `c24eba6c34fc014532f44a7e7bb718d793f4f7c69992ec658740b8ec6512f1a9` |
| APK debug certificate | `d1ceee4e8b676518f5edaf064d07a4fff2b52005a35866105aa800891d392f34` |

Package includes APK, exact source/master/trace, audit, tests and build/emulator reports, changelog, installation/recovery guide and checksums. The AndroidTest APK is a CI fixture, not the user application.

Qualification limits: no real Shizuku manager/Binder transport on the F7, HyperOS fixtures, call/media/messaging availability, hardware power loss/OTA/reboot, production AppOps scope/ownership, gameplay/energy/combined-overhead measurements or stable production signing. No cleanup/restriction/restore-setting backend is connected. The authority model's success is not on-device recovery proof. Unknown protected/foreground evidence blocks intervention. The separate diagnostics application cannot restore an older booster's journal.

[Master-aligned acceptance](PHASE_A_ACCEPTANCE.md) · [A5 audit](2026-12-19-a5.md) · [Full original master and trace](../spec/MASTER_TRACE.csv).

## Historical A4 evidence

# Phase A4 verified evidence

Date: 19 December 2026, Asia/Singapore.
Verified implementation revision: `38454ead7de982f2eb916e661edae174ca70828e`.
Later documentation changes do not alter that APK/source pair. The emulator job rebuilds from the same source with its own ephemeral debug key; it is source-equivalent, not a claim that the downloaded APK bytes were installed in that separate job.

| Check | Result and evidence |
| --- | --- |
| Java 17 strict compile and JVM suite | PASS, 1822 assertions; [run 50343849217](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849217), job 155303173823 |
| Manifest gate negative tests | PASS, 5 unittest methods with subcases in the same JVM workflow |
| Android compilation, APK and test-APK assembly | PASS; [run 50343849255](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849255), build job 155303173014 |
| Android lint | PASS, text report says `No issues found.` OldTargetApi and narrowly scoped package-visibility policy warning are intentionally documented; code/permission errors are not suppressed. |
| Merged manifest | PASS; only launcher activity and permission-guarded Shizuku provider, explicit package-visibility scope, no Internet/boot/FGS/overlay components |
| APK identity | `com.brick.f7booster.diagnostics`, versionCode 10004, versionName `1.0-phaseA4`, minimum API 33, target/compile API 35 |
| APK signature | apksigner verified v2; ephemeral CI debug certificate, not production signing |
| Downloaded artifact bytes | PASS; downloaded artifact 17248260814 and checked ZIP integrity and GitHub SHA-256 digest |
| Exact source archive | PASS; source revision marker matches; archived implementation/build/test files match local audited bytes |
| Initial emulator smoke | FAILED before tests: job 155300297181 booted the emulator but Gradle UTP/DDMLib lost ADB (`AdbCommandRejectedException: closed`); zero tests executed. This is not an app assertion result. |
| Revised emulator smoke | PASS; job 155304120232, API 35 x86_64 emulator, actual `OK (4 tests)` and successful instrumentation exit at 01:01:37 SGT. Tests cover journal reopen/corruption interlock, inventory denial, diagnostics/recreation without Shizuku, and rejection of a privileged service in ordinary UID. Raw report artifact 17248570532. |
| Actual POCO F7 / Shizuku / HyperOS | NOT RUN; privileged transport and device semantics remain unqualified |
| Gameplay, battery, thermal and combined overhead | NOT RUN; no FPS/boost/overhead benefit claimed |

## Checksums and artifact

Artifact: [phase-a-diagnostics-and-reports](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849255/artifacts/17248260814). GitHub artifact retention ends 1 January 2027; do not treat that URL as permanent release hosting.

| File | SHA-256 |
| --- | --- |
| Actions artifact ZIP | `5c0af44a42b9f1f72b904538bbbc9d675b3990b65ceda356ff70aac24ac9e0a6` |
| Brick-F7Booster-PhaseA-Diagnostics.apk (214452 bytes) | `8865f14092dd6f6bbabf0cab8b21170a929f3bc96fa61d0fa81a203a1fb24615` |
| PhaseA-Exact-Source.zip | `2326386e51dd5190847df95777139358f993812f301debb71d4d30d81d24551e` |
| Debug signing certificate | `39a3ff5124ef5be7cef40fb1d00179e0f016e746c831f38dc3fe13f1049ff00f` |

The APK is a separate read-only diagnostics application. It cannot close/restrict apps or restore another booster application's journal. Do not replace the old booster or clear its data to install this diagnostics build. Restoring old active sessions remains the original application's responsibility.

## Sign-off

Full Phase A remains open for live protected-role/activity/media collection, Android session/coordinator integration, independent executor-owned transaction authority and Shizuku/device fault qualification. Those gaps remain explicit and no persistent mutation path is enabled to work around them. All 24 original findings have a current disposition in [the A4 audit](2026-12-19-a4.md).
