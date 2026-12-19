# Phase B verification

## Phase B • Disposable emulator results

19 December 2026, 21:37 SGT. One background-only request on the dedicated test package per emulator. Each original process was absent on two follow-up checks. **The diagnostics app remains read-only.** The approval policy and Android primitive were tested separately. Real-game integration, device verification and performance remain open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

- [Phase B branch](https://github.com/hellonenermy1/Brick-F7Booster/tree/v1-phase-b) · [Draft PR #3](https://github.com/hellonenermy1/Brick-F7Booster/pull/3) · [Audit and hashes](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-b/docs/phase-b/VERIFICATION.md)
- [Source 3100c5de52](https://github.com/hellonenermy1/Brick-F7Booster/commit/3100c5de52131ff8db6def44fc0e81321f0e110b) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50493553710) · [Build, API 33 and 35, package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50493553702) · [Temporary artifact](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50493553702/artifacts/17312002660)
- 2,188 JVM assertions, 500 concurrency rounds, five manifest tests, five probe tests, eleven mocked host scenarios and fourteen Android test executions per API.
- APK SHA-256 `61fbf76b9b86ddcc4c7af4a9da4d0cca4bf50eba58c523795b7a6d6e0b79ecaa`. The CI certificate differs from A5. Preserve existing data and use a clean test environment.


## Measured process observations

| API | Foreground veto | Cached samples | Final state | Original PID | Start ticks | Bounded probe | Post-checks |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 33 | 2 (TOP) | 18 (CACHED_RECENT), 18 (CACHED_RECENT) | 18 (CACHED_RECENT) | 3639 | 5551 | 2415 ms | original process absent twice |
| 35 | 2 (TOP) | 18 (CACHED_RECENT), 18 (CACHED_RECENT) | 18 (CACHED_RECENT) | 2358 | 3687 | 1993 ms | original process absent twice |

Timings cover the host scan through confirmation, excluding installation and setup. Android returned success to the request. Each follow-up inventory checked PID and UID absence and the continued presence of the diagnostics control. No notification, sustained load or FPS measurement was made.

## Download verification

- Exact source commit `3100c5de52131ff8db6def44fc0e81321f0e110b`
- Downloaded Actions wrapper SHA-256 `2c3d94fe7979007c383010beb828c554cfae856daa33c224b8a2d0630b564416`
- Complete package SHA-256 `15083291628a472a2a64780d0b03b0ea313c31201d08added8c602cf599235e8`
- Source archive SHA-256 `b29406c93f25705a876801e848bf97ec792889046941cdc8cf3fd3a764c13d7b`
- Debug certificate SHA-256 `4838a6fbda893811ff935db2cdcfd47c39be2917a888d480c6e0613d18baa9bb`
- APK size 290,248 bytes

Verified wrapper and inner ZIP integrity, package checksums, exact archived source against the tested tree and matching input APK hashes for both emulator jobs. The later progress and evidence notes are documentation only. Artifacts have a 14-day retention setting.

## Audit boundary

The attached revision 2 matched the repository master byte for byte. The trace checker retained 19 sections, 24 original findings and 64 source paragraphs. This is a scope ledger. Future phases remain open.

| Requirement | Evidence | Remaining limit |
| --- | --- | --- |
| Approval and exceptions, A01/A05 | JVM snapshot, signer/UID, one-use approval, replay, exclusion and game tests | Only the CI test package can receive the OS probe |
| Foreground, A03/A04 | Model vetoes for split screen, PiP, shade, overlay, lock, binder loss and stale evidence. Diagnostics focus callbacks invalidate the session | No globally authoritative HyperOS window adapter. A race remains after checks |
| Communication and media, A06/A18 | Android playback-state objects, remote type, missing state, media category, audio and call vetoes | No live Spotify cast or delivery test. All personal apps remain excluded |
| Process effect, A11 | PID, start ticks, package identity and two post-request observations. Reuse, survival, replacement and timeout tests | Observation alone cannot establish causation, resource savings or frame-time improvement |
| Evidence and cost, A12/A13/A16 | Two fresh CPU windows in the decision model, five-second experiment deadline, one request, no retry | OS experiment uses an idle fixture. Actual game attribution and overhead belong to D/F |
| Release isolation, A21/A24 | Product manifest, AIDL, ReadService, ReadExecutor and ReleaseGate unchanged from Phase A. No new permissions or product write backend | Debug signing only. No independent Shizuku write qualification or complete dependency advisory review |

### Migration

The CI signer differs from Phase A5 for the same application ID. Android will reject an in-place update of that build. Keep the existing installation and its data. Use a clean test environment for B. Never clear data or uninstall to bypass a signing conflict. Keep release signing and journal continuity as independent gates.

### Failure log

- [First attempt](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50492537580) stopped on a UID inventory mismatch before cleanup on both emulators. The original response was not retained. The host now recognizes exact matching UID suffixes, rejecting multiple owners.
- [Second attempt](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50492975431) failed lint on six playback states. The code now enumerates those states and the tests require an unknown veto. Strict lint remains on.
- [Third attempt](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50493121395) passed all instrumentation but the host refused the observed cached-recent state on both APIs. The next probe accepts the precise number/label pair and tests incorrect pairings.
