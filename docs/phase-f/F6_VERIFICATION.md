# F6 verification and release decision

## Phase F6 · Brick F7 Meter

21 December 2026, 12:28 SGT. **Release blocked.** Private diagnostic APK. A successful F5 read exposed inconsistent reporting between the wireless results and exported pressure table. Meter uses one timestamped snapshot for both views, distinguishes saved pairing from live access and shows app memory over recent samples. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F6_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source f6c6125424](https://github.com/hellonenermy1/Brick-F7Booster/commit/f6c612542435ef5bb1b98717cd93abbf51b0b9ba) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50727197974) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50727197984) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50727197984/artifacts/17407371796)
- Brick-F7Booster-PhaseF-Meter.apk · 454,237 bytes · SHA-256 `f753f83c700db03e3e7cd6abc2bcb6fe3f070208cfcb90ba6b30334e20df13f7`
- 41 tests passed per emulator on API 33 and 35. Physical F6 results pending. The separate installation requires its own pairing. Keep existing installations intact.

## Field finding and correction

A matching F5 phone report recorded valid I/O pressure in the shell results but marked the corresponding table row unverified. F5 only updated the three transport and identity rows. CPU and memory pressure failures did not retain a reason. No raw device report, port or pairing code is committed.

F6 constructs a typed snapshot instead of parsing UI text. The display table and JSON use the original observation time for all six wireless rows. A 60-second expiry applies to those rows only. Other capability readings retain their five-second limit. System pressure describes stalls, never app attribution or CPU utilization. Missing files, explicit access errors, empty, oversized and unfamiliar responses are distinct. Unknown remains absent. Local ActivityManager memory is separate from shell meminfo. The diagnostic overlay never enters the runtime capability registry.

## Connection and overhead

The pairing flag records this installation's history. A user-initiated repeat check can reuse the recently verified connection port in activity memory for five minutes if occupied. Occupancy gives no authority. Every check still requires loopback TLS, daemon continuity after first use, shell UID and primary user verification. Re-pairing resets the hint. A failed hint is consumed, so another tap uses discovery. No background reconnect loop. Discovery can take up to 9.5 seconds separately from the five-second socket timeout. Total tap-to-result latency remains outside the desired five-second scan budget.

Secondary tabs are built on first use. Inventory references are dropped when leaving Protect or stopping the activity. Shell decoding avoids rebuilding output on partial lines and reads at most 16 KiB per response. The existing adaptive visible monitor keeps a 12-entry range including the count of unavailable readings. It adds no sampling timer. F6 emulator field checks reported 34,784 KiB on API 33 and 35,326 KiB on API 35, each one app-only sample. A single F5 app PSS sample exceeded the 35 MiB goal. F6 steady combined overhead, battery impact and improvement on HyperOS remain unmeasured.

## Verification and blockers

On API 35 the first emulator job (156533450125) timed out waiting for initial activity focus before showing the test dialog. The failed job was retried with identical APKs and assertions. Treat the initial timeout as unresolved intermittent behavior. The first build failed Android lint on concatenated monitor text. A formatted string resource fixed it without suppressing lint. Local Java and Python suites and both final Actions workflows passed. Coverage includes 2,188 foundation assertions, 500 concurrency rounds, 288 recovery checks, 1,028 scheduler checks, master traceability, wireless age limits, pressure consistency, stale port hints, missing samples, notification replay, synthetic pairing, interruption and recovery. Artifact checks covered source equality, hashes, signed APK identity, emulator installation, raw reports, dependency and native inventory and absence of fixture command markers in the app DEX. Synthetic pairing does not prove phone discovery.

F6 needs physical validation of discovery, repeated connections, pressure availability and resource use. The 20 manual checks, protected service continuity, exact restoration, independent review and performance evidence remain open. Keep #2 open. No cleanup, restrictions, restoration or cross-profile actions. No privileged code merged to main.

- Package com.brick.f7booster.meter version 10019
- Certificate SHA-256 `8b62c7529e75f2fc0a1358e9af0c7bf96c430af9025a01e1642451a1a228d418`
- Source SHA-256 `e9ead50eda5568460d0d19cedcdeb4553e9b109d87efd92ba3218f48082e51d2`
- Verified package SHA-256 `f7b66342c006cac7bf499d91f78719d641801459222cd151eafba938f737b5c0`

## Field follow-up · 21 December 2026, 12:48 SGT

The supplied POCO report matched the packaged APK digest and signing certificate. Offline triage of the transcribed fields returned BLOCKED. The report showed a closed loopback TLS snapshot for user 0 and shell UID 2000, 2.887 seconds old at export. This confirms one read. The discovery path and repeat connections remain untested.

The shell and capability rows now agree on all three pressure readings. I/O some and full avg10 were 0.03% and 0.02%. The CPU and memory pressure reads returned access denied. Keep those readings unknown and preserve normal system protections. Available RAM remained readable. Of 23 capabilities, 14 were supported, two denied and seven unverified.

One app-only PSS sample was 87.9 MiB, above the combined steady target of 35 MiB. The earlier F5 single sample was 101.3 MiB. The samples were uncontrolled, so no reduction is established. The local scan took 32 ms. Future measurements should distinguish UI and wireless setup from steady monitoring. The journal was empty, cross-profile actions disabled and all 20 manual observations untested. Issue #2 stays open. No app changes or release authorization.
