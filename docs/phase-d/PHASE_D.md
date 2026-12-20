# Phase D · Visible diagnostics and benchmark protocol

20 December 2026 SGT. Master sections 07, 08, 11, 13, 14, 15 and 17. The phone remains read-only. Only use the diagnostics APK on a clean test installation. Debug certificates can change. Preserve prior app data and verify recovery before any migration.

## Monitor

Tap Start or stop adaptive pressure monitoring. The first scan is immediate. Another diagnostic task, focus loss, a covered window, screen lock, cancellation or leaving the activity terminates the monitor. No wake lock, background service, trace, network request or per-app query. Memory comes from ActivityManager. Local PSI some/full avg10 represents stall time. Unavailable sources stay unknown. Clock values use elapsed realtime. PSS is process-wide, CPU is worker-only. No FPS, GPU, culprit or battery inference.

- Normal 60 s. Two consistent CPU or memory pressure readings allow 30 s. Two quiet readings allow 120 s. The optional Endurance policy doubles these intervals up to 180 s. The current screen runs normal mode.
- A moderate reading or overhead warning backs off to 180 s. Live warming stops the monitor. Severe, unknown thermal status or less than 0.8 GiB available stops scans. A slow scan above two seconds, PSS at least 35 MiB, missing cost data or worker cost projecting to at least 0.1% of one core triggers backoff.
- Five seconds includes waiting in the worker queue. Check budget before reads, interrupt on timeout and discard late results. An Android framework call in progress cannot be guaranteed to return immediately. No additional shell process is started. No unverified per-package ranking or mutation. GPU, network latency, game caps and unrelated system service costs remain unknown.

## Test protocol

Run sh core/run-tests.sh with JDK 17 and python3 tools/test_paired_frames.py. The emulator compares a thermal read against that read plus the actual monitor and formatting on the instrumentation thread. Five alternating pairs per API, no discarded samples. Raw f7_cost columns are pair, position, enabled, elapsed ns, thread CPU ns, process PSS KiB and thermal status. Minus one marks missing data. This includes the instrumented process and excludes system server. It is a local overhead experiment only.

For a separate controlled physical test run python3 tools/paired_frames.py runs.json. Input is a JSON list. See tools/test_paired_frames.py for a synthetic example and MATCH in tools/paired_frames.py for required matching fields. Use independent verified presentation intervals in milliseconds, with validated layer and renderer. Never convert refresh rate to FPS. Record the actual event counts and available telemetry, annotate missing coverage. Do not log private data.

Use five or more pairs per baseline, cpu, memory, mixed and long scenario. Keep replay, background workload, Game Turbo, case, settings, brightness, network, battery, room and starting thermal state matched. Cool down before each arm. Alternate AB and BA, A baseline and B test. Keep durations within 2%, long runs 30–60 minutes. Stop on unsafe heat or interruptions. Never discard inconvenient results. Set protection_ok, recovery_ok, battery_ok and thermal_ok only after manual verification. Match native GPU settings independently. No release decision is automated.

The analyzer reports FPS as reciprocal of mean interval, nearest-rank p95 and p99, median, and 1% low as reciprocal of the mean slowest ceiling 1%. Within-pair changes use B relative to A. Median absolute deviation and range show spread. Flag median baseline FPS loss over 2% or p95 increase over 5%. A 5% p95 reduction or 1% low improvement is a contention target only. Physical traces, protected-app continuity, recovery, power, combined process costs and HyperOS validation remain outstanding.
