# LensLog field review

## Phase F10 · Brick F7 LensLog

28 December 2026, 18:20 SGT. **Release blocked.** The read-only app comparison now explains missing counters, retains partial results and saves the latest five redacted checks by default. Open **History → View saved comparisons** to copy the JSON later. [Phone guide](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F10_LOG_VERIFICATION.md)

- [Source 27927c0062](https://github.com/hellonenermy1/Brick-F7Booster/commit/27927c00626b6dbbb3c80c9c97e075570d613bd8) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52273483709) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52273483814) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52273483814/artifacts/18041872061)
- Brick-F7Booster-PhaseF-LensLog.apk · 507,645 bytes · SHA-256 `177e3a834e403d2b1338bd4cf30210fecf9f24eb3904d0cc6e2e905f5b974f0e`
- 76 instrumentation tests passed on each of API 33 and 35. Separate debug installation with its own pairing. Physical LensLog verification pending.

## Reason for the change

The LensPlus user saw a mixture of errors and zeros, and left before copying the report. The exact cause is unknown. The prior app grouped missing readings together. The new build provides evidence for diagnosing the next occurrence without requiring an immediate export.

## Behavior and limits

- A stable pair with no CPU tick increase requests a longer final gap (1100 ms instead of 550 ms) when time allows. Zero ticks can reflect idle time or timer resolution. They do not prove a frozen app.
- When the first interval is unusable and the second is valid, one additional reading can complete two consecutive intervals. The reader skips that retry when less than 1300 ms remain. Existing shell timeout, ownership and scope checks remain in force. Do not retry authorization failures.
- A single usable interval stays visible as a partial measurement and is excluded from ranking. A changed PID, changed start tick, unsupported counter, absent process, unavailable access, timing issue and scan limit have distinct indicators. The app cannot reliably distinguish every OS denial from a process exiting during collection.
- A failed identity or protection check blocks its row. Invalid identities are skipped during collection. A failed transport, cancellation, expired scan or user switch still discards the overall result. A row is never eligible for cleanup.
- Completed summaries are stored in private app preferences. History keeps up to five newest entries with save times and redacted metrics. Package names, UID, PID, raw shell output and local review text are excluded. Saving can be disabled and the stored list erased separately. Saved entries cannot grant authority or replace fresh readings.
- The app remains user-triggered. Conditional extra reads may cost more time. The build does not establish lower monitoring overhead or gameplay improvement.

## Verification and blockers

Both emulator suites first caught a history display mismatch in [the earlier build](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52272515282). The copied text omitted the saved entry wrapper. The fix renders the complete JSON array and the regression test now parses it, checks the timestamp and quality label, and verifies redaction.

The six new device tests cover zero ticks and sampling delay, missing and hidden observations, retry eligibility and partial results, error classification, isolation of a failed row, history bounds and opt-out. Host review additionally checked mixed zero, partial and hidden rows and rejected seven inconsistent reports. The exact master trace, JVM safety suite, Android lint, APK signature and both emulator runs passed. The archived source matched the tracked files. Both installed APK hashes matched the delivered binary. The Drive copy was verified by SHA-256.

Application com.brick.f7booster.lenslog · 10025 · debug certificate SHA-256 `de9fdb6f171ff1618694011a4b4aaf66b7a1c996b8a36a04176443da865e7d22`

HyperOS behavior, combined steady overhead, independent foreground checks, protection continuity, benchmark results, production signing and transaction recovery remain open. No live cleanup, restriction or restoration path was enabled. Main received a documentation update only.

Short emulator runs averaged 35.90 MiB (hardware) and 37.71 MiB (software) on API 33, and 38.89 and 41.13 MiB respectively on API 35. All exceeded 35 MiB. These are visible instrumented process measurements, with no evidence of a sustained gaming improvement.
