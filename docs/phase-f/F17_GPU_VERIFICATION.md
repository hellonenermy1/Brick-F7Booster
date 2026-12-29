# F17 · Cadence GPU · diagnostic audit

30 December 2026, 01:03 SGT. **Release blocked.** Cadence GPU checks clock and utilisation independently with KGSL, devfreq and a bounded Perfetto fallback. Failed sources cool down. 181 tests passed per emulator on API 33 and 35. POCO readings still require owner verification.

Separate debug install `com.brick.f7booster.cadencegpu` (10037). The earlier Cadence build was signed by its own ephemeral test key. This build can coexist with it and requires a new pairing. No new Android permissions or services. This is a GPU reading change only. There is no GPU tuning or FPS intervention.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/0b05b670710f57479630e867c59e6f25e7afc56a) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52568884959) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52568884963) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52568884963/artifacts/18166580656)

Brick-F7Booster-PhaseF-CadenceGPU.apk · 619828 bytes · SHA-256 8c242ed0150662750189d3500a4867f4af87a3fb4ae6b26812c734c8d6f24c69

## POCO F7 check

1. Install the application APK in the main space. Keep old installations and their data until you decide to remove them. Open **Brick F7 Cadence GPU** and allow notifications.
2. Tap **Pair by notification**. In Android Wireless debugging, tap **Pair device with pairing code**. Keep that dialog open and submit the six digits in the notification. Never send the code to anyone.
3. Tap **Find connection and inspect**. Check the GPU clock tile and the GPU busy line beneath the three metrics. Tap the busy line for **GPU diagnostics** within 60 seconds. Hold the details to copy them. No game needs to be running.
4. If a result is missing, read the method log. A cooldown entry describes a previous observation, not a fresh access attempt. A `Run phone check` export within the snapshot window also carries the method log. Share only the GPU section. Turn wireless debugging off after testing.

## Source inventory

All paths are read by fixed local ADB shell commands under UID 2000, user 0. K below means `/sys/class/kgsl/kgsl-3d0`. These are candidates. Each path depends on the installed kernel and its access policy.

| Log label | Source | Treatment |
| --- | --- | --- |
| DRIVER | K/devfreq/cur_freq | Decimal Hz, possible target |
| REQUEST | K/gpuclk | Requested Hz only |
| MHZ | K/clock_mhz | Whole MHz, scaled to Hz |
| CLASS | /sys/class/devfreq/kgsl-3d0/cur_freq | Decimal Hz if exposed |
| BUSY | K/gpubusy | 100 × busy / total, positive total and busy within total |
| PERCENT | K/gpu_busy_percentage | Percentage |
| LOAD | K/devfreq/gpu_load | Percentage candidate |
| DEVICE_LOAD | K/gpu_load | Percentage candidate |
| CLASS_LOAD | /sys/class/devfreq/kgsl-3d0/gpu_load | Percentage candidate |
| Perfetto | `linux.ftrace` | GPU 0 power/gpu_frequency kHz and kgsl/kgsl_gpu_frequency using separate plausible Hz and kHz bands |
| Perfetto counters | `gpu.counters` or a validated suffixed producer | Discover recognised numeric IDs from the registered descriptor. Require percentage or frequency units without denominator. Ignore other GPU IDs. |

Only a fresh, bounded numeric result is displayed. A valid zero busy fraction can mean idle. A zero clock, empty response, invalid denominator, ambiguous counter units, missing event or access denial is never converted into a zero measurement. A driver target, event, utilisation estimate and game rendering speed describe different things. Vendor calibration and the driver averaging window remain unverified. The general GPU capability therefore stays unverified while its reason includes the readings.

## Fallback, privacy and limits

- Each metric has its own preferred method. Try the previous success first, then eligible alternatives once. Never replay a last value as current. A firmware fingerprint change clears method preferences. Temporary path failures cool down for 15 seconds. Denied and missing paths wait six hours. No scheduled retries or boot work.
- A foreground wireless inspection can query Perfetto if direct sources leave a gap. Skip a reported active trace. Request only the missing metrics for 350 ms with a 64 KiB buffer and a 50 ms counter period. Service-state and trace replies are separately capped at 192 KiB. The trace goes to stdout, is decoded in process and is never saved or uploaded. No trace clearing, guardrail override or system setting change.
- Perfetto cooldowns are 15 seconds after success, 60 seconds for another trace, two minutes without usable samples, ten minutes for invalid or unavailable responses, 30 minutes without a matching source and six hours for a missing command. The existing five-second wireless budget still applies. Existing optional in-game checks read at most one eligible busy file per sample and never start Perfetto. Max does not run these checks.
- Diagnostic labels distinguish denied, absent, malformed, idle, missing producers, no transition, active sessions and budget limits. When the tool emits no usable bytes, the application cannot distinguish vendor refusal, unavailable service and timeout reliably. Shell transport failures can end an entire inspection. No unsupported claim about the exact SELinux rule is made.
- The work assumes a single Adreno GPU. The KGSL event scale and vendor percentage paths are provisional until compared on-device with an independent instrument. The readings cannot safely drive automated changes.

## Other interfaces reviewed

[Perfetto GPU sources](https://perfetto.dev/docs/data-sources/gpu) and [CLI](https://perfetto.dev/docs/reference/perfetto-cli) document the automatic system trace path. [Android System Tracing](https://developer.android.com/topic/performance/tracing/on-device) is a user-facing recorder using Perfetto. Cadence does not operate its UI or start a second recording. [Android GPU Inspector](https://developer.android.com/agi/sys-trace/system-profiler) and [Snapdragon Profiler](https://www.qualcomm.com/developer/software/snapdragon-profiler) are external profiling workflows, useful for comparison. No supported embedded live reader was identified in [Xiaomi's GPU controls](https://www.mi.com/uk/support/article/KA-36425/). The app does not automate any vendor UI or call undocumented services.

Android GPU headroom, temperatures, memory, SurfaceFlinger latency, GPU work per UID, supported frequency lists and driver metadata are not substitutes for device-wide current utilisation or frequency. No conversion from those sources is performed. Android shell access is not a guarantee of KGSL or trace access. There is no root fallback, change to SELinux, driver write, permission override or modification of Game Turbo or WildBoost.

## Verification

Checked the source tree of 203 files, workflow artifact digests, installed APK digests on both emulators, per-suite result hashes, bundle checksums, APK v2 evidence, unchanged permission list and the private Drive copy. Certificate SHA-256 dff2644154b5e4cd52e4fb83ce4afd400802d03df184ebe50f5907285f92102a.

Android lint and JVM checks passed. Both emulators passed 181 instrumentation cases each, including 15 GPU tests using controlled inputs. Local decoder stress testing with 50,000 random buffers produced no accepted readings. No emulator test establishes actual Adreno calibration.

The first emulator run caught the loss of the clock-only warning. Restored it when no utilisation is available and retained the original regression test. Both final emulator runs executed the Android shell Perfetto query and decoded the live trace with the production parser. API 33 returned 1,021 bytes and API 35 returned 1,242 bytes. Neither supplied a usable clock or load value. This validates transport and missing-data handling only. The test uses emulator ADB and does not qualify the phone’s own wireless connection or vendor kernel.

No physical POCO F7 was connected to this build during development. A confirmed resolution requires the owner's diagnostic result. A missing result for either metric is a valid outcome on production firmware, not proof of a defective GPU.
