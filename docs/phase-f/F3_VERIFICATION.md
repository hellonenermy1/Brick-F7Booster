# F3 verification and release decision

## Phase F3 · Quick Pair

20 December 2026, 21:38 SGT. Private read-only test build. **Release blocked.** In Brick F7 Quick Pair use **Pair by notification**, leave the Android pairing dialog open and reply with the six digits. Tap the success notification for a connection check. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F3_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Tested source e37f046797](https://github.com/hellonenermy1/Brick-F7Booster/commit/e37f04679767fb77b94317f1bd02167aa31e6536) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50631672740) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50631672744) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50631672744/artifacts/17368900595)
- Brick-F7Booster-PhaseF-QuickPair.apk · 2,804,075 bytes · SHA-256 `3f763a226dd979b889735abcbf4b0f35e1a55a498f65b558f9c0e0a8a761d008`
- Android 13 and 15 emulator controls passed. End-to-end discovery and pairing with the real POCO F7 remain unverified. Keep manual ports available.

## Change and rationale

F2 required two ports and lost the active attempt on Activity stop. The pairing failure on the phone has no confirmed root cause. F3 removes the need to leave the Android pairing dialog to enter a code. Package com.brick.f7booster.quickpair version 10016 installs separately because the CI debug signing identity changes. Previous data and Android pairings stay separate.

The notification is opt-in and local only. Its explicit one-shot reply targets one non-exported receiver. A two-minute challenge limits reply lifetime. Android owns the inline editor and keyboard. The app does not save the code or echo it in the result. The app stores challenge and status information privately. No user evidence is included in the repository.

After the reply, Android network service discovery looks up the TLS pairing service for up to 3.4 seconds. Only addresses assigned to this device qualify. The client passes the discovered port to the loopback-only transport. The connection service has a separate lookup on return. If advertisements are unavailable, use Manual ports. Discovery may generate local multicast traffic. No remote shell destinations, boot listener, foreground service or continuous polling were added. F2 key storage, first-use limitations, shell identity checks and cross-profile restrictions still apply.

## Verification

- Specification traceability, negative manifest controls, report validator and JVM suite passed. The merged manifest restricts components to the launcher and private reply receiver. The permissions are package visibility, INTERNET and POST_NOTIFICATIONS.
- Each emulator ran 35 instrumentation tests against identical APK bytes. The notification test creates an actual notification, inspects its action, checks a leading-zero input, sends an invalid reply through the pending intent and verifies rejection and replay prevention. It also checks timeout arithmetic and remote address rejection. The TLS fixture drops the connection after the first pairing packet. Neither test completes real adbd pairing.
- Both emulator reports stayed BLOCKED. No game or phone performance claim. Physical permission prompts, actual notification keyboard behavior, mDNS visibility, successful pairing, reconnection, device overhead and protected-app continuity still need phone evidence. No cleanup, restriction or restoration backend is enabled. Release signing, independent review and issue #2 remain open.
- Debug certificate SHA-256 `8a5bf1e833991d96b04ab4da2a183a480820f9b30603929193df203f2e519d31`
- Source SHA-256 `ef95629cb0652ed0a5f4233cdae68cd2bfa5d776dd32f34e159285212acda34b`
- Verified package SHA-256 `6718ff0511b81b522430a7305e5cdfba409363168e325967041888b421fd561d`

## Regression history

[The first run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50631075612) exceeded the three-second reply deadline on Android 13. Foreground priority for the explicit reply broadcast passed the unchanged deadline on both APIs in the final run. This does not establish repeated reliability on HyperOS. No persistent foreground service is used. All 138 tracked source files matched the source archive and all 65 package checksums passed.
