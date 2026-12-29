# F14 · Brick F7 Anchor

29 December 2026, 00:40 SGT. **Release blocked.** Build 10030, private debug package `com.brick.f7booster.anchor`. Only the status update goes to main. Phone cleanup, restriction and restoration remain disabled.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/f10a6c817402c1a09362471160b234f850bf42aa) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52337772214) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52337772305) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52337772305/artifacts/18067278021)

Brick-F7Booster-PhaseF-Anchor.apk · 536,429 bytes · SHA-256 `b1ccfd6938f0fa7f014f9e9d088c5b44558849e1f169a0352717cfdfb268229a`

Debug certificate SHA-256 `b867d134a3899b2a44914515fde7a350438a16117a2bce6014e117b814eda507`

## Why this changed

Section 09 of the [audited specification](../spec/F7_Booster_V1_Master_Specification_Audited.txt) requires a durable record before intervention, retained evidence on failure, verified original state and a session block until recovery is complete. An empty phone journal by itself never exercises these paths. F14 exercises the same store, coordinator, review and transaction code in isolation.

- Journal snapshots now reject multiple records with the same UID even when the package names differ. The executor already refused such approvals. Validation now also covers disk decoding. An invalid file remains in place and blocks startup.
- Review rereads the journal after inspecting the packages. A different snapshot invalidates the whole review. This catches changes during observation. It cannot prevent a later external change or establish ownership.
- **Home → Run recovery rehearsal** creates disposable journals in private cache. A private in-memory fixture simulates a default mode interrupted before restoration and explicit allow interrupted after the write. Each run reopens the journal, checks a conflict, exercises the read-only refusal, verifies exact fixture mode, rejects duplicate restoration and keeps sessions blocked until archival. Cache files are removed on normal exit. Process death may leave disposable cache files. The rehearsal never accepts a real target or changes AppOps.
- Phone reports include journal revision, record count and the last rehearsal status for this process. NOT_RUN means no attempt. INCOMPLETE includes skipped or failed runs. PASSED_SIMULATION does not authorize intervention. The host reviewer rejects unknown values and contradictory empty journals. All manual tests remain independent.
- The app retains its own wireless debugging path. This separate package cannot inherit another build's pairing or recovery records. Keep prior data until any outstanding recovery has been resolved.

## Evidence

121 Android instrumentation tests passed on each of API 33 and 35. Eight new tests cover repetition and isolation, duplicate UID, changed review, corruption, unresolved archival, reinstall, stale revision and uncertain ownership. CI also passed 2,188 foundation assertions, 288 Phase C checks including 35 journal interruptions, 1,028 scheduler checks and Android lint. Eight local validation scripts passed. All 169 source files matched the tested tree. The packaged APK matched both installed digests and the private Drive copy. Verified the report hashes, APK v2 signature record and unchanged F13 permission list. A limited DEX string check found no fixture kill, AppOps write or Shizuku provider markers. This check alone cannot establish safety.

The Android restart test uses an isolated no-backup directory. Two records, PREPARED and RESTORE_PENDING, survive a CI force-stop and a new instrumentation process. The coordinator refuses a new session. This checks persistence and refusal. The separate rehearsal uses store reopening in one process. Neither test establishes automatic on-phone rollback after a crash.

The independent host probe is confined to a disposable emulator fixture. API 33 reached RESTORED_VERIFIED after an interrupted worker. API 35 refused the write because a previous restore left explicit allow for an absent entry. These states cannot be assumed equivalent. The probe never resets all AppOps.

## Remaining work

The physical POCO F7 on API 37 still needs independent proof of exact package scope, original mode representation, ownership conflicts, disconnect handling and recovery after interruption. The shipping path has no live writer or automatic reconnect restoration. The local rehearsal cannot establish any of these. Second Space and Dual Apps remain excluded. The device protection matrix, measured game benefit, cost and independent release review remain open.

## Phone rehearsal result

29 December 2026, 18:51 SGT. The POCO F7 user reported a successful F14 recovery rehearsal. Live restoration remains unverified and disabled. The displayed result reported both default and explicit allow survived journal reopening, sessions stayed blocked until archival and a retry made no duplicate change. The fixture changed no phone settings. This is user-reported simulation evidence only. No APK digest or independent live crash test accompanied this result. It does not resolve the API 35 mode mismatch or qualify API 37 AppOps writes. No code or release gate changed.
