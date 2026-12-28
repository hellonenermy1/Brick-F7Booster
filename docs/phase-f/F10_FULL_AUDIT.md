# F10 audit of Brick F7 LensCheck

28 December 2026, 18:42 SGT · Phase F · Build 10026 · **Blocked for release**

The build is suitable for private, read-only diagnostics. It cannot start a live boost, close apps, apply restrictions or restore system settings. No performance gain has been established. Production approval remains open.

## Scope and evidence

Reviewed the Phase F tree starting at [bdce40cde5](https://github.com/hellonenermy1/Brick-F7Booster/commit/bdce40cde59e5dfe511e5d8db862126340adf78b). Changes are on [the audited source revision](https://github.com/hellonenermy1/Brick-F7Booster/commit/4c9532a5ac4bbef38f599b1970cc46d336e869c3). The [master crosswalk](../spec/MASTER_TRACE.csv) passes the pinned specification digest and paragraph checks for all 19 sections, 24 original findings and 64 retained paragraphs. These checks prove source coverage only.

The review combined code inspection of key execution paths, comparison with the earlier POCO reports, host fault tests, Android instrumentation, manifest checks and package inspection. All 159 tracked files were compared with the build archive. That byte comparison does not imply manual review of every line or independent certification of third-party code. File references below use the audited revision and the Android package directory under app/src/main/java/com/brick/f7booster.

### What the phone actually showed

The supplied Lens 10023 report established a successful one-shot wireless observation on user 0 with shell UID 2000 and two visible profiles. Three stable processes measured 1.08% of one core over 926 ms. The 36.17% system reading covered all cores over a separate 356 ms window. These measurements cannot establish which app caused pressure. CPU and memory PSI access were denied. The I/O reading does not replace them.

The two Lens reports have identical monitor timestamps. They are one quick run, with app PSS between 37.2 and 37.4 MiB. The two separate report captures were 43.3 and 62.6 MiB. The app alone exceeded the combined 35 MiB goal in those samples. A short visible check cannot establish stable gameplay cost. All 20 manual observations were untested. Second Space and Dual Apps should stay intact.

The later report of errors mixed with zeros is credible. Its raw comparison is unavailable, so its specific cause remains unknown. A stable process can show zero ticks during a short window. Hidden counters, unavailable access, a vanished process or changed identity require separate outcomes. The prior LensLog retry and partial-interval behavior is retained.

## Findings and corrections

Priority here reflects impact in the current read-only app. A blocked future write path still has to satisfy every original P0 requirement.

| Risk | Failure or weakness | Change and evidence |
| --- | --- | --- |
| High | Status could appear to start a session and immediately return to idle because the wireless reader closes after capture. | MainActivity 585 and SafetyRuntime 66 now verify the selected installation, explain the blocker and skip arming. The game check regression compares before and after status. Clearing selection preserves saved records. |
| High | Recovery acknowledgement ignored coordinator refusal. | SafetyRuntime 104 checks for an active token and coordinator acceptance before clearing the durable marker. Journal and process-death suites cover the surrounding recovery logic. |
| High | Protection classification depended on an English display prefix. | AppComparison 26 and 102 use structured snapshot states plus focus and activity vetoes. A test changes the text while keeping the protective signal. Unknown evidence never gives approval. |
| High | Saved history accepted arbitrary JSON arrays within the character limit. Unwanted fields could appear when copied. | ComparisonHistory validates the shape, allowed fields, enum values, types, zero closures, up to three rows and five entries within 24,000 characters. Tests insert a package field and six entries. Review still requires the stricter numerical checks in field_review.py. |
| Medium | A NONEXISTENT UID paired with process counters could rank as idle or active. | AppProbe.parse rejects this inconsistent snapshot. A regression checks both parsing and CPU calculation. Missing counters cannot become zero. |
| Medium | The offline checker accepted contradictory observations for absent processes and failed identity or safety checks. | tools/field_review.py rejects these combinations. Negative fixtures cover absent midpoint, absent RSS, failed safety and invalid identity with partial CPU. |
| Medium | Repeated invalidations could exhaust the 1,024-epoch guard and throw in a long-lived process. | SafetyRuntime 109 builds fresh display data per request. The core replay guard remains intact. The regression runs 1,100 invalidations. |
| Medium | A quick run could finish with spacing outside the reviewer's accepted range. | MonitorRun 35 enforces 9,500–20,000 ms. Tests reject 9,499 and 20,001 ms. The standard three-sample test covers normal spacing. |
| Medium | Samples dated ahead of the supplied monotonic clock could survive expiry. | MonitorHistory 58 discards them and keeps the ten-minute retention limit. A synthetic clock rollback covers the guard. |
| Medium | A lost pairing service could leave a stale port during resolution or discovery restart. | LocalDiscovery.watch resets the port and observe checks queued service losses. Real HyperOS timing remains untested. |
| Medium | Notification or lock state could change while resolving a pairing port. Foreground notification failure could escape. | PairReply 49 and 113 handle posting failures and recheck permission, freshness and unlock after discovery. MainActivity ignores late permission callbacks after stop. Test on physical firmware remains open. |
| Medium | Manual reconnect could leave a previous report visible while the new request failed. | MainActivity 702 and 821 clear stale output and pending reports on retry. A saved pairing still needs a fresh inspection. |
| Medium | Main-space readers with additional profiles could inspect apps but could not select a game. | GameBook 42 and SafetyRuntime 63 use the unmanaged user-0 reader gate for selection. Actual session checks retain the stricter profile rule. AndroidIdentity rejects missing signer arrays. Physical dual-profile behavior is pending. |
| Medium | Status rendering could read journal storage on the UI thread, and idle invalidations could do redundant checkpoint work. | MainActivity 381 collects status on the worker. SafetyRuntime 100 skips inactive endings and ignores late deadlines. Thermal availability is volatile. No measured speedup claimed. |

## Original risk register and remaining scope

| Master references | Audit outcome |
| --- | --- |
| §§00–02, 05–06 · A01, A02, A04 | ReleaseGate allows inspection only. The app uses TransactionAuthority.readOnly. Core mock transactions do not confer Android authority. Caller binding, last-moment races and exact restoration remain production blockers. |
| §§03–04, 08 · A03, A05, A06 | Foreground hints cannot prove exclusivity. No blanket chat cleanup. Live roles and media signals are incomplete. Protect unknowns and keep calls, navigation, downloads, messages, VPNs and clones out of any action. |
| §§09, 13 · A07–A09 | Journal, interruption, replay, identity and recovery checks run in fixtures. No live repair backend. An absent AppOps entry was previously not restored exactly on API 35. Preserve unresolved journals. Require exact recovery on disposable targets before considering writes. |
| §§03, 06, 10 · A10, A24 | User-requested local wireless debugging supersedes the original Shizuku transport. Only the launcher is exported. PairReply is a private short service. The manifest requests package visibility, internet for sockets, notifications and foreground service. No game files, thermal controls, OEM tuning or reboot operations were introduced. |
| §§07–08, 11 · A11–A16 | UID ownership, PID start ticks, coverage, CPU timing, system scope and RSS caveats matter. A measured process exit in a disposable fixture cannot establish real benefit. GPU, frame timing, combined overhead, pressure persistence and physical deadline compliance remain open. |
| §§03–04, 10 · A17, A18 | Thermal listeners and stop conditions remain. Unknown media is protected. Spotify local and cast, call interruption, screen lock, service restart and revocation remain unverified on the target build. |
| §§04, 12 · A19, A20, A23 | The 24 suggestions are hints. Saved games use verified installation details. Comparisons cover at most three chosen UIDs. Full actionable exclusion previews, full modes and qualified live sessions remain incomplete. |
| §§11, 13–15 · A21, A22 | Debug package and signer are build-specific. Wireless samples expire, history is bounded and the user can clear it. Full reports still contain device, firmware and app metadata. Treat exported files as private. No production key ceremony or migration claim. |
| §§14, 16–18 | Preserve the matched gameplay baseline requirement. The reference list was checked for traceability only. Historical 3DMark scores, display Hz and emulator costs cannot substitute for measured game frames or independent release review. |

## Reproduction and package verification

[JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52276903888) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52276903896) · [Temporary evidence package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52276903896/artifacts/18044015173)

