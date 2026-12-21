# F10 verification and release decision

## Phase F10 · Brick F7 Lens

21 December 2026, 14:45 SGT. **Release blocked.** Private read-only build. After pairing, use **Preview one app · CPU and cleanup**. Choose a recently opened app and use **Run phone check** within 60 seconds. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F10_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source a70e76376a](https://github.com/hellonenermy1/Brick-F7Booster/commit/a70e76376a8b2cc81c3acfd347a943727275b270) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50744425419) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50744425404) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50744425404/artifacts/17413069988)
- Brick-F7Booster-PhaseF-Lens.apk · 485,629 bytes · SHA-256 `4cfbd434311ed3a15d1877ec995e812ca2d3a25e19c29b2abcd4467d7933a16e`
- 66 instrumentation checks passed on each of API 33 and 35. The POCO wireless preview on 21 December 2026 at 14:56 SGT observed three stable processes in one background sample. Cleanup stayed disabled. F10 uses a separate app ID and needs its own pairing.

## Why this build exists

Gauge measured system load and its own overhead. Neither can identify whether another app used CPU. Lens introduces an explicit single-app check. There is no automatic scan, process intervention, new permission or change to game settings.

## Review of changes

- Resolve the main-space installation and compare the signer, install time, UID and package before and after observation. Reject ambiguous UID ownership. This read path does not relax the stricter intervention profile gate.
- Count up to twelve visible processes for one UID. Compare PID and start ticks, then add user and kernel tick deltas for matching sets. Convert with the local clock tick rate and elapsed window. Percentages refer to one core and can exceed 100. Isolated processes, short-lived tasks between reads and processes hidden by Android can escape observation.
- Reject changed process sets, duplicate PIDs, reversed counters, malformed output, invalid clock rates, windows outside 400–2500 ms and implausible totals. Missing readings omit the numeric value. A zero indicates no ticks advanced at the available resolution.
- Compare two UID states and look for a positive user 0 focus match. Add vetoes for visible apps and active service hints. Keep existing personal, role, service and game protections. A cached hint cannot establish that every process is cached. No focus match can establish exclusivity by itself.
- Display the reason locally. Export only state categories, focus observation, CPU status, optional timing, count and percentage, and a fixed false cleanup decision. No target package, UID, PID or signer enters the preview JSON.
- Reduce picker text allocations and avoid progress text changes between short-check samples. Ignore expired resolutions, lost service results and invalid discovery ports. The effect on physical overhead and connection reliability remains unmeasured.

## Audit and open work

The initial Android compilation exposed an ambiguous Identity import. The reader now names the core type explicitly. The exact master trace, JVM safety suites, Android build and lint, disposable controls and emulator suites were checked. Six additional tests per emulator cover stable counters, discontinuities, state parsing, privacy, UID boundaries and reading the running fixture through Android shell. Separate Bash and Dash fixtures verified field indexing with unusual process names, PID and owner rejection, limits, empty sets and truncation.

The device test uses instrumentation shell access. The full Lens wireless path, secondary-profile isolation on HyperOS, protected-app continuity, measurement accuracy under load, steady combined cost, recovery and frame performance still need physical evidence. API 35 restriction rehearsal remains disabled. Issue #2 stays open. No write authority or production signing introduced.

- Package com.brick.f7booster.lens version 10023
- Certificate SHA-256 `7e81232819e7d5496b48b3cb889069f2c9ff7a299da21dee02a0d9cd6a486d89`
- Source archive SHA-256 `1d5f2f32bab5d7fd25a26139a6887056cac8e7780939a118b926e2299519a1fc`
- Verification bundle SHA-256 `0220878135ec84931d754e268434e080e167d461555def63b89972d9a0d2b69d`

## Test execution notes

Two earlier emulator jobs ran beyond the baseline while the new shell test kept its input open until output EOF. Their results are excluded. The final test closes input first with a 15-second test timeout. Both final jobs completed. App entries outside META-INF matched the preceding build byte for byte. The final APK hash matched both emulator input digests and the private Drive copy.

Visible app mean PSS was 35.64 MiB with hardware drawing and 36.39 MiB with software drawing on API 33. API 35 recorded 36.31 and 40.19 MiB respectively. All four short runs exceeded 35 MiB. Instrumentation shares the process and these figures cannot establish gameplay resource use.

## POCO quick check · reviewed 21 December 2026, 14:49 SGT

Reported APK and certificate hashes matched Lens 10023. Three software-rendered samples over 20.122 seconds averaged 37.28 MiB PSS. Time-weighted process CPU was 2.31% of one core. Gauge measured 38.91 MiB and 2.36% in a separate short run. This comparison cannot establish a sustained improvement. The separate phone check recorded 43.33 MiB and an 80 ms scan.

The report followed the last quick sample by 87.194 seconds. No shell snapshot or app preview was attached. Shell evidence expires after 60 seconds and is cleared when the activity stops. The preview time and pairing state are unknown, so expiry cannot be established. Repeat only the preview and export immediately without leaving Lens. No intervention, game performance or protection continuity qualified. Release remains blocked.

## POCO wireless preview · 21 December 2026, 14:56 SGT

The follow-up supplied the missing preview. The reported build, APK and signer match Lens 10023. The read-only loopback TLS snapshot was 17.195 seconds old at export. Shell UID 2000 read user 0 with two visible profiles and cross-profile actions disabled.

Both UID observations were BACKGROUND. Three stable processes used approximately 10 ms of CPU in 926 ms, or 1.08% of one core. No positive focus match was reported. The preview returned wouldClose=false. The redacted report cannot establish target identity, exclusive foreground, cached-only status or the exact protection reason. The separate 36.17% system CPU sample covers 356 ms across cores. CPU and memory PSI remained denied.

The original quick-check timestamps were reused. The separate 62.60 MiB Lens PSS reading does not establish steady cost. All 20 manual cases remain untested. Release stays blocked. No further repeat of this single-app check is needed.
