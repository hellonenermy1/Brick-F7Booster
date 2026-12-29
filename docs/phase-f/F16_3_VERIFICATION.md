# F16.3 · Brick F7 Apex+

29 December 2026, 21:42 SGT. **Release blocked.** Apex+ adds Mobile Legends: Bang Bang, Clash Royale and Pokémon GO for 27 title hints. Max leaves Game Turbo and WildBoost under HyperOS control. 156 tests passed per emulator on API 33 and 35 after one API 35 comparison retry. POCO coexistence remains unverified.

Private debug package `com.brick.f7booster.apexplus`, version 10035. Main receives status only.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/1b74cdae25842a56aa2e37b1dd07e48b11f3b670) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52531048990) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52531048895) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52531048895/artifacts/18150275458)

Brick-F7Booster-PhaseF-ApexPlus.apk · 583,220 bytes · SHA-256 `ef90d1e28a4b489cd9b61fb772cbe4c7ff589ce99009afe04a20d38f9d3b7eac`

Debug certificate SHA-256 `382319219f7f1c1c978921ed8c53967cb1868f4db9952448ba81507af5631a14`

## Game library

Preserved the existing 24 suggestions and added three Google Play package hints plus exact normalized names. A title can be localized or missing accents. Package IDs assist discovery only. The app independently checks user, UID, exported activity, version, certificate and install identity before launch. The owner still confirms launch. Removed entries stay hidden until manually restored.

- [Mobile Legends: Bang Bang](https://play.google.com/store/apps/details?id=com.mobile.legends) · com.mobile.legends
- [Clash Royale](https://play.google.com/store/apps/details?id=com.supercell.clashroyale) · com.supercell.clashroyale
- [Pokémon GO](https://play.google.com/store/apps/details?id=com.nianticlabs.pokemongo) · com.nianticlabs.pokemongo

Only installed main-space apps can be added. The category fallback still recognizes games beyond these 27 hints. Title matching does not prove authenticity. Review unexpected matches. Max remains the main launch action. Compare run retains the return snapshot.

## Native controls

Section 10 of the audited specification requires preserving HyperOS behavior. Six defensive package exclusions keep known or possible Xiaomi control components out of automatic discovery, manual game selection and the launch path. This list is not an inventory of the owner's firmware. Apex+ dispatches an Android launcher intent and closes its own activity in Max. It does not register games with Xiaomi, change Game Turbo, select WildBoost profiles or alter CPU, GPU, battery or thermal policy. Neither root nor a new permission is requested.

The new automated source check flags common direct game mode, package, settings, thermal, AppOps and sysfs writes. Its scope is the 63 first-party Java files checked before dependency preparation. A source scan cannot prove OEM behavior, cover every possible command encoding or guarantee that Xiaomi will activate its own overlay. Protected-app intervention stays disabled.

## Verification

Nine local validation scripts, JVM tests and Android lint passed. Six new instrumentation tests cover the three additional labels, companion false positives, native launcher exclusions and suggestion counts. API 33 passed all 156 tests. API 35 initially timed out waiting for Check and open game during launchAndReturn. Max passed. An unchanged retry passed all 156 tests on API 35. The initial timeout remains unexplained. Verified all 192 source files, APK v2 signature evidence, unchanged F16.2 permissions, individual test report hashes, bundle integrity and matching APK hashes for both emulator installations and the private Drive copy. API 33 restored the disposable restriction and API 35 refused the write.

The POCO needs a Games scan to confirm the exact installed set. Compare the usual Xiaomi overlay and settings when opening the same game through its launcher and Max. Actual WildBoost activation, battery impact, GPU clock availability and performance benefit remain unverified. The [final self-test](FINAL_SELF_TEST.md) remains on the project plan.

## POCO F7 field follow-up

29 December 2026, 21:47 SGT. The POCO F7 owner saw all 24 original games and launched Call of Duty Mobile successfully. Game Turbo and WildBoost appeared to work during that launch. The three additional titles were absent from the list. Their main-space installation status is unknown.

This observation covers one launch. It does not establish a performance gain or confirm the active OEM profile. GameBook.discover checks main-space launcher entries and skips hidden packages. Check installation and visibility before diagnosing a detection fault. No code, permissions or release gates changed.
