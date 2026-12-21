# F8 verification and release decision

## Phase F8 · Brick F7 Scope

21 December 2026, 13:37 SGT. **Release blocked.** Private read-only build. On Home choose **Start or stop 20-second memory check**. Wait for completion and tap **Run phone check**. No pairing or game required. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F8_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source 6c5e6f6a06](https://github.com/hellonenermy1/Brick-F7Booster/commit/6c5e6f6a064240dcef8a630e0485cd508b14aec9) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50735815244) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50735815262) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50735815262/artifacts/17410312927)
- Brick-F7Booster-PhaseF-Scope.apk · 469,257 bytes · SHA-256 `961f451eaf7b8c42e66d4c8f75eb4c78e0500c1fb16ff7469744ff201de2c245`
- 54 checks passed per emulator on API 33 and 35. Physical Scope results pending. Existing installations stay separate. The optional wireless features require their own pairing.

## Field problem and change

Two Pulse exports had empty monitor series even though a phone screenshot showed one valid sample. The old activity discarded readings on stop and before a replacement run produced data. The precise phone event remains unknown. Scope keeps only the latest 12 numeric samples in an application-owned buffer. A new run replaces the series on its first accepted sample. Stale callbacks are rejected. Losing focus cancels sampling. Completed observations survive activity stop and recreation within the same process. They carry no live shell access and cannot authorize a change.

Process death and Clear monitor samples discard the buffer. Expiration is checked on access after ten minutes without a sample. There is no idle timer or disk write for the short check. The optional longer adaptive game history is separate. A previously exported document is unaffected by clearing the buffer.

## First test failure and correction

The first [Android run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50734003830) stopped early on both emulators. That build did not log a stop cause. Review found that unrelated package changes could cancel a process-only check. The revised receiver still invalidates package, game, runtime and wireless evidence but permits the short local check to continue. Screen, profile, focus, thermal and sample validity checks still stop it. Reports include a stop reason and a capped package event count with no package names.

Both final emulators completed a real three-reading run with an injected package-change callback and retained the series through activity recreation. This verifies the corrected path without identifying the original interruption conclusively. Separate single app PSS snapshots measured 39,028 KiB on API 33 and 41,981 KiB on API 35. Both exceed the 35 MiB target. Neither measures the combined steady cost on a POCO.

## Measurement

A local check schedules three readings with ten seconds between completions and the next request. Scheduling and device work can extend the total beyond 20 seconds. Thermal, missing PSS, critical memory, low-memory or window interruptions can stop it early. The adaptive monitor retains the longer backoff. Run phone check takes an additional point-in-time snapshot separate from these readings.

The JSON records PSS in KiB, monotonic timestamps, run type and status. Process CPU is 100 times the change in Android Process.getElapsedCpuTime divided by the elapsed milliseconds between samples. One core is 100%. Invalid intervals and regressing counters produce null. CPU includes the diagnostic workload and UI of this process. This does not measure arbitrary installed apps, shell overhead, system services or steady gameplay cost. The reviewer checks sample bounds, time order, completion, CPU interval count and numeric validity.

## Protections and verification

Service declarations for VPN, notification listeners, accessibility, keyboards, autofill and in-call services add protection only. Missing declarations cannot clear a role. No permission or wireless command was added. Inventory now reuses the existing certificate encoder to avoid per-byte formatting. Memory improvements are unmeasured.

The local suites, master traceability, JVM and Android workflows passed. Seven new device tests exercise cancellation, expiry, clearing, one-core CPU arithmetic, invalid timing, service protections, sample ordering and the actual short check followed by activity recreation and report generation with a synthetic wireless snapshot. The emulator test calls the report builder directly. It does not establish real wireless discovery, file picker behavior or HyperOS lifecycle behavior. The source archive, package digests, signing details, emulator APKs and raw reports were compared.

Keep #2 and release blocked. The physical memory target, background CPU attribution, exclusive foreground, protected-service continuity, exact recovery and performance qualification remain open. No cleanup or restriction is active. Main receives documentation only.

- Package com.brick.f7booster.scope version 10021
- Certificate SHA-256 `235ad1c9225533a680545b205313e9c5c737673f9a7e45771b9b85a9d9411c78`
- Source SHA-256 `440bba93e2cc4f2f519325c798250e8e102e3055267e0b351bfdcd9dca0cfda0`
- Verified package SHA-256 `b2c064e089600ab7f45aafc7c0f2884c672188e0fe9c35aad8039f7e1d7053ef`

## POCO field check · 21 December 2026, 13:43 SGT

The supplied APK and signer digests match the packaged Scope build. The pasted report ends inside the last window field. This review covers complete fields only. No full JSON validation is claimed.

The quick check finished with three app PSS readings of 89.58, 90.28 and 90.31 MiB over 20.157 seconds. Their arithmetic mean was 90.06 MiB. Scope recorded no package changes during this run. This verifies one successful series export on the phone. It does not exercise activity recreation or package invalidation on the phone.

The two intervals were 10.076 and 10.081 seconds. The reported process percentages correspond to 1,088 and 82 ms of process CPU time, or 5.80% of one core over both intervals. The reason for the higher first interval is unknown. The earlier 57.4% aggregate reading spans 355 ms across cores and is separate. The individual phone check measured 90.95 MiB, with components summing exactly to that sample. Graphics and system were the largest categories. Android reported normal thermal state and no low-memory flag.

The short visible run exceeds both numerical overhead goals. It cannot establish combined steady gameplay overhead, a leak or a performance gain. Prioritize isolating warm-up and UI costs before requesting further timed tests. All 20 manual observations remain untested. Writes and release stay blocked. Documentation only.
