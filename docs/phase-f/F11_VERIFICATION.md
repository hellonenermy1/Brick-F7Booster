# F11 · Brick F7 Lean

28 December 2026, 20:33 SGT. Build 10027. Private read-only debug package `com.brick.f7booster.lean`. **Release blocked.**

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/6ccbdd341201b57b2fb4af7ce4a9c9ed99cbcd98) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52294643254) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52294643265) · [Temporary bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52294643265/artifacts/18050006699)

Brick-F7Booster-PhaseF-Lean.apk · 512,509 bytes · SHA-256 `d679aee0620c50b933f86f4c0e766774025c6cd9efcbad8e4e7555e83521dd67`

Debug signer SHA-256 `24ae97d29bb8926c69e8472f44dd350d974af4052c844dbd3bbb5c9b17401d6e`

## Changes and rationale

- PressureMonitor now uses total app PSS for adaptive scans. The scheduler still receives a real memory cost. Quick checks retain graphics data and full phone reports retain category breakdowns. Adaptive graphics are unknown and exported as null.
- Phone reports reuse RAM, thermal and storage observations for capability status. They skip three local pressure reads whose results had been discarded. Wireless PSI remains a separate source. No permission or sensor denial was bypassed.
- The sampler skips process memory collection when Android reports low memory, heat is unknown or elevated, or available RAM is critical. Missing cost data stays unknown and existing scheduler throttling applies.
- MainActivity creates the three manual editors on demand. Closing the form, switching tabs or stopping the activity clears the pairing code and removes the editors. The automatic connection fallback opens the same form.
- Repeated header changes skip identical text. Quick checks avoid redundant intermediate summary layouts. Adaptive status reuses a single summary per update.
- FieldReport converts digests directly into fixed-width hex and still hashes the complete installed APK on every report. Leading-zero coverage is tested.
- Existing loopback-only wireless reading, user-0 scope, timeouts, release interlock, disabled writes, default software drawing and previous history boundaries remain. F11 has its own pairing and private storage. No old data is migrated.

## What changed in the measurements

The median adaptive check used 76.6% less incremental worker CPU time on API 33 and 77.8% less on API 35 versus F10. The isolated total-only read also used less CPU in all 16 pairs. Its median PSS reading was slightly higher (255 KiB on API 33 and 258 KiB on API 35). Treat the two methods as different observations. Visible app memory remains above the 35 MiB target in all four F11 averages. No sustained RAM reduction or gameplay benefit is proven.

The earlier [F10 workflow](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52276903896) and F11 ran on different CI machines. Each adaptive result is the median of five alternating enabled-minus-control pairs in milliseconds. Visible PSS is the mean of three quick-check samples per renderer in MiB. Quick checks retain the detailed reader. They do not measure the new adaptive reader.

| Android API | Build | Adaptive CPU ms | Adaptive wall ms | Software PSS MiB | Hardware PSS MiB |
| --- | --- | ---: | ---: | ---: | ---: |
| 33 | F10 | 10.522 | 27.377 | 38.19 | 36.04 |
| 33 | F11 | 2.462 | 7.493 | 37.94 | 35.68 |
| 35 | F10 | 12.757 | 51.824 | 43.09 | 39.71 |
| 35 | F11 | 2.832 | 9.519 | 42.65 | 36.36 |

The second comparison isolates the memory read inside one F11 test process. Eight pairs alternate which call runs first. Both read PSS. The detailed path creates a MemoryInfo and reads its total, without the old category parsing. Lower times are better. Individual reads are noisy.

| Android API | Time | Detailed median ms | Total only median ms | Total only faster |
| --- | --- | ---: | ---: | ---: |
| 33 | CPU | 9.939 | 2.230 | 8/8 |
| 33 | Wall | 18.699 | 3.579 | 8/8 |
| 35 | CPU | 14.310 | 1.961 | 8/8 |
| 35 | Wall | 19.484 | 2.683 | 8/8 |

Reproduce from the corresponding field.txt files using the f11_pss rows. Each row records pair index, total-only flag, wall nanoseconds, thread CPU nanoseconds and KiB. The older f9_cost status key is retained across builds for the renderer series. The adaptive deltas come from VERIFIED_RESULTS.json under android_instrumentation and sampler.

## Audit and remaining gates

The [first F11 run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52293787550) exposed two tests on each emulator that accessed hidden pairing controls before opening them. The follow-up commit changed only DiagnosticsTest to open Manual ports before the existing invalid-input and IP punctuation checks. All assertions were retained.

The hosted build passed lint, merged manifest checks and the master crosswalk covering 19 sections, 24 findings and 64 paragraphs. The JVM checks include 2,188 assertions, 500 race rounds with 4,000 submissions, 288 restriction checks and 1,028 scheduler checks. Each emulator passed 91 instrumentation tests, including 58 field tests. Seven new tests cover hex encoding, shared capability inputs, adaptive allocation, report mode, unknown thermal state, manual form lifecycle and paired read costs.

Verified the workflow artifact digests, all 160 archived source files, v2 signature report, manifest identity, APK input hashes on both emulators, per-suite hashes and test counts, and the final bundle checksum list. APK size increased by 1,276 bytes over LensCheck. The [F10 audit](F10_FULL_AUDIT.md) remains the risk register.

No real POCO API 37 run, full steady-gameplay measurement, live foreground or media qualification, exact system restoration, or FPS improvement is established. The goals remain combined steady PSS below 35 MiB and CPU below 0.1% of one core. These emulator probes cannot qualify either goal. Cleanup, restriction and restore remain disabled. No privileged changes merged to main.

See the [phone guide](PHASE_F.md) for the optional local test. No pairing, game or Shizuku is required for that test.
