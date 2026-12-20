# Phase D verification

## Phase D · Adaptive pressure monitoring and benchmarks

20 December 2026, 17:10 SGT. Start adaptive pressure monitoring on the diagnostics screen to inspect available memory, thermal state, stall counters and scan cost. Monitoring stops when focus is lost. **The phone APK is read-only.** Five alternating sampler pairs on each emulator measure overhead only. Real POCO F7 frame, power and safety evidence remains open under [#2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

- [Tested source 3bc0d8584f](https://github.com/hellonenermy1/Brick-F7Booster/commit/3bc0d8584f04279e73a6abff16206a68db413325) · [Measured costs and audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-d/docs/phase-d/D1_VERIFICATION.md) · [Draft PR #5](https://github.com/hellonenermy1/Brick-F7Booster/pull/5)
- [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50605357521) · [Android build and emulator tests](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50605357653) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50605357653/artifacts/17357622809)
- Diagnostics APK SHA-256 `c895df23c47cf9e2ee1002e47b081c7a0360486b9efb314d04704fc556b07a7b`. The debug signer differs from Phase C. Use a clean test environment and preserve earlier app data.

## Observed sampler costs

Each row compares five alternating pairs of a thermal status read and the same read with the visible diagnostics sampler and report formatting. Deltas are enabled minus control. The measurements include instrumentation overhead. No actual game was running.

| API | Median added wall ms | Median added thread CPU ms | Slowest enabled ms | Median process PSS MiB | Pairs |
| --- | --- | --- | --- | --- | --- |
| 33 | 10.358 | 2.102 | 57.501 | 19.44 | 5 |
| 35 | 13.352 | 3.412 | 17.553 | 23.36 | 5 |

| API | Pair | Order | A wall ms | B wall ms | A CPU ms | B CPU ms | B PSS KiB | Thermal A / B |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 33 | 1 | AB | 0.851 | 12.344 | 0.040 | 3.629 | 19844 | 0 / 0 |
| 33 | 2 | BA | 5.058 | 57.501 | 0.101 | 2.203 | 19893 | 0 / 0 |
| 33 | 3 | AB | 3.308 | 13.666 | 0.082 | 5.190 | 19907 | 0 / 0 |
| 33 | 4 | BA | 0.170 | 2.333 | 0.117 | 2.050 | 19924 | 0 / 0 |
| 33 | 5 | AB | 0.080 | 2.319 | 0.057 | 1.944 | 19939 | 0 / 0 |
| 35 | 1 | AB | 1.763 | 17.553 | 0.052 | 3.742 | 23698 | 0 / 0 |
| 35 | 2 | BA | 2.623 | 7.640 | 0.098 | 2.057 | 23817 | 0 / 0 |
| 35 | 3 | AB | 0.193 | 13.545 | 0.075 | 3.487 | 23925 | 0 / 0 |
| 35 | 4 | BA | 0.422 | 9.605 | 0.071 | 3.964 | 23989 | 0 / 0 |
| 35 | 5 | AB | 0.316 | 15.413 | 0.097 | 2.395 | 24219 | 0 / 0 |

The 35 MiB goal concerns combined steady memory. The app measurement includes the test harness and excludes system services. The 0.1% CPU goal requires steady gameplay time and wider coverage. Neither goal can be certified by these short samples. Missing cost readings cause backoff. The APK was 329,144 bytes against a 3 MiB goal.

## Checks and limits

- The source matched the uploaded specification hash. CI tracked all 64 paragraphs, 24 findings and 19 sections. See [scope and protocol](PHASE_D.md).
- 1,028 scheduler checks, 2,188 foundation assertions, 288 restriction checks, 500 concurrency rounds, 13 benchmark rejection controls, lint, manifest, signing and 26 instrumentation executions per API. The prior disposable B and C checks still run separately. No mutation grant was added.
- The initial local CPU threshold test accidentally used the longer quiet interval. The corrected test exercises a 60-second interval. The memory check now treats 858,993,459 available bytes as critical, just below 0.8 GiB.
- A separate local calculation test used 50 synthetic runs across five scenarios, including 30-minute streams. It checked all 1,143,750 intervals without claiming device performance. See the reproduction listing below.
- The analyzer reports individual pairs and robust frame summaries, with incomplete telemetry flagged. It relies on the operator to validate source, renderer, layer, trace integrity, matching and safety. No physical F7, live-game, Shizuku reliability, independent recovery, battery, thermal or protected-app qualification is implied. The monitor requires a visible screen, so a separate diagnostic session is needed for real game traces.
- The exact archive was checked against the tested checkout, the raw reports were compared to the summary and all 51 package hash entries were verified. The post-test audit and README are separate from the tested build.

| Artifact | SHA-256 |
| --- | --- |
| GitHub artifact | `60fc33adf4303687b3711fe840c084c48d07937148e2419ce78618b4f72e60dd` |
| Brick-F7Booster-PhaseD1-Verified-Package.zip | `4dd856064b1a8b60acfd40c84eba7c026bf85a71a25f88a9fb0c6d6244dc737b` |
| PhaseD-Exact-Source.zip | `0654981a9d7c28747dfae7737e96671095408873ade62060878bd58c1d726d49` |
| Diagnostics APK | `c895df23c47cf9e2ee1002e47b081c7a0360486b9efb314d04704fc556b07a7b` |
| Test APK | `860abfc605a92196b7ce7b9234d0e056612f13e23c240d0e8b6681025b26291e` |
| Signing certificate | `a6ee782c10c7b76667adf1d1401041e1aac43c97350152208c429ddf0955330b` |

## Supplemental synthetic validation

Run with PYTHONPATH=tools from the checkout. Values below are deliberately generated arithmetic controls.

```python
from paired_frames import analyze, MATCH, SCENARIOS
rows=[]
for group in SCENARIOS:
 for i in range(5):
  for arm in 'AB':
   dt=20 if arm=='A' or group=='baseline' else 16
   seconds=1800 if group=='long' else 60
   rows.append(dict(scenario=group,pair=i+1,arm=arm,position=1+(i+(arm=='B'))%2,
         source='FrameTimeline',verified=True,cooldown=True,match=dict.fromkeys(MATCH,'fixture'),
         interval_ms=[dt]*(seconds*1000//dt)))
report=analyze(rows)
assert not report['missing']
for scenario,output in report['scenarios'].items():
 assert len(output['pairs'])==5 and not output['coverage_and_checks']
 assert output['change_pct']['fps']['median']==(0 if scenario=='baseline' else 25)
 print(scenario,output['frame_signal'])
print(len(rows),sum(len(x['interval_ms']) for x in rows),'synthetic intervals')
```
