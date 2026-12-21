# F9 verification and release decision

## Phase F9 · Brick F7 Gauge

21 December 2026, 13:55 SGT. **Release blocked.** Private read-only diagnostic build. Select **Start or stop 20-second memory check**, wait for three samples and tap **Run phone check**. No pairing or game required. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F9_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source 32de65263f](https://github.com/hellonenermy1/Brick-F7Booster/commit/32de65263f713fa9a88629d1580a660a29ca4883) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50737986206) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50737986215) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50737986215/artifacts/17411546140)
- Brick-F7Booster-PhaseF-Gauge.apk · 474,681 bytes · SHA-256 `718b55f21585f983f469cae35638944fefa814015f964c1ab337f87d90078f6a`
- 60 checks passed per emulator on API 33 and 35. Both rendering modes tested. 21 December 2026, 14:23 SGT. POCO quick check complete. Visible app memory averaged 38.91 MiB, down 56.8% from F8. Process CPU averaged 2.36% of one core over 20.107 seconds. Combined steady overhead remains unverified. Existing installations stay separate.

## Why this build exists

The previous POCO report averaged about 90 MiB of visible app PSS and showed a large difference between CPU intervals. It had no main-thread or per-reading breakdown. Gauge measures the process and main thread between completions, plus CPU time spent in the worker measurement itself for each reading. It also records the actual window renderer and reported graphics memory. These overlapping measurements do not establish a cause by themselves. See [Android Debug](https://developer.android.com/reference/android/os/Debug#threadCpuTimeNanos()) and [hardware acceleration](https://developer.android.com/develop/ui/views/graphics/hardware-accel).

The diagnostic activity defaults to software drawing for this experiment. The Settings switch recreates that window and clears the transient series. Game and system rendering settings are untouched. Compare both modes under controlled conditions before choosing a permanent default. Some allocations can survive switching.

MonitorRun separates sampling policy and lifetime from view code. The activity still owns scheduling and visibility. The short check avoids unused pressure reads and detailed string formatting. It keeps memory, thermal, deadline, focus and screen guards. It uses the application context and has no background component. The full phone snapshot retains detailed sources. The summary reports elapsed-time-weighted process CPU only for complete interval coverage. Missing values stay unknown.

Foreground service type declarations add conservative vetoes for phone calls, location, playback, synchronization, connected devices, capture and projection. A declared capability does not establish that it is active. There is no new permission, cross-profile operation, intervention backend or shell command.

## Verification

The core safety, recovery, scheduling and manifest suites and exact specification trace passed. Android instrumentation tested both modes with package invalidation and recreation. Additional tests cover stale runs, CPU arithmetic, pressure, expiry, invalid thread times and role protections. Checked the tested binary against the package, archived sources and raw emulator results. Each comparison line below lists API, renderer, mean PSS in MiB, process percentages relative to one core, graphics KiB, main-thread percentages relative to one core and sampler worker nanoseconds.

```
COMPARE 33 HARDWARE 35.15 [1.577, 1.149] [0, 0, 0] [0.3713692553403873, 0.16956167216062332] [10961526, 9629177, 9633738]
COMPARE 33 SOFTWARE 35.81 [1.358, 0.28] [0, 0, 0] [1.058183235147279, 0.1447611821086262] [11047552, 10246136, 9390499]
COMPARE 35 HARDWARE 38.55 [5.058, 1.083] [0, 0, 0] [0.17226554273883465, 0.11906228628230617] [13974917, 13603168, 13167805]
COMPARE 35 SOFTWARE 39.42 [0.698, 0.21] [0, 0, 0] [0.4568537110933759, 0.031115720131749677] [13931683, 12961968, 12864286]
```

Software drawing recorded lower whole-process CPU in both intervals on each emulator, but higher first-interval UI CPU and slightly higher mean PSS. All four means exceeded 35 MiB. These are single short emulator runs. Test instrumentation shares the process. Order and warm-up can affect measurements. A zero graphics counter is inconclusive. The POCO's previous first-interval CPU spike remains unexplained. Physical combined memory and CPU, arbitrary package attribution, exclusive foreground, protected service continuity, recovery, signing and gameplay performance remain unverified. Keep issue #2 open. No privileged code merged to main.

- Package com.brick.f7booster.gauge version 10022
- Certificate SHA-256 `82b23a19182c5ec4ccaccf605400038030121efebac9209f84dee0cf0a90fe6c`
- Source SHA-256 `cd4da09b8d190309a1cce5a01c89e1e03fc8a6d73cc622cced92b14847063909`
- Verified package SHA-256 `21f9314d1fda99b5659f12ac50712309c58c934909d941c5f05b16851ba5c6d6`

## POCO field review · 21 December 2026, 14:23 SGT

The reported APK and signer hashes match build 10022. The quick check finished with three software-rendered samples and zero package events. Wireless ADB returned a read-only user 0 snapshot under shell UID 2000. CPU and memory pressure access was denied. The earlier system CPU reading covers 340 ms and cannot be attributed to Gauge.

| Visible diagnostic | F8 | F9 |
|---|---:|---:|
| Mean app PSS across three samples | 90.06 MiB | 38.91 MiB |
| Process CPU, first interval | 10.798% | 4.061% |
| Process CPU, second interval | 0.813% | 0.666% |
| Process CPU, weighted by elapsed time | 5.804% | 2.362% |

CPU percentages use one core. F9 intervals lasted 10.046 and 10.061 seconds. Main-thread CPU was 3.376% and 0.196%, already included in process CPU. The main thread accounted for 83.1% of first-interval CPU time. Profile that thread before attributing the spike to sampling or drawing. F9 PSS ranged from 39,808 to 39,863 KiB. The separate 42,346 KiB phone check falls outside that window.

The two short runs cannot isolate renderer effects or establish sustained combined costs below 35 MiB and 0.1% of one core. No frame performance conclusion follows. All 20 manual cases remain untested. Cross-profile actions, cleanup, restriction and restore stayed disabled. Keep release blocked pending overhead, foreground, per-app attribution, protection and recovery evidence.