- Brick-F7Booster-PhaseF-LensCheck.apk · 511,233 bytes · SHA-256 `f6e88e2ad31b8dc13ab32a5eb7ac3d2c7de7f79a6bf92e3bddf4937e5ecd4d36`
- Debug certificate SHA-256 `f28950fc7a1bb4fcca6898a1b4125de14f5c999a26c3bfe304986796725e3f20`. The delivered APK uses v2 signing. A local verification using Python cryptography checked the signature, public key and content digest independently of the workflow. Separate disposable signing tests cover v2 and v3.
- The build log records 2,188 safety assertions, 500 race rounds with 4,000 submissions, 288 Phase C checks including 35 journal interruptions and 1,028 scheduler checks. These are different units of work.
- Both x86_64 emulators used the same APK input hash. Each passed 84 instrumentation tests across 10 suites, including 51 field tests with eight new regressions. The individual suite output counts, report hashes, package hashes and source archive were checked separately. API 33 exercised a disposable restriction and restoration. API 35 confirmed refusal. Neither grants permission to change an installed app on a phone.
- The packaged manifest matches the stated app ID, permissions and build number. A limited DEX string check found no force-stop, am kill, appops set, fixture switch or Shizuku provider indicators. This check is supporting evidence only.

Local replay of the packaging assertions against the three original CI inputs produced a byte-identical VERIFIED_RESULTS.json. The private Drive copy matches the tested APK size and SHA-256.

