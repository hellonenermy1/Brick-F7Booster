# Phase B • Initial cleanup on a disposable process

## B8 • Window and media acceptance, 19 December 2026, 22:04 SGT

Run 50496346134 correctly refused both attempts. The B7 process-only lower bound could not establish 75% system utilization. B8 instead requires the master §08 CPU PSI some avg10 threshold of 5% at each observation, together with two non-overlapping process windows of at least 8% of one core. The two rolling PSI readings can overlap and are not counted as independent CPU windows. Low target CPU still blocks the idle control even under other contention. No fallback to generated measurements.

The lab request needs matching window focus and resumed activity evidence plus exactly one visible fullscreen task. It fails on missing, conflicting or multiple windows. On the disposable emulator the harness opens the notification shade, collapses it and launches a dedicated PiP activity. The same decision must change from clear to veto, clear, then veto even if the diagnostics control keeps focus. Only task modes and Boolean results are retained. No notification content is captured. The CI activity parser is specific to these images. It is not a HyperOS authority.

The app offers a visible, manual 60-second window check. Open it, start the check and open then close the notification shade. Look for focus-loss signals. Repeat with split screen where supported. The check ends when the activity stops, on timeout or on the next tap. Only counts for the current activity are kept in memory. They cannot establish another application's exclusive visibility. Zero counts are inconclusive. No boot, background service, overlay or permissions were added.

### Acceptance boundary

- Section 17 B is a disposable-app test milestone. Require the idle refusal, approved single attempt, actual cached process disappearance twice, foreground refusal, window checks, media veto coverage and reproducible artifacts on both APIs before accepting this test scope.
- Sections 01, 06, 13 and 17 F keep real-app operations disabled. Synthetic role, caller, journal and complete-clearance inputs in the lab cannot establish a real Shizuku session. The fixture has no messaging, navigation, uploads or user accounts. Remote-volume test sessions do not prove actual Spotify cast reliability.
- No live production writes are compiled into the app. Use only the diagnostics APK on a clean test environment. Its debug signer may differ from installed builds. Preserve old data, verify restoration and never bypass a certificate conflict. The test APK is emulator-only.
- Full validation requires physical F7 tests with real Shizuku, confirmed app identities, calls, essential communications, Hush, AdGuard, transfer activity, overlays, split screen, PiP, lock and audio routes. Keep issue #2 open and preserve all exclusions. Performance conclusions require matched Phase D/F data.

## B7 • 19 December 2026, 22:02 SGT

The CI experiment uses a separate idle control followed by two measured process CPU windows on a two-vCPU emulator. The test package runs a bounded workload only on the x86_64 ranchu emulator and the test activity requires the platform DUMP permission. The lab activity, sampler and command are excluded from the diagnostics APK. The first run must retain the idle process without an attempt. The second requires observed cached UID state, matching PID/start ticks, audio and thermal vetoes clear and platform memory above the critical floor.

Each row contains PID, monotonic start and end in ms, process CPU ms, configured cores, available bytes, audio check and thermal check. Subtract 20 ms for counter resolution. Divide the remaining CPU time by wall time for one-core units and again by configured cores for a lower bound on system utilization. Both lower bounds must meet the master thresholds. No extrapolation to the F7. Game/client roles, comprehensive safety clearance and journal context are test assumptions. Actual shell identity, target installation, process, control window and post-checks are still required. ReleaseGate is unchanged.

## B6 • 19 December 2026, 21:47 SGT

Choose **Check one app for cleanup blockers** in the diagnostic app. Select a package to review its UID, signer prefix, observation time, explicit protection reasons and unverified signals. This local check does not save an approval, set a game, change a package or grant shell access. Unsupported identities stay blocked in the inventory. A partial inventory is labelled. Stale signals cannot clear a review.

