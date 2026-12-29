# F12 protection review · Brick F7 Guard

28 December 2026, 22:54 SGT. **Release blocked.** Private debug installation `com.brick.f7booster.guard`, build 10028. This build adds evidence that can prevent intervention. No reading or combination of readings authorizes closing an app. No privileged merge.

[Tested source](https://github.com/hellonenermy1/Brick-F7Booster/commit/5b5d9500cdeac0bc0311e3716b98d6caf2cefb40) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52318692967) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52318692902) · [Temporary evidence bundle](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/52318692902/artifacts/18060416970)

Brick-F7Booster-PhaseF-Guard.apk · 524,133 bytes · SHA-256 `83f3f2acb496a67dde546c69d59c38d6a71d5ae5c50a07e9c17bdaaec6bca29f`

Debug certificate SHA-256 `373b6711423a40df84cfce3ae3a6bc20feded195a69e4f77ae43a97a97f7e932`

## User flow

In the main space open **Protect → Check device protections**. Keep the activity visible for about one second. No wireless pairing, microphone permission, game or call is required. A protected row indicates a positive hint. An unverified row means that inactivity remains unproven. To inspect an individual installation, use **Protect → Check one app for cleanup blockers**. Check the package and signer before selecting. No target is enrolled by inspection.

## Decisions and coverage

| Path | Change | Remaining uncertainty |
| --- | --- | --- |
| DeviceGuard | Independent calls for communication mode, music, recording activity and playback usage. Audio configurations are reduced to flags. A failed query cannot discard a different positive observation. | Audio mode can include a ringtone. Short events between samples, remote casts and muted sessions can be missed. Playback and recording flags do not identify an owner. |
| DeviceGuard.check | Two endpoint observations with a 900 ms interruptible wait on the worker. Positive hints from either endpoint survive. | A user-requested snapshot cannot establish continued coverage. There is no background monitoring. |
| Network | A rise of at least 256 KiB/s in either direction across 750–2,000 ms triggers a possible-transfer warning. Unsupported, reversed or untimely counters cannot establish inactivity. | This threshold is an engineering heuristic. Streaming and background sync can trigger it. Slow or paused transfers can be missed. No filenames, packets or per-app network attribution. |
| CleanupReview | Main-space user 0 can inspect an ordinary installation with extra profiles. Identity is rechecked and the strict live session gate remains in place. | No access to Second Space or cloned app identities. A visible profile count alone cannot establish safety. |
| LiveSafety | Independent checks for home, keyboard, phone, SMS, accessibility and admin roles. Verify single-UID package ownership. Protect declared sync adapters, account authenticators, telecom services, voice interaction, notification assistants and credential providers. | Declarations indicate capability. Role visibility and active service enumeration are incomplete. |
| WirelessReader and AppComparison | Carry first audio observations into the final per-target review. Preserve positive foreground, backup, home, receiver and transitional hints across every sample including retries. | No exclusive-window claim. Device-wide activity can conservatively protect multiple rows. The network test is omitted in the wireless comparison to avoid attributing debugging traffic. |
| Privacy | No new manifest permissions, recording, notification listener, always-on service or remote endpoint. The new check does not persist raw traffic counts or audio details. | Existing comparison history may retain a generic PROTECTED decision. Full phone reports still contain build and device metadata. |

Android API references for [playback and recording configurations](https://developer.android.com/reference/android/media/AudioManager) and [aggregate network byte counts](https://developer.android.com/reference/android/net/TrafficStats). The original master crosswalk remains intact. This work advances A03, A06, A09, A18 and A20. Physical qualification remains open.

## Verification

- Exact source comparison covered 163 tracked files. Checked workflow archive digests, per-file checksums, APK manifest, v2 signature report, debug signer, same APK input hash per emulator, suite hashes and executed counts. The private Drive file was compared against the verified APK hash.
- JVM safety ran 2,188 assertions, 500 race rounds with 4,000 submissions, 288 restriction checks including 35 journal interruptions and 1,028 scheduler checks. Android build and lint passed.
- API 33 and 35 each ran 102 instrumentation tests. The 11 Guard tests on each API cover quiet input, partial API denial, unknown mode, transient activity, audio categories, threshold boundaries, invalid counters, sensitive UID states, service roles, device observation and cancellation. Raw test names were matched to the new test methods.
- Both emulator field reports retained BLOCKED and no mutations. Tests do not validate POCO API 37 behavior, real call or transfer recall, app-specific attribution, exclusive foreground, restoration fidelity or resource cost during gameplay.

## Outstanding work

Keep cleanup, restriction and restoration disabled. Real HyperOS validation needs separate positive and quiet controls for local playback, casting, communications, navigation, VPNs, transfers and split windows. Check false alarms and missed events with both extra profiles present. F11's combined resource target remains open. The wireless comparison has extra audio queries and retains the same time budget. On failure or expiry no action is available. The [phone guide](PHASE_F.md) describes optional steps.
