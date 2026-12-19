# Phase A acceptance against master revision 2

The exact master document is retained in [docs/spec](../spec/F7_Booster_V1_Master_Specification_Audited.txt), SHA-256 `e37f6ead32c49a2b8615fc8b7f0faf7d740ff7c292cccee7a9268536dbfd61b0`.
The [paragraph ledger](../spec/MASTER_TRACE.csv) preserves every nonempty source paragraph in order and maps every section and A01–A24 finding to its implementation or later-phase gate. CI checks the bytes, order and coverage. This verifies retention and scope, not universal implementation.

Master §17 defines Phase A as **freeze mutations; architecture/typed executor; identity/protection policy; transactional recovery; capability detector; state machine; tests; read-only diagnostics**. Sections 09 and 13 explicitly require disabling persistent changes when authority/device proof is unavailable. Those gates stay closed. Cleanup is B, the real temporary-restriction/restore backend is C, measurement/adaptation is D, complete personalization/UI/signing is E, and real F7 qualification is F. This checkpoint must not imply that those later phases or every P0 release finding is closed.

| A acceptance item | Implemented source and verification |
| --- | --- |
| Mutations frozen | `ReleaseGate`, read-only authority factory, no write AIDL/argv. Every app remains blocked from intervention. Production cannot select a simulation backend through UI/IPC. |
| Typed architecture | App-owned `SafetyRuntime` → `Coordinator` → `Session`; `CallerGuard` used in real `ReadService`; fixed `ReadExecutor`; no generic shell. |
| Identity and protection | `AndroidIdentity`, `SafetySnapshot`, `LiveSafety`, permanent install-identity selection; system/UID/default-role/accessibility/admin/media/visible positive signals; each missing category UNKNOWN. |
| Transactional recovery foundation | Bounded journal, retained original mode, authority-owned inspection/transition model, original-mode-free restore interface, readback after uncertain model writes, recovery review and explicit archive-only-after-restored. Real backend intentionally disconnected. |
| Capability detector | All 23 keys receive timestamp/status/reason. Firmware/permission/package/binder changes invalidate evidence; unavailable foreground/GPU/FPS/IO/ownership are explicit. |
| State machine integration | Selected game preview and confirmation, empty write-target snapshot, app-owned session nonce, 5-second evidence expiry/90-second absence/120-minute core cap, thermal/lock/binder/permission/package/visibility ending, interrupted marker with explicit acknowledgement. |
| Runnable tests | Strict JVM, storage failure and hard-process-death tests, model apply/restore/conflict tests, caller/lease tests; Android app/runtime/protection tests and separate instrumentation processes. Actual counts and results must be attached after CI, never assumed. |
| Read-only diagnostics | Home recovery status always visible, manual inspection, full capability matrix, per-category safety review, paginated inventory, explicit protection and game selection. No notification access, FGS, boot start, overlay, networking or hidden-API bypass. |

## Deliberate unsupported behavior

- Public Android observations cannot prove exclusive foreground, all calls/navigation/transfers/dependencies or truly idle remote playback. The adapter does not manufacture that evidence. Session remains paused or ends and no action is permitted. Firmware-qualified independent evidence is required before B/C.
- `TransactionAuthority.simulation` and its backend type are package-private test wiring. No real AppOps write command or backend is compiled into Android integration. Model success is not a claim of on-device privileged recovery.
- The current Android app owns its private journal. It does not claim that shell UID can open that storage or that a real independent write authority has passed field qualification. §09 fallback is enforced; production authority connection and real recovery qualification remain C/F gates.
- On activity exit the Phase A read-only session ends. There is no hidden background gaming service, periodic full scan or automatic resume. Active gaming lifecycle/FGS behavior is a B/C integration requirement.
- Default-mode/scope/ownership ambiguity, installation replacement/signer rotation and unknown schema never authorize guessed restoration. Unresolved entries survive and block sessions. No active journal clear/reset API exists.
- Archives are bounded and only created after all records are `RESTORED_VERIFIED`; failure after rename must be reconciled by reopen. File locking assumes private app storage and cooperative trusted processes, not malicious same-UID code or hardware power-loss proof.
- The APK is a development diagnostics build, separate from the old booster. No claim of FPS gain, battery benefit, production signing, original-alpha migration or actual F7/Shizuku qualification is made.

Phase A software sign-off requires the new JVM/manifest/traceability and Android build/runtime/process tests to pass. Results are recorded in the A5 report. Real firmware evidence remains required before enabling the affected features; it is never replaced by an emulator count.

## Recorded decision

COMPLETE — Phase A read-only software, verified source `797ad4cfd5d2f7acf47a7104479e9b4195613a85`. The final JVM/manifest/traceability, build/lint/signature, exact-APK API 33/35 runtime/process-death and post-test package gates passed. See VERIFICATION.md and generated VERIFIED_RESULTS.json for exact evidence. This decision does not enable or qualify any package mutation, real Shizuku/F7 backend, production signing or performance claim.
