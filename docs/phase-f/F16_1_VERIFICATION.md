# F16.1 · Brick F7 Drift

29 December 2026, 21:01 SGT. **Release blocked.** Gaming mode opens the verified main-space launcher and finishes the Brick activity. Open game retains the return comparison. Home adds battery, wireless system CPU and an optional GPU clock request. 142 tests passed per emulator on API 33 and 35. Physical resource savings and GPU access remain unverified.

Private debug package `com.brick.f7booster.drift`, version 10033. Status only on main.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/5476544ca2c879f442ccf502a856e2d8b5fd2753) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52524818772) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52524818766) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52524818766/artifacts/18145779852)

Brick-F7Booster-PhaseF-Drift.apk · 569,136 bytes · SHA-256 `ff34573079556a8899f976c66bf878d9bb84b900ddd3eb579b24c2f6f19018f5`

Debug certificate SHA-256 `31ece26ee2956918cf0eea7e30ffcefe2ad834da920ce073fc69bca8a0d1f2cd`

## Design and evidence limits

The user requested lower gaming overhead and visibility beyond RAM. Launch checks still verify the selected installation, profile, recovery, memory, heat, confirmation age and screen. Gaming mode discards the return baseline, cancels the snapshot callback, clears pending UI work and finishes the activity after launch dispatch. Normal lifecycle cleanup stops the monitor, unregisters listeners and shuts down the worker. There is no new service, poller or overlay. Android can retain a [cached process](https://developer.android.com/guide/components/activities/process-lifecycle). Activity destruction does not establish zero CPU, graphics or RAM use. No automatic cleanup, restriction or restoration enabled.

Battery uses Android charge data when the dashboard refreshes. CPU uses the existing aggregate wireless interval. During standard wireless inspection only, a fixed read checks the optional [KGSL requested clock](https://android.googlesource.com/kernel/msm/+/android-msm-bullhead-3.10-marshmallow-dr/Documentation/arm/msm/kgsl-sysfs.txt). The 1 MHz to 3 GHz parser bound filters implausible inputs. Driver semantics on this firmware remain unverified. Invalid, denied or absent values never become zero load. A clock is not GPU utilization or game FPS. The optional report field is separate from the unverified GPU capability. The app comparison path skips the extra read. Displayed wireless tiles expire after 60 seconds or on leaving.

## Audit

Eight local validation scripts, JVM suite and Android lint passed. Both emulator suites exercised the launcher, activity destruction, ordinary return path, stale and denied data, numeric validation and GPU reporting separation. Reviewed both Home screenshots. API 33 restored the disposable test state. API 35 declined the restriction. Checked all 187 source files, report hashes, v2 signature evidence, unchanged permissions and matching hashes for installed APKs and the private Drive copy.

The owner has not tested Stride or Drift yet. Verify readings and paired overhead on physical API 37 before making performance claims. Drift is a separate package so wireless inspection requires its own pairing. Neither launch choice needs it. [Full self-test](FINAL_SELF_TEST.md) remains deferred.
