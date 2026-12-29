# F2 verification record

## Phase F2 · Built-in Wireless debugging

20 December 2026, 20:10 SGT. Private, read-only test build. **Release blocked.** Use Brick F7 Wireless on the main space. Shizuku is no longer required. Leave Second Space and Dual Apps intact. [Phone steps](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/PHASE_F.md) · [Audit and limitations](https://github.com/hellonenermy1/Brick-F7Booster/blob/v1-phase-f/docs/phase-f/F2_VERIFICATION.md) · [Draft #7](https://github.com/hellonenermy1/Brick-F7Booster/pull/7)

- [Tested source 821de0b790](https://github.com/hellonenermy1/Brick-F7Booster/commit/821de0b790affd6f6ab7379b5fae548dd2e213ab) · [JVM](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50622645811) · [Android](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50622645809) · [Temporary package](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50622645809/artifacts/17364319464)
- Brick-F7Booster-PhaseF-Wireless.apk · 2,789,839 bytes · SHA-256 `cac7c806b760ed87d9759c46994d5066e8ad4e55b96cb6e54415caa0a965f42d`
- Both emulator controls stayed blocked. A loopback test covered TLS client authentication and rejection of incomplete pairing. Full wireless pairing, shell reads and hardware performance on HyperOS remain unverified.

## Decision and scope

The owner requested standalone Wireless debugging. This supersedes the Shizuku transport for this branch. The audited master is unchanged. Optional loopback TLS is the reason for INTERNET permission. The permission itself is broader than loopback. No remote host or command text input is exposed. Code restricts the address to 127.0.0.1, checks the port, and uses a single, timed socket. There is no automatic pairing, scan or background shell. Closing the socket leaves Android pairing in place until revoked.

User 0 and exclusive profile visibility are separate checks. Reading from the main unmanaged user no longer depends on a single visible profile. The count cannot identify hidden spaces. A second active Android user, root, unknown shell UID and inconsistent reports are rejected. Existing stricter game and cleanup gates remain in place. The report includes snapshot age and source status. It excludes the port, pairing code, key, account names and app inventory.

## Audit

- Removed Shizuku dependencies, provider and exported binder path. Replaced the three bridge observations. The manifest gate allows only INTERNET and QUERY_ALL_PACKAGES and a single launcher. User actions trigger every read.
- The app uses Android Keystore, standalone Conscrypt, libadb-android and spake2-java with pinned source revisions and Bouncy Castle. Preparation modifies the upstream transport to require TLS, restrict sockets, remove peer logging and check a self-signed RSA leaf. After the first successful inspection the daemon key is pinned until pairing again. First use depends on a trusted phone and correct port. A local imposter could supply misleading readings. No snapshot authorizes an intervention.
- Explicit inspection checks shell UID 2000 and active Android user 0 before reading memory and pressure. A second user check guards the returned snapshot. Unsupported sources remain unknown. A watchdog closes the socket at five seconds. Leaving the app discards the result. Read-only session authority remains unavailable between requests.
- Report hashing now streams bounded blocks. Initial universal debug build measured 15,149,539 bytes. Final size is 2,789,839 bytes. The master target below 3 MiB was met. APK validation has a separate 32 MiB safety cap. Steady PSS, CPU, frame time, energy and system-server impact are unmeasured on the target phone.
- 2,188 foundation assertions, 500 concurrency rounds, 288 restriction checks and 1,028 scheduler checks passed. Both API 33 and 35 installed matching APK bytes. Each ran 34 instrumentation tests. The loopback fixture checks TLS 1.3, the client certificate and first packet, then drops the connection. It does not emulate successful adbd pairing. Both exported emulator controls remained BLOCKED. Privileged experiments use only the separate disposable test app in CI.
- Full pairing, reconnect after daemon changes, revocation, independent foreground evidence, protected apps and media, notifications, firmware-specific recovery, operator signing, external dependency and license review and P0 closure remain outstanding. No cleanup, restriction, restoration or performance claims. Keep issue #2 open and PR #7 in draft. No raw phone evidence committed.

The source archive matched all 135 tracked files. Both emulator APK hashes matched the final download. All 65 package checksums passed. Emulator snapshot PSS was 35,840 KiB on API 33 and 43,231 KiB on API 35. Neither sample establishes the combined steady-state target below 35 MiB.

## Earlier runs

[Android 13 on an earlier universal build](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50621756139) failed the disposable process absence check. Android 15 passed that run. The unchanged check passed on both APIs in [the subsequent TLS fixture run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50621969417). The earlier failure remains a reproducibility concern. The initial shrinking builds found optional legacy transport stubs and test annotations. The final rules name only those legacy types and scope the two compile-only annotation exceptions to AndroidTest.

## Reproduction

Use tools/prepare_wireless.py before the Gradle tasks in .github/workflows/android.yml. The test build is com.brick.f7booster.wireless version 10015. Keep previous installations intact.

- Debug signing certificate SHA-256 `4a3ca9f78749127a4005676379cd132676d4e2736c1d660a0e7d2b76526cebba`
- Source archive SHA-256 `51867c812b4322495ed2c808b02baef2cc3f2e38b965fb8a35baf802b3bec186`
- Verified package SHA-256 `467636b96a495f2608f26a034f69be2c597373e2ea3f3e7463d2cf6433b4cc57`
