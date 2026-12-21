# F5 verification and release decision

## Phase F5 · Brick F7 Link

21 December 2026, 12:03 SGT. Private read-only test build. **Release blocked.** Select Pair by notification, open the pairing dialog in Wireless debugging and wait for Pairing port found. Enter the six digits in the notification. Both manual fields support this phone’s IP:port and port alone. Use the main Wireless debugging page for the connection port after pairing. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F5_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Source d343ba3c86](https://github.com/hellonenermy1/Brick-F7Booster/commit/d343ba3c86e73f0a74c8fbe94e4c5c7c09bd3b94) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50724601597) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50724601675) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50724601675/artifacts/17406210930)
- Brick-F7Booster-PhaseF-Link.apk · 449,165 bytes · SHA-256 `1984b43cb77d950ad37c8d1d5bb29ff601e73049e7fe530915c8ddb431ab32a2`
- Android 13 and 15 emulator controls passed. Real POCO discovery, pairing and live inspection require a phone check.

## Rationale and source comparison

F4 only accepted numeric ports. It began a 3.4-second lookup after the user replied. That combination made discovery failures difficult to recover from. The phone failure has no confirmed single cause.

Reviewed coldMEW/Hush [PairingService](https://github.com/coldMEW/Hush/blob/0881c72b8415247cbe1d8955d7b4db4f2db4c8af/android/app/src/main/java/io/coldmew/hush/PairingService.java), [AdbMdns](https://github.com/coldMEW/Hush/blob/0881c72b8415247cbe1d8955d7b4db4f2db4c8af/android/app/src/main/java/io/coldmew/hush/adb/AdbMdns.java), [AdbPairing](https://github.com/coldMEW/Hush/blob/0881c72b8415247cbe1d8955d7b4db4f2db4c8af/android/app/src/main/java/io/coldmew/hush/adb/AdbPairing.java), [AdbKey](https://github.com/coldMEW/Hush/blob/0881c72b8415247cbe1d8955d7b4db4f2db4c8af/android/app/src/main/java/io/coldmew/hush/adb/AdbKey.java) and [HelperControl](https://github.com/coldMEW/Hush/blob/0881c72b8415247cbe1d8955d7b4db4f2db4c8af/android/app/src/main/java/io/coldmew/hush/HelperControl.java). Brick independently implements the foreground discovery sequence, local interface check, bind-based stale-port check, Android TLS 1.3 and public exporter approach. No Hush source files, boot behavior, root mode or command helper were imported. Brick keeps its pinned Android pairing dependency, client identity in Android Keystore, certificate validation, daemon key continuity and read-only shell scope.

## Boundaries and verification

A non-exported short service replaces the receiver. FOREGROUND_SERVICE is added for a visible, user-initiated search capped at two minutes. The reply is private and one-use. The system keyboard can show the typed code. Search renews after 20 seconds. A bind probe on the advertised local port checks occupancy without connecting. Occupancy alone cannot authenticate the daemon. Pairing and connection lookup remain separate. Only a loopback client socket is used. No background boost or package changes are enabled. The new app ID keeps older debug installations intact.

The manifest, package identity, native inventory, source traceability and JVM suite passed. The same APK ran 37 instrumentation tests per emulator. Tests cover text input, local endpoint validation, port availability, notification rejection and replay, successful synthetic pairing, mismatch and interruption. No synthetic test establishes discovery or successful adbd behavior on HyperOS. Real-device measurements, protected services and independent recovery checks remain open. Keep issue #2 open.

- Package com.brick.f7booster.link version 10018
- Certificate SHA-256 `20fa6ce39505af12b9010ecd556934236ee99897d135a1e72c47affba3dfa069`
- Source SHA-256 `dc0d47725a9b3c17b86e7036e85e687c4f81379fa823af0b1effef5e549d2c3b`
- Verified package SHA-256 `534d335299e908daa33422661128247dd0e355e27f96b736ecfcfb51ec5cced3`

## Regression record

The [first F5 run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50723898256) exposed a race on API 33. The result could appear while the pairing window still looked active. Publishing both state changes together passed the unchanged three-second assertion on API 33 and 35. The final source archive matched all 142 tracked files and 65 package checksums passed. Connection errors C01–C06 distinguish missing pairing, a changed key, a closed port, TLS failure, missing connection advertisement and remaining inspection failures.

## Field follow-up · 21 December 2026, 12:11 SGT

The owner supplied a private F5 report. Its reported APK and signing certificate SHA-256 values matched the tested artifacts. A loopback TLS snapshot under shell UID 2000 and active user 0 was under six seconds old at export capture. The main-space check passed with two visible profiles and cross-profile actions disabled. This supports one successful inspection. It does not establish automatic port discovery, persistent connectivity, independent device attestation or a performance benefit.

Memory and I/O pressure passed the individual shell read. CPU and memory pressure stayed unverified. FieldReport.capture promotes only the three connection observations to the general matrix, so the individual I/O observation is absent there. Keep source-specific and general qualifications distinct in the next UI revision. The app PSS snapshot exceeded the steady-state target. Measure across repeated idle and inspection intervals before drawing conclusions. All 20 manual observations remain untested. The release block and operation gates stay unchanged. The field reviewer regression suite passed. No raw report or phone identifiers were committed.
