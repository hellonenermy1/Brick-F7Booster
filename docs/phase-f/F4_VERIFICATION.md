# F4 verification and release decision

## Phase F4 · Pair Check

21 December 2026, 08:43 SGT. Private read-only test build. **Release blocked.** Open Brick F7 Pair Check and select Pair by notification. Send the six digits in the Android reply. To skip discovery use the pairing port, one space and the six digits. Keep the pairing dialog open. Share only the short failure label. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F4_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source 57ecd002d5](https://github.com/hellonenermy1/Brick-F7Booster/commit/57ecd002d58bd9716c128192722483b3f7d76500) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50701865316) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50701865322) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50701865322/artifacts/17396592332)
- Brick-F7Booster-PhaseF-PairCheck.apk · 2,791,068 bytes · SHA-256 `36cda3e75f42dd2b68c8cd2e6d63c5696109e9a1ffc782afb4aa91f2acc91399`
- Both emulators tested matching, mismatched and interrupted pairing against a test peer. Physical POCO F7 pairing remains unverified.

## Rationale

The previous build reported a repeated generic failure. That report alone cannot identify where the real device stopped. A single digits-only reply still uses discovery. The optional two-part reply isolates discovery failures while keeping Settings visible. The port parser rejects host names, addresses, extra arguments and out-of-range ports. Every socket still uses loopback. The app saves neither the digits nor the port. The reply field may be visible to people nearby.

The notification and manual flow now distinguish the failing stage. P01 covers discovery, P02 local client identity, P03 the socket, P04 TLS or certificate validation, P05 secure pairing initialization, P06 handshake messages, P07 peer confirmation, P08 interruption or timeout, P09 library loading, P10 finalization and P11 permission or user scope. Failure labels localize the symptom. They cannot identify a bad code with certainty. The debug identity is separate from F3 due to ephemeral signing. Preserve old app data.

## Checks and gaps

The JVM suite passed, the manifest gate restricts the receiver and permissions and the emulators ran 36 instrumentation tests each. The additional test uses a synthetic peer on loopback with the pinned library and fabricated codes. It requires a complete matching exchange and rejects a mismatched code. The earlier interrupted TLS test stays separate. A peer implemented with the same library cannot independently prove Android daemon interoperability. The test peer is absent from the app APK. Both report controls stay blocked. No phone data was added to the repository. Keep issue #2 open. Real HyperOS discovery, successful pairing, connection, protected services, overhead and recovery remain outstanding. No performance tuning or user package changes are enabled.

- Package com.brick.f7booster.paircheck, version 10017
- Certificate SHA-256 `e45d9a45b7f6c9670954c3ba4c9a65d217889b4fa0eedd35befe7c7ac9dd48d6`
- Source SHA-256 `9301d8a80bb5323957b0dc8fcf966193c3b06d1be3c9b1eadb933529dd789ea6`
- Verified package SHA-256 `00da24a1489c8646decaaf9a4772ee204685a3d15f6911872c93980dec0e9d73`

## Reproduced failure and fix

[First complete exchange run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50701355606) failed with matching synthetic codes on both APIs using the Java backend. Android 15 rejected the peer message. Android 13 reported a broken pipe. F3 stopped its test before this exchange. The replacement uses the upstream Android JNI implementation with the exact spake2-c gitlink 0d15933e5ba3e662cb01245a7ac0dc9fca3eac31, built by NDK 27.2.12479018. The original matching and rejection tests passed without changing their criteria. All four native binaries have 16 KiB load segment alignment. ARM64 execution has not been tested. All 141 tracked files matched the source archive and all 65 package checksums passed.
