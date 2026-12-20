# Phase C · Disposable AppOps capability and recovery

The host tests the fixed test APK only. The Android app stays read-only. This isolated capability test has no game, pressure, Shizuku or performance claim.

## Decision and scope · 20 December 2026 SGT

The audited [master](../spec/F7_Booster_V1_Master_Specification_Audited.txt) §17 defines C as explicit opt-in temporary restriction, recovery faults, caps and no-op fallback. Sections 01, 03–06, 08–09 and 13–15 constrain the implementation. The exact paragraph matrix and hash are checked in CI. The following layers have different trust boundaries.

| Requirement | Implementation and evidence | Remaining gate |
| --- | --- | --- |
| Separate per-install consent | RestrictionSession snapshots approvals, exclusions, owner and game. CallerGuard and Session enforce caller identity, nonce, time, normal thermal state and presence. Every protection risk vetoes. | Simulated inputs only. Missing visibility, Hush identity, known games, network, media, communications or other incomplete protections block deployment. |
| Pressure and accounting | Three fresh non-overlapping observations of the same process within five seconds, ≥8% one core, ≥75% system busy or ≥5% verified CPU PSI. No memory-only action. After initial cleanup the first window must start at least 120 seconds later. | No live gameplay scheduler. Phase D owns sampling and benchmark qualification. |
| Limits | Separate opt-in and ongoing approval. Smart Aggressive 3, Endurance 2, others 0. One action per scan, six attempts including imported initial attempts. At most one restriction per identity. Restore is exempt. | Initial attempts are imported by the simulation. No production client can supply this ledger. |
| Restore | A needed target, unsafe observation, expired presence, stop or two consecutive windows without benefit ends the whole simulated session. Only transaction IDs select the original. Uncertain states block the next session. A conflict on one record must not strand another. | The simulation relies on a coordinator to call monitor and tick. No unattended restore promise. Explicit archival only after all entries verify. |
| Faults | Inject an interrupt at seven durability boundaries across five transitions. Reopen the store and check exact recovery, including failure before the first write. Test conflicts, timeouts, idempotence, caller rejection, denied profiles and no-backend fallback. | Process interruption differs from hardware power failure, reboot, lost permission and app data loss. |
| Android capability | Separate CI variable, emulator shell UID 2000, primary user, unique UID, APK digest, signer, install identity, cache and window checks. Fixed fixture package only. The host syncs and rereads a journal before writing. On API 33 a worker exits after verified apply. A separate process reopens and restores. | Host-owned test journal only. This is separate from the three-window policy simulation. No privileged code path in the APK. The emulator is discarded after testing. |

## Research and decisions

- [Android background optimization](https://developer.android.com/topic/performance/background-optimization) leaves behavior to device manufacturers. The platform test example uses deny. The master allows only ignore. Neither readback nor command success establishes lower CPU usage, better FPS, or timely messages.
- [Android AppOpsManager](https://developer.android.com/reference/android/app/AppOpsManager) distinguishes MODE_DEFAULT from MODE_ALLOWED. The emulator test supports only the exact observed no-entry state with framework default allow. A stored default, unknown scope, UID override or extra line blocks it. There is no reset command.
- [Shizuku API](https://github.com/RikkaApps/Shizuku-API) distinguishes ADB and root and documents the UserService process. Shell success cannot qualify service identity, Binder continuity, journal access or restoration on HyperOS.

## Recovery and audit

An external actor choosing the same value cannot always be detected. Preserve the recorded identity, scope, original and timeline. Review manually if any are uncertain. Keep the original app installed and its data intact until recovery has been verified. The diagnostics app has no access to another installation's journal. Never infer ownership from a matching mode alone.

Run sh core/run-tests.sh with JDK 17 and python3 tools/test_restriction.py. Android CI also builds, lints, verifies the manifest and signature, and requires both API reports before packaging. Run the hardware checks separately under [issue 2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2). No release merge until the P0 blockers and F7 acceptance evidence are resolved.

First [qualification run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50593679914) failed before any AppOps write. API 35 did not reach initial focus in five seconds. API 33 still had the intentional PiP negative control active. Start the focus test from Home, allow 15 seconds for its UI transition, and let the 12-second PiP control finish before independently checking windows. Neither veto is bypassed.

### Exact restore rule after the second run

[Run 50594173748](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50594173748) produced different readbacks. On API 33 the final package query matched the original no-entry state. On API 35 it returned an explicit RUN_ANY_IN_BACKGROUND allow entry. Both UID queries stayed clear. The API 35 worker failed exact verification and the disposable VM was discarded. A stored allow is insufficient evidence of absence. Never normalize these responses or reset unrelated operations.

Only the controlled API 33 emulator case can enter the write test. API 35 now exercises the mandatory no-op fallback, with identity and state reread, a disabled report, and a mocked test requiring zero write calls. Other APIs default to disabled. The package gate requires both the positive API 33 restore and negative API 35 control. No production capability is inferred from an API number.
