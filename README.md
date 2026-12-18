# F7 Game Booster V1

Development repository. **Not a released Android application.**

## Latest checkpoint — 2026-12-19, 00:29 SGT (verified CI)
Phase A3: recovery journal and startup interlock implemented at JVM layer; safety-first read-only foundation remains in progress.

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
