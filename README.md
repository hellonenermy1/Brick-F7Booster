# F7 Game Booster V1

## Phase A5 — 19 December 2026 SGT

The read-only safety foundation is implemented at `5f56190804271fc714cbbf4904bc0ec4232c225c`. Final build is green; the post-test package gate and both emulator jobs are still being checked. No mutation release is claimed.

- [Phase A source](https://github.com/hellonenermy1/Brick-F7Booster/tree/v1-phase-a) · [PR #1](https://github.com/hellonenermy1/Brick-F7Booster/pull/1)
- [Master-aligned A acceptance](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/PHASE_A_ACCEPTANCE.md)
- [A5 changes, reasons, audit and limits](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a5.md)
- [Exact master and full paragraph trace](https://github.com/hellonenermy1/Brick-F7Booster/tree/v1-phase-a/docs/spec)
- [JVM/manifest/traceability run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50490511405): 1948 JVM assertions, five manifest methods, exact master SHA and all 19 sections/24 findings/64 paragraphs checked.
- [Android/API 33+35/package run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50490511407): final build, lint, signature and manifest passed; remaining job results pending.

A5 adds one app-owned coordinator/recovery lifetime; persistent interrupted-session acknowledgement; pinned recovery UI; per-category live positive protection with unknown fallback; permanent install-identity selection; 23-key capability matrix; incremental advisory foreground tracker; profile guards; transaction authority model and no-caller-mode recovery review; verified-only archival; production caller/lease checks; bounded manual queue; process-death tests and complete post-test packaging. Every change has a reason and release boundary in the audit.

Master §17 defines A as the read-only foundation, with §09/§13 mandatory frozen fallback. Real cleanup is B, actual temporary restriction/restore backend is C, adaptation/benchmarking is D, complete UX/personalization/signing is E, and F7 field qualification is F. The model backend is test-only; production writes remain disconnected, unknown foreground/media/call/transfer/dependency evidence blocks intervention, and original P0 mutation-release findings are not falsely closed. No FPS/energy/overhead benefit, real Shizuku/F7 qualification, production signing or legacy-app restore claim.

## Historical A4 record

## Latest checkpoint — 19 December 2026 SGT

**Phase A4 diagnostics is built and verified. Full Phase A remains open.**

- [Phase A source branch](https://github.com/hellonenermy1/Brick-F7Booster/tree/v1-phase-a) · [Draft PR #1](https://github.com/hellonenermy1/Brick-F7Booster/pull/1)
- [Verified evidence and checksums](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/VERIFICATION.md)
- [Changes, reasons and all 24 audit findings](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a4.md)
- [Open Phase A acceptance work — issue #2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2)

| Implemented | Purpose |
| --- | --- |
| Typed read-only executor | Fixed commands, bounded output/time, serialized execution and cancellation |
| Validated memory/PSI adapters | Unknown stays unknown; report units/source/coverage without inventing FPS |
| Android diagnostics and package preview | User-triggered local inspection, static identity/protection reasons, no automatic approvals |
| Shizuku read-only AIDL service | Shell UID, caller UID/package/signer checks, nonce/replay/lifecycle guards |
| Recovery journal/coordinator and crash tests | Preserve unresolved state, block sessions, exercise exception and hard-process-death boundaries |
| Android build/manifest/signature/artifact pipeline | Strict lint, exact source and APK hashes, downloaded-byte verification, real emulator instrumentation |

### Verified results

Source `38454ead7de982f2eb916e661edae174ca70828e`; later documentation commit `3b777a4d0fc8d2e906e30eea83e9141ad1caef6a` changes no implementation.

- [JVM and manifest run 50343849217](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849217): 1822 JVM assertions, 5 manifest test methods, PASS.
- [Android run 50343849255](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849255): build/lint/manifest/signature PASS; emulator job 155304120232 actually executed four tests, `OK (4 tests)` at 01:01:37 SGT. Emulator job rebuilt the same source with its own debug key.
- [APK, exact source and reports](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50343849255/artifacts/17248260814): downloaded, ZIP integrity/digest and source/APK checksums verified. APK 214452 bytes, SHA-256 `8865f14092dd6f6bbabf0cab8b21170a929f3bc96fa61d0fa81a203a1fb24615`.

Earlier SDK/lint/dependency failures and the first emulator ADB transport failure are preserved in the audit; the failed emulator attempt ran zero tests. The corrected direct instrumentation run passed. No failed result is counted as a pass.

This is a separate read-only diagnostics app (`com.brick.f7booster.diagnostics`), with an ephemeral CI debug key. It cannot clean up/restrict apps or restore a legacy booster journal. Live protection/session integration and independent executor-owned recovery remain open in issue #2. No real F7/Shizuku, gameplay, battery or combined-overhead qualification and no performance-gain claim. Source stays on the phase branch; main is the progress register.

## Historical checkpoints

Previous verified A3 checkpoint — 2026-12-19, 00:29 SGT:

- [Phase A branch](https://github.com/hellonenermy1/Brick-F7Booster/tree/v1-phase-a)
- [Draft integration PR #1](https://github.com/hellonenermy1/Brick-F7Booster/pull/1)
- [A1 work and audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a1.md)
- [A2 work and audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a2.md)
- [A2 verified code commit](https://github.com/hellonenermy1/Brick-F7Booster/commit/319a488b0920a3b1913c0d656ac52d8438f7b8bc)

- [A3 work and audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a3.md)
- [A3 verified code commit](https://github.com/hellonenermy1/Brick-F7Booster/commit/987dade07304d90c750a44947cb489fc295881f8)

### Development log
| Checkpoint | Changes and rationale | Verification |
|---|---|---|
| A0 | Initial eight standalone Java policy modules | Local JVM suite: 1169 assertions, rerun 2026-12-19; not exact repository source |
| A1 | Imported eight classes; added six read-only modules for PSI, pressure, rotation, diagnostics, request validation and foreground evidence; CI and audit | [Push CI](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50337084272): 1091 assertions |
| A2 | Bound foreground evidence to game identity and observation timestamp; prevent replay, separate unknown lock from confirmed lock, add expiry hook, reject reused capability epochs | [Push CI](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50337415691): 1103 assertions, Java 17, completed 00:23:51 SGT |
| A3 | Bounded recovery journal codec, transaction transitions, revision-checked atomic desktop persistence, corruption rejection, startup interlock and regression tests | [Push CI](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50338455533): 1565 assertions, Java 17, 00:29:21 SGT; earlier strict-compiler failure fixed; [PR CI](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50338470173) passed |

At the A3 checkpoint, the store was a desktop prototype, not Android/executor-owned authority; missing or unresolved journal blocks the coordinator entry point. No automatic rollback or record deletion. Android integration, fault injection, signing and actual device qualification remain outstanding.

The test totals describe distinct suite versions, not cumulative coverage. At A3 there was no APK or Android integration. A4 adds those read-only components; privileged mutations, measured FPS gains and P0 closure remain unclaimed. All 24 original audit findings remain tracked in the phase audit. Original alpha source and device qualification remain outstanding. A0 original tests/archive are not yet fully mirrored here. Main is the progress register; unfinished phase source remains on its dedicated branch.

## Workflow
Each phase uses its own branch, timestamped change report, rationale, audit findings, test evidence and blockers. Main tracks progress; only validated changes merge. Never force-push or silently close P0 findings. No personal device identifiers, signing secrets or private diagnostic data in this public repository.

Roadmap: A core safety, B cleanup, C transactional restrictions, D measurement, E UI and packaging, F device qualification. Persistent writes remain disabled until independent executor and journal authority plus device gates pass.