The picker pins installation identity and checks it again at selection, review and protection time. Package and profile changes dismiss the picker and invalidate old results. Permanent protections and the selected game remain exclusions. The report scrolls into view below the pinned recovery status. Three Android review tests cover stale data, game exclusions without enrollment and replacement identity rejection. The host policy suite adds a positive control, sixteen denials, one identity control and five invalid identity reports.

## B5 • 19 December 2026, 21:44 SGT

The disposable probe now requires a decision from the real Java InitialCleanup class before the host can send its one background-only request. The previous host probe did not call that class. This is an integration experiment on CI only. The product API remains read-only.

- The Android runner resolves both installations with PackageManager. Require the pinned test package, separate non-shared test UID, primary profile and same signer. Compare the reported signer with the build certificate and hash the installed fixture APK. No arbitrary command or package parameter is exposed.
- The host feeds two timed cache samples and the verified process identity to a test-only Java adapter. The adapter checks no consent, remote media, split screen, no target pressure and replay vetoes before returning a single positive control. Fresh package, PID, start ticks, focus and UID state checks follow that decision. Exclusive creation of the attempt record prevents a duplicate request in the same job workspace. Any timeout ends the probe.
- The game, CPU load, aggregate safety clearance, caller, memory and journal inputs are synthetic. They are **not** measurements of a game or authorization to target a user application. CI approval is restricted to this digest-checked fixture on a new emulator. Product cleanup is disabled even when the fixture succeeds.
- Post-checks record elapsed time and inventory counts only. Both must find the original PID and test UID absent while the verified diagnostics UID remains present. A missing, partial or duplicate inventory invalidates the result. Neither causal attribution nor a performance gain follows.
- Added Android coverage for actual focus loss and regain through a dialog and controller state on two local Android MediaSession objects, one configured with a remote volume provider. No device casting, playback audio, media metadata or notification content is required. Real F7/Shizuku and real multitasking and messaging qualification remain open.

Install only the matching diagnostics APK on a clean test environment. Do not bypass signing conflicts. See migration instructions below.

## Historical baseline

19 December 2026, 21:24 SGT • Based on Phase A at 147ae58. Master revision 2, sections 01–06, 08, 11–13, 15 and 17. The master and its paragraph ledger remain in docs/spec. Check VERIFIED_RESULTS.json for actual run outcomes and the exact tested commit.

## What changed and why

- A01/A05. InitialCleanup owns a one-use simulation for each explicitly approved install. A restriction-only approval gives no cleanup rights. Package exceptions, UID conflicts, game and coordinator identities block admission. Three slots at most in the opening five seconds, then no ongoing action. Ending the simulation on any failed check is deliberately conservative.
- A03/A04/A06. Require fresh independent presence, a clear safety snapshot, permissions, recovery clearance, normal thermal state and cached-only evidence at both observations. Split screen, PiP, shade, overlay, other or unknown windows veto. Focus loss and multi-window callbacks invalidate the visible diagnostics session. Android focus cannot prove global window exclusivity.
- A11–A13/A16. The CPU simulation needs two complete, synchronized windows of at least 100 ms each, one-core target at least 8%, normalized system at least 75%, increasing IDs and unchanged process identity. These are experimental boundaries. Memory-only action stays off. PID reuse and incomplete observations never prove an exit. No estimate of RAM, CPU, battery or FPS improvement.
- A18. Remote playback, connecting, buffering, paused and unknown all block. Media controllers supply state only where authorized. No metadata, notifications or new permissions. Active audio or non-normal audio mode adds a veto. All chats, media and games remain outside actual attempts. No notification reliability claim.
- A21/A24. No write Binder, new product component, privileged command or release permission. The app explains the blocked state. A separate test APK contains an empty disposable activity. The test runner controls one package only on a fresh Actions emulator. No arbitrary target parameter.

## B1–B4 experiments before integration

