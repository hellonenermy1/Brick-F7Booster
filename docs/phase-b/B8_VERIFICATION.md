# Phase B acceptance and evidence

## Phase B • Disposable-app test milestone passed

20 December 2026, 13:55 SGT. Master §17 B passed on Android API 33 and 35 under the controlled emulator conditions below. Both jobs left the idle fixture alone. Each made one background-only request on the loaded test package and confirmed its PID and UID absent twice. Notification-shade and PiP controls vetoed the foreground check. **The phone APK remains read-only.** No production cleanup or performance qualification is implied.

- [Tested source 5a82b2b2e8](https://github.com/hellonenermy1/Brick-F7Booster/commit/5a82b2b2e869aa77e636064962ee37daf1ca2e49) · [B8 evidence and limits](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-b/docs/phase-b/B8_VERIFICATION.md) · [Draft PR #3](https://github.com/hellonenermy1/Brick-F7Booster/pull/3)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50587972738) · [Build, emulator jobs and package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50587972850) · [Temporary artifact](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50587972850/artifacts/17351015395)
- 2,188 JVM assertions, 500 concurrent rounds and 23 Android test executions per API. See the audit for measured CPU, pressure, time and safety evidence.
- Diagnostics APK SHA-256 `f0bc799e8da09e73a044157639b594f86837bb4d1570be89a01af8003257af7e`. The signer differs from B6. Preserve existing data and use a clean test environment. Real Shizuku and F7 release checks remain open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

## Measurements

| API | Idle CPU ms | Loaded CPU ms | Window lengths ms | Target lower bound, one core | System busy lower bound | Two post-checks at | Total probe |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 33 | 1 / 1 | 174 / 183 | 356 / 381 | 43.3% / 42.8% | 97.96% / 98.08% | 2339 / 2720 ms | 2908 ms |
| 35 | 1 / 1 | 71 / 93 | 348 / 406 | 14.7% / 18.0% | 98.21% / 98.44% | 2739 / 3069 ms | 3225 ms |

The time column covers a loaded host scan from collection through effect checks, excluding installation and setup. Both scans missed the two-second target and stayed below the five-second ceiling. The guest idle counter was nearly flat even during the idle control. Treat the system percentages as emulator counter estimates only. They cannot establish how much load the workers added. The idle control refers to the fixture, not a quiet system. This is one controlled scan per API. These are not game benchmarks.

### Decision and ownership

The previous [B6 run](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-b/docs/phase-b/B6_VERIFICATION.md) used generated CPU values. The [B7 run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50496346134) required the target alone to demonstrate at least 75% of system capacity. Neither emulator met that condition, so both refused without sending a request. An [early B8 run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50496868700) encountered an unreadable PSI source and repeated fullscreen records on API 33, plus a local snapshot timeout on API 35. The final experiment uses measured all-core utilization instead. The classifier now collapses repeated task records only when their IDs and modes match. Unrelated package changes still reset selections but no longer overwrite local device snapshots. Both the target threshold and the contention threshold must pass.

- The observer records Android process CPU time, monotonic window boundaries, core count, available memory and live audio and thermal checks. The lower bound subtracts 20 ms before converting to percent of one core. Multiple threads can exceed 100%. The system metric uses the two-vCPU guest uptime and aggregate idle deltas. Its conservative lower bound is 100 × (1 − (idle ticks + 2) / (2 × (wall ticks − 1))). Each target window is paired with a separate system interval, without assuming perfectly aligned samples or attributing the whole load to one process. The test starts two time-limited CPU workers on the emulator to provide controlled contention.
- The host checks test APK digest, package, primary user, unique UID, install time, signer, process ID and start ticks. It rejects foreground state, requires two cached observations, runs the actual Java approval policy, then rechecks identity, visible task mode, focus, resumed control, PID, start ticks and cached state. A single-use file records the attempt before the background request. Failure or ambiguity stops the job. A race remains after the final check.
- The idle control gets no request. For the loaded test, command acceptance and subsequent absence are distinct. Both post-checks must still find the control under its expected UID. This does not prove causal impact, RAM saved, battery savings or FPS changes.

### Protection checks

A live notification-shade transition in the emulator removed control focus. Collapsing the shade restored the fullscreen control. A second PiP activity caused a veto even while focus remained on the control. Split-screen modes were exercised by parser and policy tests, not a live split-screen transition. Android MediaSession tests exercised local buffering and a paused remote volume provider. Real casting, active calls and message delivery on HyperOS require device evidence.

The CI gate is specific to these images. The foreground diagnostics activity stands in for a game. Synthetic role, caller, aggregate safety and recovery assumptions apply only to the disposable test. No ordinary app is approved. The phone application can display per-app blockers and count local window events during a user-started check. Neither diagnostic implies global visibility. No write IPC or new product permission is included.

## Integrity and migration

- Exact tested source `5a82b2b2e869aa77e636064962ee37daf1ca2e49`
- ZIP of tested source `672f53bdaa28e34e4231785b5e3ce19ca7f2fc08340fae2eb657e3643122fe72`
- Complete bundle `aa16e1b03b1f71921e0fd5488272d7ed1cab94aa5fcbe8c48756acdd6ff7fd20`
- Outer Actions wrapper `9c4d4dbdaab91e09642714eb9cb428e85b25b8c89cc6fb4d12b63e4c8d33ccee`
- APK 299,944 bytes. Debug certificate SHA-256 `9922014a340678d3a9e0ced46f0b8728b8fbd2364f351f62fdcac0d4d51838bf`.

Verified downloaded wrapper, ZIP integrity, package checksums, raw reports, source bytes against the checkout and APK inputs on both emulators. The README and this evidence record follow the tested commit. Preserve the existing installation, never clear data to bypass signature conflicts, and keep the test APK off the phone. The 14-day Actions artifact is temporary.

## Open release work

Section 13 requires the frozen fallback while P0 items remain. Phase F requires actual F7/HyperOS verification including Shizuku permission and binder identity, games, special profiles, multitasking, real calls, chat delivery, Hush, AdGuard, Spotify, downloads, reboots and recovery. No real phone was attached. The diagnostic window check has no authority to grant cleanup. Phase C temporary restrictions remain disabled. Integration remains a draft.

## Additional run history

On [run 50587553214](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50587553214) API 35 passed and API 33 observed identical CPU intervals twice. The gate denied the request. The host now waits only for a changed record, up to three extra 150 ms intervals inside the original deadline. It never discards a distinct low or unsafe sample, and it never repeats a cleanup request.
