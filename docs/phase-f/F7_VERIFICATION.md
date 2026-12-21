# F7 verification and release decision

## Phase F7 · Brick F7 Pulse

21 December 2026, 13:01 SGT. **Release blocked.** Private read-only build for the POCO F7. Pulse checks system CPU counters separately from pressure stalls, reports Android RAM headroom and breaks down app memory. It never closes or restricts apps. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F7_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source 90b935c45f](https://github.com/hellonenermy1/Brick-F7Booster/commit/90b935c45f6b815716790781a834ad2069c8e416) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50731377348) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50731377396) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50731377396/artifacts/17409305740)
- Brick-F7Booster-PhaseF-Pulse.apk · 461,221 bytes · SHA-256 `42d6d9887adb5fbfe7ed404dea77775d3fcf9fdc709a3d1b3851c40ae766f1d3`
- 47 checks passed per emulator on API 33 and 35. Physical Pulse results pending. Local checks work without pairing. Wireless measurements require pairing in this separate installation.

## Rationale

The F6 user report showed access denied for CPU and memory pressure. Pulse preserves these results. A separate fixed read of the aggregate CPU row in /proc/stat estimates busy time over a short interval. The denominator includes user, nice, system, idle, I/O wait, IRQ, soft IRQ and steal. The numerator excludes idle, I/O wait and steal. Guest fields are excluded from both sums. The interval uses elapsed time between read completions, including transport latency. It is approximate. Regressing fields including I/O wait, out-of-range intervals, malformed or stationary data yield no estimate. The reader accepts no user command. Aggregate CPU cannot identify a package or prove a bottleneck. CPU pressure is still a separate signal.

Android available bytes, lowMemory and the OS threshold provide an independent headroom indicator. Critical free RAM takes precedence. The existing intervention policy is unchanged. The visible monitor exports at most 12 recent app PSS readings in order, with null for missing samples. Phone checks include a Debug.MemoryInfo app breakdown if available. Categories describe memory accounting, not recoverable RAM. Inactive secondary tab views are released and a stopped activity discards transient report text and monitor history. Combined steady PSS and any actual savings remain unknown.

See the [Linux proc reference](https://docs.kernel.org/filesystems/proc.html), [Android memory thresholds](https://developer.android.com/reference/android/app/ActivityManager.MemoryInfo) and [Android process memory summary](https://developer.android.com/reference/android/os/Debug.MemoryInfo).

## Safety and tests

Positive observations of foreground services, perceptible processes, social or maps categories veto a candidate. Missing process visibility never proves inactivity. No foreground exclusivity is inferred. A refused in-memory hint gets a single lookup for a different local port. No automatic retry on trust failure. The existing five-second socket cap applies per attempt. Discovery and retries can exceed the end-to-end target. No permissions added. Primary-user scope and stricter multi-profile intervention gates remain intact.

Local Java and Python suites, master traceability and both Actions workflows passed. An additional deterministic local check exercised 10,000 CPU tick windows and 10,000 rollbacks. Six new Android tests cover CPU arithmetic, invalid inputs, independent pressure status, RAM thresholds, sample ordering and protection. Verification compared archived sources, package checksums, signed APK, installed test digests and raw reports. API 33 and 35 reported single app-only PSS samples of 35,465 and 36,918 KiB respectively. The latter exceeds the 35 MiB target. Both returned all seven memory categories and the OS threshold. The emulator controls do not establish HyperOS access. No raw phone report is published.

## Open gates

Confirm CPU availability, memory costs, service visibility and reconnection on the physical device. Independent foreground evidence, protected app continuity, permission changes, restoration and controlled performance testing remain unresolved. Keep issue #2 open. Main contains progress only.

- Package com.brick.f7booster.pulse version 10020
- Certificate SHA-256 `a36024ab9ad2d6fb3ef204361d6b06dac3cf47a7e1ca46e2936c32bd1e3ce017`
- Source SHA-256 `874ed0d7369b44771e531afd05a52d91908f3cd441921e84aec9c4d35b4c723e`
- Verified package SHA-256 `e7eb72f575c77949f613f29d3a20f3441dd3a319a7586901d939af16c286279d`

## Field follow-up · 21 December 2026, 13:06 SGT

The supplied report matches the tested APK and signing certificate digests. Offline review of transcribed fields returned BLOCKED. The closed user 0 shell snapshot was 646 ms old. CPU busy time across cores was 49.8% over 365 ms. This confirms the alternative counter worked once. There is no evidence of sustained contention or any particular app causing it. CPU and memory pressure remained denied. The I/O pressure source was readable. Of 23 capabilities, 15 were supported, two denied and six unverified.

Android reported 4.97 GiB available, above the 216 MiB threshold, with no low-memory flag and normal thermal state. The seven app memory categories sum to the 90.25 MiB single PSS sample. Graphics was the largest at 30.41 MiB. The empty visible monitor array precludes any steady estimate. No game performance or causal memory saving is inferred.

Code review showed a 180-second interval when PSS reaches 35 MiB, so the previous two-minute instructions cannot guarantee a second sample. The first sample is requested immediately. Starting another run or stopping the activity clears history. The report cannot determine why this particular array was empty. Collect by displayed count and export directly from the monitor. No repeat wireless check needed for this memory question. All 20 manual cases are untested. Issue #2 remains open. Documentation only.

## Second field check · 21 December 2026, 13:13 SGT

The reported app digest and certificate match the packaged Pulse build. Another closed wireless read recorded 48.6% aggregate CPU over 358 ms. The phone reported normal thermal status, 4.47 GiB available and no low-memory flag. The local scan took 36 ms. CPU and memory pressure access remained denied.

The monitor screenshot showed one valid app sample at 103.7 MiB. Roughly five minutes later, the phone check reported 78.3 MiB. All seven categories sum to the reported PSS, with graphics largest at 28.9 MiB. These are separate observations. The second export again contained no monitor samples. Those observations cannot establish steady usage, a leak, or a performance gain. The precise event that cleared the buffer is unknown.

Before requesting another timed test, verify sample retention through activity stops, recreation, wireless inspection and report capture. Distinguish missing history from monitor inactivity. Keep the buffer bounded and transient. No raw device data attached. Read-only gate unchanged.
