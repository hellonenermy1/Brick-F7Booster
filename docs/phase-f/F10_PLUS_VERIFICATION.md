# F10 LensPlus field build

## Phase F10 · Brick F7 LensPlus

21 December 2026, 15:07 SGT. **Release blocked.** Private read-only build. After pairing, use **Compare background apps**. Choose two or three recently opened apps, tap **Compare** and use **Run phone check** within 60 seconds. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F10_PLUS_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source 00c3d2faa8](https://github.com/hellonenermy1/Brick-F7Booster/commit/00c3d2faa82ce03553530545b8a9dd1642fb727b) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50747526450) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50747527014) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50747527014/artifacts/17414959661)
- Brick-F7Booster-PhaseF-LensPlus.apk · 497,297 bytes · SHA-256 `ae8ca692233ae64023b021e8658acfdad08f1f42dd468b55e10c21bda1dd0628`
- 70 instrumentation checks passed on each of API 33 and 35. Physical POCO verification pending. F10 uses a separate app ID and needs its own pairing.


## Why compare apps

The previous POCO preview showed that a selected background UID could be measured. A single reading cannot distinguish a brief burst from repeated activity. The new user-triggered comparison takes three readings of up to three selected applications over one local wireless connection. A separate debug app ID preserves the earlier installation. The one-app route now uses the same comparison format.

## What the figures mean

1. Check main-space identity and unique UID ownership at the beginning and recheck before accepting the results. User 0 only. No cross-profile actions.
2. Sample up to 12 visible processes per UID using the existing shell timeout. Estimate each reading time from the midpoint of its request. Reject process churn, changed start times, impossible counter changes and intervals outside 400–2500 ms.
3. Rank complete measurements by the elapsed-time weighted average of two consecutive one-core percentages. Positive ticks in both windows can occur at very low load. This flag cannot prove sustained contention. Unknowns stay unranked.
4. Convert the last resident page counts with the device page size. RSS can double-count shared pages. It cannot predict reclaimed RAM or replace PSS. Hidden or isolated workers may be absent.
5. Use one filtered window check and record protective hints at all three UID observations. The review keeps existing role and app protections. Every row stays protected or blocked on insufficient evidence. No exclusive game, safe cached set, intervention or recovery is certified.
6. Use the existing pressure classifier independently from app rankings. Missing PSI can leave the result unknown. No app is blamed for system load.
7. Export only the ranked metrics, states, decision and aggregate pressure in shell.appComparison. Target names, UIDs, signer identities and raw process output remain outside this section. All decisions remain read-only.

## Audit

Master trace, JVM, manifest, Android lint and build, disposable controls and both emulator suites passed. The four added instrumentation tests cover weighted ranking, missing counters, RSS page size, a middle-sample veto, export privacy and selection limits. Host fixtures verified process field positions on Bash and Dash. The offline reviewer rejects altered timings, false approvals, exposed names and inconsistent ranks. The verifier compared every archived source and both installed APK hashes with the delivered artifact.

- Application com.brick.f7booster.lensplus · 10024
- Signer SHA-256 `fb27f63b843282068c9cd32eed48fb72b3be53d46a1414685dcfa32232c15999`
- Source archive SHA-256 `60290ea3eaf0b088e7277964a1c0cc951756f3f446b161c705346017e2b9ca94`
- Verification package SHA-256 `2b9ad2a1a870d6d7fa60acca67fdb9ac5b01b219b4170f9562d0f3613b295026`

Full wireless comparison on HyperOS, independent foreground verification, app continuity, steady resource costs, frame benefits, production signing and recovery remain open. The emulator tests include an actual shell counter read and synthetic multi-app inputs. They cannot substitute for running the full comparison on the phone. Issue #2 stays open. Only status documentation goes to main.

The private Drive copy matched the tested 497,297-byte APK by SHA-256. Short visible-process PSS means were 35.72 MiB (hardware) and 36.88 MiB (software) on API 33, then 39.01 and 40.70 MiB on API 35. All exceed 35 MiB. Instrumentation shares the process, and these runs do not measure steady gameplay cost.
