# Phase E verification

## Phase E · Personalized library and private history

20 December 2026, 19:15 SGT. Confirm installed games under Games, choose Safe or Endurance, and use History to opt into local monitor trends. **The phone APK remains read-only.** The signing rehearsal used a throwaway certificate. The debug signer changed since Phase D. Preserve previous data and use a clean test environment.

- [Tested source 325835a6b5](https://github.com/hellonenermy1/Brick-F7Booster/commit/325835a6b59210c8bb41db22e0070517ef901708) · [Audit and hashes](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-e/docs/phase-e/E1_VERIFICATION.md) · [Draft PR #6](https://github.com/hellonenermy1/Brick-F7Booster/pull/6)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50617406734) · [Android build and tests](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50617406760) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50617406760/artifacts/17362384323)
- Diagnostics APK SHA-256 `29d05095f955a8ab10f98b8b53e0eedeab96de88225e5a108498b36dc67edfe3`. Production signing, physical F7 validation and Shizuku safety checks remain open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

## Checks against the master specification

The uploaded file and the archived specification have identical SHA-256 digests. CI retains all 19 sections, 24 findings and 64 source paragraphs. See [implementation, failure log, signing and migration](PHASE_E.md).

| Requirement | Observed result | Boundary |
| --- | --- | --- |
| §04 and A19 | 24 matching hints, manual correction, identity and version checks, deduplication, removal with permanent protection retained | Installed game names and personal exceptions require confirmation on the actual phone |
| §§08 and 11 | Two sampling profiles and optional rolling averages by install, version, profile and thermal state | Foreground scan cost and available RAM only. No intervention effectiveness or FPS inference |
| §12 and A22 | Five tabs, theme and duration controls, 96-record cap, redacted JSON and isolated deletion | Tests cover serialized export, retention, recreation and deletion. The system document picker and screen reader still need physical review |
| §§13 and 15 | Debug and release build, manifest restrictions, lint, signing rehearsal and 5 third-party runtime components with SHA-256 hashes | No private release key or physical upgrade test. Limited advisory review only |
| §17 | Verified diagnostic build on both emulators | No production intervention or physical benchmark claim |

## Raw results

| Android API | Executed tests | New library tests | Prior restriction control | Sampler pairs |
| --- | --- | --- | --- | --- |
| 33 | 30 | 4 | RESTORED_VERIFIED | 5 |
| 35 | 30 | 4 | DISABLED | 5 |

The four added tests cover label sanitation and suggestions, profile and installation binding, private retention and export, and navigation after recreation. No learned data modifies grants. History deletion leaves the journal and saved protections outside its storage. Original safety tests include 2,188 foundation assertions, 500 concurrency rounds, 288 Phase C checks and 1,028 scheduler checks. Prior emulator experiments use only the fixed test APK.

Compared the full archived tree against the tested checkout and verified 59 package inventory hashes and the raw Android reports. The diagnostics APK is 371,220 bytes. The README and this report were added after the tested build. The release variant signed for rehearsal was discarded. Never install the AndroidTest APK on a personal phone.

| Artifact | SHA-256 |
| --- | --- |
| GitHub artifact | `437765298c6f31ad818f6fd8f20237e8f05d2fcd8a5d411c987309dfb456c3e9` |
| Brick-F7Booster-PhaseE1-Verified-Package.zip | `b03f8062d4de9c8041c4db4a38ab493116d268ee5a618f196acbcc13f1d43847` |
| PhaseE-Exact-Source.zip | `89cb1c1d5978b65704d51eb1e502f783c863e7765af94a85ea66d9369c2781ae` |
| Diagnostics APK | `29d05095f955a8ab10f98b8b53e0eedeab96de88225e5a108498b36dc67edfe3` |
| Test APK | `32dac58573c8dbaec3220db7931a9678be7976183a11638b9ef8f88cd2c8de78` |
| Debug signing certificate | `568ed481eb0b062d0199aa9bbf6ac9282c459df15687a2ffcab50cab33af12de` |
| Runtime inventory | `000487b29e592a4df8621a5db0d813d7116dcaf53d0f86cdd2192e48e89a9ce1` |

## Remaining work

Phase F requires on-device evidence, real game traces and protected-service checks. Production signing requires a user-controlled local key with an independently confirmed fingerprint. Recovery must be verified before any migration. Aggressive actions remain unavailable under issue 2.
