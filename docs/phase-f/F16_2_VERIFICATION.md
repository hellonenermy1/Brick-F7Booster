# F16.2 · Brick F7 Apex

29 December 2026, 21:26 SGT. **Release blocked.** Open Games to import main-space games automatically. Max launches the verified app and closes Brick. Compare run keeps the return snapshot. GPU diagnostics now distinguish missing, denied and invalid readings and check a second driver source. 150 tests passed per emulator on API 33 and 35. POCO library coverage and GPU visibility remain unverified.

Private debug package `com.brick.f7booster.apex`, version 10034. Status only on main.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/40036afc3d009a76fcdfc0d73d63507fd192dce7) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52529093893) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52529093924) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52529093924/artifacts/18148217778)

Brick-F7Booster-PhaseF-Apex.apk · 581,956 bytes · SHA-256 `2ce86432aa8666713ef5ff2ee5211c5a8113519c80b59ff2b6342a726e35e363`

Debug certificate SHA-256 `bb2db4d3fbeb12ead68a2f298be2e1b278f27f20b66162141cc1d6deeb9f19d6`

## Changes and limits

The owner's Drift screenshot showed successful wireless CPU sampling and an unavailable GPU request. That result alone did not identify the reason. No personal screenshots or installed package list were uploaded to GitHub.

Games uses Android game category, app labels and launcher labels with 24 title hints. It recognizes additional punctuation and short title variants. The foreground scan deduplicates launcher packages, skips secondary UIDs and the app itself, binds entries to installation identity and version, and adds permanent protection. It grants no cleanup approvals. Confirmed entries are revalidated. Changed installations need manual confirmation. The five-second scan budget and 128-entry library can leave partial results. Long press to remove an incorrect title. Automatic scans respect removals. Add manually to reverse that choice. Label matching can produce false positives or omissions.

Max is the primary low-overhead launch option for every game. Confirmation still shows the package. It retains recovery, memory and heat checks. Sampling profile preferences remain separate. No hardware clocks, graphics settings, thermal limits or battery policies change. Cleanup, restriction and restoration remain disabled.

The standard wireless check tries KGSL gpuclk then the read-only devfreq cur_freq path if needed. The [kernel ABI](https://android.googlesource.com/kernel/common.git/+/53edfecef66bfa65882ae065ed1a52f466c88979/Documentation/ABI/testing/sysfs-class-devfreq) allows a driver target fallback. Reports separate requested and driver frequency, discard raw errors and leave GPU utilization unverified. This cannot establish game FPS. No bypass of denied access is attempted.

## Verification

Eight local validation scripts, JVM and Android lint passed. The initial launch comparison test could match the background comparison button by prefix. Renamed the action and required exact test clicks. Both full reruns passed. Eight additional tests cover names, profile and launcher eligibility, actual installed fixture discovery, duplicate prevention, removal and manual restoration, GPU fallback and invalid data, and launch choices. Both launch modes ran on both emulators. API 33 restored the disposable restriction and API 35 refused it. Compared 190 source files, v2 signature evidence, unchanged permissions, bundle hashes, individual test reports and installed APK hashes against the private Drive upload. Reviewed both Home screenshots. The physical POCO still needs a scan and a fresh wireless snapshot.