| Emulator | Hardware mean visible PSS | Software mean visible PSS | Software CPU intervals, one core |
| --- | ---: | ---: | ---: |
| API 33 | 36.04 MiB | 38.19 MiB | 1.34%, 0.16% |
| API 35 | 39.71 MiB | 43.09 MiB | 0.84%, 0.20% |

Each cell for memory averages three observations. Neither renderer met the combined steady target in these short app-only samples. These runs include test activity and changes in package state. They cannot determine the best renderer for HyperOS or a sustained game.

The Android workflow builds debug and release variants, checks lint with configured exclusions, validates merged manifests, runs emulator controls and assembles the evidence bundle. The private APK is the tested debug variant. The AndroidTest APK contains disposable test fixtures and must stay off personal devices. The initial daemon fingerprint relies on connecting to the intended local port on a trusted phone. Later reads check the stored fingerprint. The build fetches pinned libadb-android and spake2-java sources. A full dependency vulnerability audit and independent protocol assessment remain outside this review.

For a host repeat, run `sh core/run-tests.sh`, `python3 tools/check_spec_traceability.py` and `python3 tools/test_field_review.py` from the source revision. The two workflow definitions specify the remaining controls. Inspect the actual suite reports and VERIFIED_RESULTS.json for counts. The build revision printed a stale list of suite sizes at the end of packaging. The follow-up reporting change derives totals from the verified suite records. It was replayed locally against both API results and leaves the tested APK unchanged.

## Release decision

Keep the Phase F branch isolated. No privileged merge. The next useful evidence is a fresh LensCheck comparison and retained history on the actual POCO, followed by wireless revocation and restart, window and protected-app tests. Then qualify recovery on disposable targets, collect combined steady cost and matched frame traces, and repeat independent review. Missing data, failed recovery or unexplained behavior must keep release blocked. No old comparison needs to be reconstructed.
