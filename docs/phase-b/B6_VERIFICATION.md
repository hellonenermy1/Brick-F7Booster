# Phase B6 verification

## Phase B6 • Per-app review and integrated emulator test

19 December 2026, 21:53 SGT. Choose **Check one app for cleanup blockers** to inspect a package without approving or closing it. The emulator test now requires a Java policy decision before a single background-only request on the dedicated test package. The app itself remains read-only.

- [Tested source 5fa0d9a82a](https://github.com/hellonenermy1/Brick-F7Booster/commit/5fa0d9a82acff81480d46c90d3415eb375299565) · [Audit and checksums](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-b/docs/phase-b/B6_VERIFICATION.md) · [Draft PR #3](https://github.com/hellonenermy1/Brick-F7Booster/pull/3)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50495077324) · [Android build and emulator jobs](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50495077314) · [Temporary verified package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50495077314/artifacts/17312836099)
- 2,188 JVM assertions, 500 concurrent rounds, 13 mocked host cases, 23 policy and identity checks, five manifest tests, five host tests and 21 Android executions per API. The two follow-up inventories on each emulator showed no original PID or test UID.
- Game pressure and several safety inputs were simulated. Live F7/Shizuku validation, notification delivery and performance remain open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2). The debug signer differs from B1. Keep existing data and use a clean test device.
- Diagnostics APK SHA-256 `d44e51b46c2ae5f00d69f46759969655c47e66fd62cbb218ea55bd66937bb4dd`

## Results and interpretation

| API | Cached observations at | Final UID state | PID and start ticks | Post-checks at | Total elapsed |
| --- | --- | --- | --- | --- | --- |
| 33 | 262 and 485 ms | 18 (CACHED_RECENT) | 3475 / 5133 | 1415 and 1812 ms | 1954 ms |
| 35 | 220 and 434 ms | 18 (CACHED_RECENT) | 2544 / 4882 | 1671 and 1983 ms | 2070 ms |

Times are measured from the start of the bounded host probe, after installation and activity setup. Both runs must stay below five seconds. API 35 exceeded the two-second target by 70 ms. These single runs are not performance benchmarks. Process disappearance alone does not demonstrate CPU savings or a frame-time benefit.

### Direct observations

The [B5 integration run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50494696834) and B6 both passed build, emulator and packaging jobs. B6 adds the app review and installation-change protections to B5. No workflow failures occurred on either commit.

- The Android runner verifies the installed identities, certificate and ordinary distinct UIDs. The host checks the emulator, shell, user, APK bytes, cached observations and process key. A Java decision is mandatory. The host rechecks installation, control focus, PID, start ticks and cached state before one OS request. Two follow-ups require the control process to remain present.
- Android tests create MediaSession controllers for buffering and remote paused states and open a real dialog to check focus loss and regain. This does not establish live cast or global window coverage.
- The diagnostics UI reports one installation's protected and unverified categories without enrollment. Tests exercise report logic and identity checks. The full manual picker flow on HyperOS has not been tested.
- GitHub Actions built and linted the debug APK, checked its manifest and signature, and reused the same bytes on APIs 33 and 35. The local verification checked all archived sources against the tested tree, ZIP integrity, checksums and result hashes.

### Simulations and outstanding verification

The host test supplies synthetic game, CPU, memory, safety, caller and journal inputs because the disposable emulator has no qualified foreground game or workload. The lab adapter lives in tools, outside the APK. No product AppOps, cleanup command or new permission was enabled. Keep [issue #2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2) open. A global window adapter, actual Shizuku authority and F7 tests covering calls, messaging, Hush, AdGuard, Spotify, split screen and PiP are still required. No FPS claim.

### Integrity and installation

- Tested source commit `5fa0d9a82acff81480d46c90d3415eb375299565`
- Source ZIP SHA-256 `214cdf0cba33fcd8b1ae7111c1a8085370300f9db3258dd1952ec17000576a5a`
- APK size 295,884 bytes, debug certificate SHA-256 `3d9fe1a72b05ba2d03fbfbb443c5236d9ef0e0fecbb5d46c8f65f7fe673b7ff3`
- Verified package SHA-256 `d5ba73b888c605432503c3ca37ab7cd04eb2aa235ff69e697d896c3bfa80d81a`
- Actions download wrapper SHA-256 `3d23a0ecedebb3e81dc3a57bd2161bf2eae5a33ff9b8d4dc28267785311b0563`

Install only the diagnostics APK on a clean test environment. Do not clear data or uninstall to work around certificate conflicts. The AndroidTest APK is for ephemeral CI only. The older [Phase B verification](VERIFICATION.md) records the earlier separate-probe baseline and failures. The [change log and acceptance limits](PHASE_B.md) describe the new experiment. This report and the README are post-build evidence.
