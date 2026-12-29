# F17 · Brick F7 Cadence

30 December 2026, 00:41 SGT. **Release blocked.** Cadence adds a 90-second opt-in frame check with three short samples, 1% lows, frame-time tails, GPU busy fallback and a recent CPU overlap warning. Max remains separate. 166 tests passed on each of API 33 and 35. POCO data availability and performance impact remain unverified.

Private debug package `com.brick.f7booster.cadence`, version 10036. Keep the old app installed if desired. This installation has its own wireless pairing key.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/46e57fe9cbbe5edc341e1d6ec02f82b2ecefb54c) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52564914787) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52564914910) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52564914910/artifacts/18163093036)

Brick-F7Booster-PhaseF-Cadence.apk · 604,036 bytes · SHA-256 75c39c20d8fed793d5e3f1630dbc267402fb91190f94c8c3118320da3c62e4df

## What changed

The owner saw GPU clock access denied and wanted to distinguish a real improvement from a successful launch. Cadence still launches through Android. Max closes Brick's activity, skips the frame service and does not change Xiaomi controls. The optional Compare run checkbox starts a separate visible, cancellable test. The APK adds no permissions. The manifest check accepts only the two private short services for pairing and frame testing. There is no new boot receiver or overlay.

A recent background comparison with two overlapping app and system CPU threshold crossings adds a warning at launch. This uses the existing 8% of one core and 75% system thresholds. It cannot show which process caused a frame gap. No intervention has been qualified. A game running hot or with repeated long gaps needs a matched retest before attributing a change.

## Interpreting the measurements

- At approximately 45, 65 and 85 seconds, a short loopback ADB request checks the pinned peer, shell UID, main user, selected install identity and TOP state. Each request has a five-second budget. The service has a 92-second expiry and a Stop notification. It does not keep a wireless connection open between samples.
- The game must expose a uniquely matched SurfaceView. The parser prefers a BLAST layer, rejects ambiguous or unsafe names, and uses the second column of [SurfaceFlinger latency history](https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/surfaceflinger/FrameTracker.cpp). It does not clear global stats. Unavailable layers, denied commands, startup screens, vendor format changes and timing can limit coverage. A TOP check cannot prove exclusive window ownership.
- Reject histories with fewer than 30 intervals, a stale final presentation, implausible timestamps or overlapping sample windows. FPS is interval count divided by measured seconds. Gaps between histories never count. The result is a sample of on-screen presentation, not a full match or engine telemetry.
- Median uses the middle value or mean of the middle pair. p95 and p99 use nearest ranks. 1% low uses the reciprocal of the average slowest ceiling of 1% of intervals with at least 100 total. Gaps over 33.333333 ms are counted separately. A gap does not identify a dropped frame or its cause.
- When all three samples succeed, the previous complete result for the same installation and version can supply FPS and p95 deltas. Only the last complete baseline and current display survive in process memory. The comparison does not control workload, thermal conditions or visual settings.
- If the two GPU clock reads fail, the dashboard separately tries the KGSL busy/total pair. During a frame test this read is independent of clock access. It requires numeric counters, a positive denominator and a ratio from zero to one. Driver semantics and averaging window on this firmware are unverified. No access changes are made. Failure to read the clock still appears as such.
- The field release review continues to require independent validation. Short samples are excluded from the existing paired benchmark acceptance pipeline. Compare matched replays and at least five alternating pairs per scenario under section 14 before claiming a benefit.

## Verification

The first build stopped at Android text localization lint. The corrected build passed lint, JVM checks, 2,188 foundation assertions, 288 restriction checks and 1,028 scheduler checks. Both emulators passed all 166 instrumentation tests, including 10 additional frame and GPU cases. Launch and return and Max activity destruction passed. API 33 verified restoration on the disposable fixture. API 35 left restriction disabled. No physical-device intervention was attempted.

The downloaded archive matched the Actions digest. Reconstructed the tested Git tree from all 195 source files. Checked bundle and per-suite hashes, APK v2 signing evidence, prior permissions and identical APK hashes for both emulators and the private Drive copy. Debug certificate SHA-256 `9be74413e85c0ab0f19750a4202a37023d43e84ffafa93eae07acce8390429b5`.

For an independent arithmetic check, run `bash docs/phase-f/validation/check_frames.sh` from the branch root. The Java parser and Python reference agreed on 5,000 deterministic synthetic histories. This check uses no phone data and does not qualify the renderer. The harness was added after the APK build. No emulator suite completed a real paired game capture.

## Outstanding

Test the actual POCO F7 and CODM surface, notification cancellation, timing and GPU counters. Confirm game-specific coverage and native controls again. The earlier Apex+ observation applies to that build only. Measure combined CPU, memory and energy overhead. No evidence of higher FPS or fewer dips yet. Live cleanup, restriction and restore remain disabled. The [final self-test](FINAL_SELF_TEST.md) remains planned.
