# F13 · Brick F7 Scout

28 December 2026, 23:17 SGT. **Release blocked.** Read-only cleanup assessment for build 10029, private debug package `com.brick.f7booster.scout`. Automatic cleanup remains unimplemented in the phone app. No release authorization or privileged merge.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/2ccd7e3ff0512a0413de8d147eaaf47caf502a2c) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52322677175) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52322677172) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52322677172/artifacts/18062582245)

Brick-F7Booster-PhaseF-Scout.apk · 531,561 bytes · SHA-256 `9c3c3a58f122fed209d9773a8b3b4e015936ba860f64320228ef48daec339673`

Debug certificate SHA-256 `b66abf056fc5cf330c1d829c89e14a714d06de413052a543dd94ed26bf223945`

## What changed

The previous comparison put a weighted per-app CPU average next to a separate system pressure snapshot. A single interval could dominate the average. The two measurements alone could not establish that app activity and system load persisted together. Section 08 of the [audited specification](../spec/F7_Booster_V1_Master_Specification_Audited.txt) proposes two observations, app CPU of at least 8% relative to one core and system utilization of at least 75% across cores. These are experimental screening thresholds.

Scout reads the first aggregate line of /proc/stat directly after each selected UID observation in the same shell request. Each app has its own pair of intervals. The reader uses a midpoint timestamp per request. System pairing is discarded for requests longer than 150 ms, a conservative timing choice. Paired intervals must be 400–2,000 ms. Reads are sequential. These data cannot establish exact simultaneity or exclusive game presence.

The separate system snapshot remains for context. The new comparison does not substitute an unrelated PSI reading, RAM amount or RSS for a missing system interval. Process churn, unsupported counters and implausible timing keep incomplete rows unranked. A retry uses the same three observations for both series. Positive protections from all observations remain effective.

| App evidence | Paired system CPU | Interpretation |
| --- | --- | --- |
| Missing interval | Any | Incomplete |
| Both below 8% | Any | Below the app threshold |
| Only one at or above 8% | Any | Single spike |
| Both at or above 8% | Missing or invalid | Repeated app activity, system load unconfirmed |
| Both at or above 8% | Zero or one interval at or above 75% | Repeated contention unconfirmed |
| Both at or above 8% | Both at or above 75% | Two overlaps, cause unknown |

Every row still has wouldClose false. A protected app always stays protected. Cached hints are reported separately from confirmed cached-only status. Selecting a row for inspection grants no cleanup permission. The device guard and role checks from [F12](F12_VERIFICATION.md) still apply.

## Operational limits

- The app checks interactive state, lock status, thermal state, low-memory flag and available RAM before the scan, at round boundaries and after review. An unavailable check, moderate or worse heat, screen lock, inactive screen, low-memory flag or available RAM below 858,993,460 bytes pauses the comparison. A pause is shown separately from port discovery failures.
- The five-second wireless request deadline, maximum three selected UIDs, process count cap, one conditional retry and user-0 checks remain. Discovery is separate. Extra CPU reads and guard checks add cost that must be measured on the POCO.
- The history and report format adds a CPU pattern and an optional pair of system percentages. The offline validator independently recomputes the pattern. Raw system counters, process identifiers and package names are excluded from these rows. No new permissions.
- See the [phone guide](PHASE_F.md). Scout installs separately and requires its own pairing. A game is unnecessary for comparison. A prior report cannot be treated as fresh approval.

## Verification

The master trace check passed for all 19 sections, 24 findings and 64 retained paragraphs. JVM tests include 2,188 assertions, 500 race rounds with 4,000 submissions, 288 restriction checks and 1,028 scheduler checks. Build and lint passed.

API 33 and 35 each passed 113 instrumentation tests, including 11 new assessment tests. Coverage includes exact thresholds, spikes, separate system coverage, missing data, counter reversals, invalid intervals, protection priority, redacted results, response framing and resource guards. The existing own-process test now exercises the combined command through emulator instrumentation. This does not qualify physical loopback pairing.

Verified 166 archived source files, CI archive digests, manifest permissions against F12, signature report, APK and package hashes, individual suite counts and hashes, and all assessment test names. Both field controls reported BLOCKED. The private Drive upload matched the APK digest. Disposable fixture effects are confined to CI.

## Open before intervention

Real HyperOS needs independent evidence of safe foreground and cached-only state, verified media and protected roles, explicit per-app authorization, trusted live session ownership, fresh identity revalidation and effective recovery. Multi-profile uncertainty, the API 35 exact-restoration blocker and F11 resource goals remain open. No benchmark establishes lower frame times, more FPS or recovered RAM from this build.