1. The JVM model exercises a complete synthetic decision including negative cases. WOULD_ATTEMPT consumes a test slot only. Real caller proof, exclusive windows, verified per-app resource measurements and live safety clearance are still missing on the phone.
2. The OS primitive experiment is isolated from that simulation. It checks the exact test APK, primary user, emulator, shell, unique UID, foreground control, repeated cached observations, PID and start ticks, focused diagnostics activity and a final cached check. One background-only request is permitted by the test job. A zero exit is acceptance only. Two subsequent process inventories must show absence with the control still alive and installation unchanged. The foreground control never receives the request. The OS can change state between checks, and disappearance does not prove causation or sustained benefit. No pressure or real-game workload is implied.

## Install and recovery

Only Brick-F7Booster-PhaseB-Diagnostics.apk is intended for manual diagnostics. Verify SHA256SUMS and APK_SIGNATURE.txt first. Android API 33 or later. The CI debug signer may change. Do not bypass a signature mismatch, delete an existing installation or clear data to upgrade. End prior sessions, verify restoration in the owning version and back up its journal before migration. Keep the existing installation if recovery is unclear. A separate clean test device avoids conflicts. The app cannot restore a different application's settings. The test APK belongs on disposable CI emulators only.

## Acceptance limits

Run sh core/run-tests.sh, python3 tools/test_manifest.py and python3 tools/check_spec_traceability.py. The push workflow builds once and reuses the same bytes on API 33 and 35. See ci-reports for raw instrumentation and disposable evidence. These checks do not close issue #2. Keep all product mutations disabled until independent authority, real F7 shell and foreground validation, communication delivery, Hush/AdGuard continuity, local and cast playback, notification, recovery and failure tests pass. No production signing or dependency advisory clearance is claimed.

## Build history

The first run 50492537580 stopped on both emulators before any cleanup. The UID inventory equality check rejected the response and did not retain it, so the cause was ambiguous. B2 checks both exact package-only and exact package plus matching UID forms, rejects multiple lines, and places the probe after instrumentation so a failed check cannot obscure the other tests.

Run 50492975431 failed strict Android lint (SwitchIntDef). Six named states previously reached the unknown default. B3 lists them explicitly and extends instrumentation for missing states. No suppression. Eleven mocked probe paths check shared UID, APK mismatch, second/final state vetoes, PID reuse, focus change, timeout, incomplete coverage, survival, replacement and positive control. These mocks do not count as Android results.

Run 50493121395 passed lint and all 14 instrumentation executions on each API. Both probes saw 2 (TOP), then 18 (CACHED_RECENT). The parser rejected that cached state before the request. B4 recognizes the exact observed pair with malformed and mismatched negative controls. Post-request inventories read numeric PID and UID only to minimize collection. The additional concurrent model check races eight callers over 500 rounds.

### 20 December 2026 • 13:45 SGT • Measured utilization revision

Run 50496868700 failed. API 33 denied the PSI file and listed two fullscreen rows. API 35 timed out on a local diagnostics snapshot before the probe. The local UI now keeps a device-only snapshot when unrelated packages change. It still invalidates package identities, selection, inventory and active sessions. The window test deduplicates matching task IDs and retains conflicts. Distinct visible tasks veto.

This revision replaces the PSI input to the emulator probe with the other §08 path. It measures changes in the guest uptime and cumulative idle centiseconds on a two-vCPU emulator. Two independently time-limited, four-second lab workers supply system load in addition to the measured cached process. The system observation paired with each process sample has its own interval and is not an exact per-task attribution. Subtract one tick of wall time and add two idle ticks for conservative rounding. Both windows must clear 75% utilization and 8% of one core for the test process. The idle test does not start those load workers. The host never uses this mechanism on a phone.

Run 50587553214 passed API 35. API 33 read the same process window twice and correctly rejected it. The reader now waits at most three additional 150 ms intervals only for an unchanged atomic record, within the original five-second deadline. It always evaluates the first distinct record. New tests check a delayed producer, a frozen producer and a low sample followed by a higher value. There is never an operation retry.
