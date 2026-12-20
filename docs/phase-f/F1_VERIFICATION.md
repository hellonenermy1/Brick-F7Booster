# Phase F evidence and release decision

## Phase F · Field build available, physical release blocked

20 December 2026, 19:27 SGT. No POCO F7 was attached. The Android 13 and 15 emulators both produced reports that the reviewer correctly classified as blocked. No real phone, Shizuku, FPS or battery qualification is claimed. Keep [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2) open.

Install only the debug field APK. The separate ID com.brick.f7booster.field keeps Phase E data isolated. On Home use **Inspect with Shizuku** if already available, then **Run phone check** and **Save report**. Keep the JSON private. [Phone instructions](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md).

- [Tested source c7e8639de8](https://github.com/hellonenermy1/Brick-F7Booster/commit/c7e8639de8cf9a16308784b6791529724c26d6a3) · [Release decision and hashes](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F1_VERIFICATION.md) · [Draft PR #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50618496241) · [Android build and tests](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50618496291) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50618496291/artifacts/17363446741)
- Field APK SHA-256 `96479406562f634218c29447c873b89756c9b063b9c71f3ede06e14bc34d1333`. Package contents are verified. Device interventions are disabled.

## Acceptance under master §§13–17

| Gate | Current evidence | Decision |
| --- | --- | --- |
| Build integrity | Debug and release variants, lint, merged manifest, five runtime components and offline signer rehearsal | Test build verified |
| Device preflight | Two negative emulator controls, 23 capability fields each | Physical model, firmware, profile, visibility and live read evidence outstanding |
| Lifecycle and communications | Four new field tests on each emulator. No physical observations received | All 20 manual items remain untested on device |
| Privileges and recovery | Previous disposable controls retained. No live write backend in this APK | Independent journal access, service lifetime, exact restoration and P0 closure outstanding |
| Controlled games | Zero physical pairs received. Prior stress score excluded | All five scenarios pending, at least 25 matched pairs overall |
| Production identity | A throwaway key verified the signing procedure | Owner-controlled signing, migration and release review outstanding |

The field app can coexist with earlier versions. No previous selections, permissions, protections or journal contents are inherited. The separate package avoids removing user data when debug signers change. An empty field journal cannot establish that another app recovered. See [privacy, test steps and limitations](PHASE_F.md).

## Android controls

| API | Executed tests | Field tests | Capabilities below supported | Untested manual items | Review |
| --- | --- | --- | --- | --- | --- |
| 33 | 34 | 4 | 13 | 20 | BLOCKED |
| 35 | 34 | 4 | 13 | 20 | BLOCKED |

The exported emulator files in ci-reports were parsed again with the packaged offline reviewer. Both matched VERIFIED_RESULTS.json. All 65 inventory hashes and the source checkout were checked independently. The test suite exercised cancellation, shell-result freshness, missing fields, denial, stale or mismatched evidence and simulated all-positive replies. The system document picker and actual phone delivery still need a physical check.

Only the field report JSON and measurements should be shared privately for follow-up. No phone report is committed. The reviewed source and archive precede this evidence-only update.

| Artifact | SHA-256 |
| --- | --- |
| GitHub artifact | `e220089e0e45685a973dcaef1a87b2c05317a39abeecf45e05a674bb7c34066a` |
| Brick-F7Booster-PhaseF1-Verified-Package.zip | `272586c4d164dfe7ff146f0e857e7754575919496a12cad7b409aa20283a741a` |
| PhaseF-Exact-Source.zip | `6104787a317e7e5d41fe2e1bbea718af2ade992cc48bf5998ffb401ade766eb9` |
| Field APK | `96479406562f634218c29447c873b89756c9b063b9c71f3ede06e14bc34d1333` |
| Android test APK | `8620389915424851cb660bd179207f715d98eebd26412b7ad6879a1a557b85c5` |
| Debug signing certificate | `65dff50e044d3ebbeb20a8211eae458142d0bee13c72f05b1a665e72e7ba9b71` |
| Runtime inventory | `000487b29e592a4df8621a5db0d813d7116dcaf53d0f86cdd2192e48e89a9ce1` |
