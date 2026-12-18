# F7 Game Booster V1

Development repository. **Not a released Android application.**

## Latest checkpoint — 2026-12-19 SGT, Phase A4
Read-only Android diagnostics, Shizuku read service, installed-package protection preview, typed command lane, recovery coordinator and hard-crash tests are implemented on the phase branch. JVM and manifest gates pass. Android build/emulator qualification is in progress; Phase A is not yet signed off.

- [A4 implementation, rationale and all 24 audit findings](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/2026-12-19-a4.md)
- [Latest A4 source checkpoint](https://github.com/hellonenermy1/Brick-F7Booster/commit/86bcbdb358a43822b08a29b4ea9bd3afc4c64555)
- [Verified JVM + manifest checks](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50342719274): 1822 JVM assertions, 5 manifest test methods.
- [Android compilation/lint/APK/emulator run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50342719300): pending; do not infer success.
- [Remaining device qualification](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-a/docs/phase-a/DEVICE_TESTS.md)

A4 rationale: replace advisory policies with a real bounded read lane and Android diagnostics, test recovery across exception and hard-process-death boundaries, preserve unavailable measurements, and keep all package mutations disabled until their independent authority and device gates are proven. Separate diagnostics application ID preserves the existing app; it cannot restore a legacy app journal. No FPS or performance improvement claim.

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

A3 store is a desktop prototype, not Android/executor-owned authority; missing or unresolved journal blocks the coordinator entry point. No automatic rollback or record deletion. Android integration, fault injection, signing and actual device qualification remain outstanding.

The test totals describe distinct suite versions, not cumulative coverage. No privileged mutations, APK, Android integration, measured FPS gain or P0 closure. All 24 original audit findings remain tracked in the phase audit. Original alpha source and device qualification remain outstanding. A0 original tests/archive are not yet fully mirrored here. Main is the progress register; unfinished phase source remains on its dedicated branch.

## Workflow
Each phase uses its own branch, timestamped change report, rationale, audit findings, test evidence and blockers. Main tracks progress; only validated changes merge. Never force-push or silently close P0 findings. No personal device identifiers, signing secrets or private diagnostic data in this public repository.

Roadmap: A core safety, B cleanup, C transactional restrictions, D measurement, E UI and packaging, F device qualification. Persistent writes remain disabled until independent executor and journal authority plus device gates pass.
