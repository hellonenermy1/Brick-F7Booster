# F16 · Brick F7 Stride

29 December 2026, 20:50 SGT. **Release blocked.** Private debug build 10032, package `com.brick.f7booster.stride`. Only progress documentation goes to main.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/968cd7583b553ad91338e01bf2db8609edfc226d) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52522912187) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52522912179) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52522912179/artifacts/18145282765)

Brick-F7Booster-PhaseF-Stride.apk · 564,320 bytes · SHA-256 `14e97445046c6ee01a19e8fd22516c9f77148dc9389df595318414ecf2667032`

Debug certificate SHA-256 `465c62029047e5a6c3deec0ceb3436b721f0bccee9bcdeb01d82252bf548eaaf`

## From a game preview to an optional launch

The Orbit game check only explained the session veto. Stride adds an ordinary Android launcher flow that needs neither wireless debugging nor access to another profile. It does not start a booster session. This advances sections 08, 12 and 13 of the [audited specification](../spec/F7_Booster_V1_Master_Specification_Audited.txt).

- **Check gaming readiness** samples Android available RAM, low-memory status, memory threshold, thermal status, battery charge and Battery Saver. It works without selecting a game. Battery below or equal to 15 percent and mild heat produce advice. Unknown charge is displayed as unknown.
- The launch path requires a confirmed saved installation, the primary reader, an empty recovery journal and no interrupted session. It rechecks package, user, UID, certificate, first installation time, version, update time and saved profile. The target must resolve to an enabled, exported, unsuspended launcher in the selected package and UID. The new explicit MAIN intent carries no extras, URI or shell command.
- The user taps **Open game** after reviewing the package. The screen must remain focused and full size. Confirmation expires after 30 seconds. A fresh snapshot within 1.5 seconds is required before dispatch. Locked or sleeping screens, invalid RAM readings, Android low memory, available RAM at or below threshold, moderate or worse heat and unknown thermal status prevent dispatch. These checks are advisory safeguards for this UI. Android offers no atomic guarantee against a package change between verification and launch.
- Return to the same stopped activity for a before and after card. Only device metrics and this process's CPU clock are retained in activity memory. No service, polling, new permission or game monitoring was added. CPU is relative to one core over elapsed time away, which includes transitions, other apps and sleep. It excludes the game and system services. Intervals below ten seconds omit CPU. Intervals over two hours or a changed total RAM reading invalidate the comparison. Rotation, process death or a return without a full stop may lose it. The card clears on leaving again.
- A fallback horizontal margin keeps the Home cards inset on older renderers. **Check selected game** remains a separate read-only session review. Existing device protections and the recovery rehearsal remain intact.

## Validation and limits

Eight local validation scripts passed. GitHub ran Android lint, 2,188 foundation assertions, 288 restriction checks including 35 journal interruptions and 1,028 scheduler checks. The initial API 33 run passed the new launch tests but the later disposable probe failed its cache and window checks. The same fixture had already been launched. The corrected run exercised launch last to isolate those controls. No condition or assertion was relaxed.

136 Android instrumentation tests passed per emulator on API 33 and 35. All ten new tests ran on both, including the no-game dialog and a real disposable launcher round trip through the confirmation UI. Reviewed both Home screenshots for the new button and margins. API 33 verified disposable restoration and API 35 refused an unqualified write. Compared all 185 files in the source artifact with the tested tree. Verified APK signature v2 evidence, unchanged F15 permissions, bundle and instrumentation report hashes, matching installed APK digests and the private Drive checksum.

The physical POCO F7 has not been tested on this build. Its prior F15 portrait screenshot and F14 simulated recovery result remain separate. The new path does not qualify real cleanup, exact AppOps restoration, exclusive game focus, cross-profile access, FPS, battery benefit or sustained overhead. The API 35 restriction probe must still decline the write. Stride cannot import Orbit pairing credentials. The local checks and launch need no pairing. In-place upgrades still require a consistent private signing identity and package.

The requested [full self-test](FINAL_SELF_TEST.md) is tracked for the final milestone. The ten new development tests cover this change and do not constitute that future feature.
