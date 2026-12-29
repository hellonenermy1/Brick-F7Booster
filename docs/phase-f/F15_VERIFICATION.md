# F15 · Brick F7 Orbit

29 December 2026, 19:13 SGT. **Release blocked.** Private debug build 10031, package `com.brick.f7booster.orbit`. The phase branch holds implementation and evidence. Main receives status documentation only.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/8bdc60a3b4792df30fec77d3e7015a38d8c9f2c0) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52507116946) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52507117003) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52507117003/artifacts/18137134820)

Brick-F7Booster-PhaseF-Orbit.apk · 550,564 bytes · SHA-256 `8a48f78b219fa7e739b27af4b9f020449a91e4395f5fa47c4fcde8f8d27e05a1`

Debug certificate SHA-256 `a2e7009910b4f4b0cb0dc77ffd24e9fe1ec5cd388af4c4a5c049d87cdb1bf3a1`

## Interface and rationale

The previous horizontal strip could hide Settings on a narrow device. Five labelled destinations now share the bottom edge. Each has an icon, selection state and a text label. The app restores the active tab on recreation. A compact recovery row above the scroll area keeps unresolved records and interruptions accessible without notification access. Tap it for the full review.

Home separates local checks from optional wireless debugging. A lavender card shows the available memory in GiB and a dial calculated from Android available and total memory. Values outside the valid range produce an unavailable reading. Thermal status uses the platform constants. The card reads once on start and on tap with a local timestamp. It does not poll. The dial is neither freeable RAM nor a performance score. The two primary actions run the phone report or the 20-second sample. Game selection and the wireless tools remain independent.

The report summary indicates whether it contains a wireless snapshot. If absent, inspect again and capture within 60 seconds in the same activity without switching away. This addresses ambiguity seen in the earlier Lens Plus report. The original omission could not be reproduced from that text alone. Orbit keeps the existing expiry and cancellation rules. It retains the separate native pairing flow and cannot use a previous build’s keys.

## Checks and defects

- The first build failed lint on the numeric thermal switch and hard-coded loading text. The next run caught a launch crash when system bar styling accessed the window before its decor existed. The corrected build applies styling after installing the content. No test was waived.
- Eight local Python validation scripts passed. The local host lacked javac. GitHub ran the JVM suite, including 2,188 foundation assertions, 288 restriction checks with 35 journal interruptions and 1,028 scheduler checks. Android lint passed.
- 126 instrumentation tests passed per emulator on API 33 and 35. Five new tests cover valid percentages, rejected input, all five destinations, tab restoration and access to Home controls. Reviewed both default portrait screenshots. API 33 renders the cards flush with the edges while API 35 shows wider margins. All five navigation labels and both local actions were visible on each.
- Compared all 181 files in the source artifact with the tested tree. Verified APK signature v2 evidence, unchanged F14 permission list, bundle and instrumentation report hashes, matching installed APK digests and the private Drive checksum. A limited DEX string check found no fixture kill command, force-stop, AppOps write or Shizuku provider markers.

## Portrait Home review

29 December 2026, 20:29 SGT. The user’s POCO F7 screenshot passed the portrait Home layout check at the displayed scale. All five navigation labels, recovery status, memory card, local actions, game selector and wireless controls fit without visible clipping or overlap. Orbit showed read-only mode and no saved pairing. This visual review covers one dark-theme frame. It does not verify button behavior, measurement accuracy or wireless access. The screenshot remains private.

## Evidence still needed

This covers UI work from section 12 of the [audited specification](../spec/F7_Booster_V1_Master_Specification_Audited.txt). The earlier Anchor rehearsal remains user-reported simulation evidence. No large-font matrix, game benchmark, GPU reading or live recovery qualification is inferred. A fresh POCO check should cover larger fonts, tab changes, rotation and notification pairing. API 35 still refuses the disposable restriction because exact restoration is unqualified. Cached cleanup, live restrictions and restoration remain disabled. Secondary profiles and clones remain excluded.
