# Phase F · POCO F7 physical validation

20 December 2026 SGT. Read-only test build. The release decision is BLOCKED. The uploaded master §§00–06 and 11–17 require physical evidence, safe recovery, independent review and zero unresolved P0 defects. No emulator, self-report or historical 3DMark score can satisfy those gates.

## First check on the phone

1. Install Brick-F7Booster-PhaseF-Wireless.apk in the main space. This debug package uses com.brick.f7booster.wireless. Keep previous apps and their recovery records intact. Never install the AndroidTest APK on a personal phone.
2. Local diagnostics work offline. For the optional shell snapshot, use trusted Wi-Fi and enable Wireless debugging under Developer options. Open Brick F7 Wireless and Settings in split screen. On the Wireless debugging page tap Pair device with pairing code. In Brick enter only the pairing port after the colon and the six digits. Tap Pair this phone. Never share a pairing code or screenshot of it.
3. After pairing, return to the main Wireless debugging page. Enter the port from IP address and port in Connection port. Tap Connect and inspect. Repeat this step with the current port for subsequent reads. On success tap Run phone check within 60 seconds, then View JSON or Save report. Save privately before leaving the activity. Use the local report if unsuccessful. No game is needed.
4. Turn Wireless debugging off when finished. To revoke pairing, select the corresponding Brick-F7 entry in Paired devices and tap Forget. Stopping the app does not revoke the key. Any local snapshot expires for export after five minutes. A document provider may sync files saved to it.
5. Keep Second Space and Dual Apps intact. Primary user measures the app's current unmanaged user 0. Visible profiles are a partial count. Cross-profile operations stay disabled. Game selection and intervention previews keep their stricter profile gate.
6. Check the phone's actual model and HyperOS version manually. Recheck after an update or reboot. Display refresh rate cannot establish game FPS.

## Wireless boundary

INTERNET is needed for an optional local socket. No remote host input, mDNS discovery, silent reconnect, analytics, boot worker or Shizuku provider. The Android Keystore retains a non-exportable RSA identity. Pairing creates an Android debugging authorization. The diagnostic path uses only loopback TLS with fixed reads for shell identity, active user, system memory and pressure. A five-second watchdog bounds socket use. Closing the connection does not remove the pairing. Android generates a self-signed daemon certificate. The app checks validity, RSA size and self-signature, then remembers the first successful inspection key. If the daemon key changes, pair again. First use relies on the port you enter. A loopback response is not independent attestation of adbd or authority to change anything. A hostile local endpoint could simulate observations. Release stays blocked.

Build from the repository root with python3 tools/prepare_wireless.py before Gradle. This checks out fixed libadb-android and spake2-java revisions, compiles source without running third-party build scripts, removes legacy AUTH and plaintext connections, confines socket creation and selects standalone Conscrypt. The source archive includes the preparation script and requires those upstream sources. Review third-party license and distribution obligations before redistribution. APK size and steady memory remain qualification targets.

The report includes system build, display mode, battery, free space, memory, thermal state, app package digest and signer, capability matrix, recent shell source statuses if available, this app's recovery state and manual answers. It excludes serials, account or contact details, installed app lists, raw logs and messages. Display Hz is not game FPS. Field observations are snapshots. The shell check records source status and does not test any write.

## Manual observations and safety

Leave untested items untested. Use Record manual observations only for things you personally checked. These are user statements, not automated passes. Record each under consistent conditions, rerun the check and export before leaving or rotating the activity. Do not include private message contents. Check WhatsApp, Instagram, Discord, Telegram, Snapchat and Gmail delivery, Hush and AdGuard continuity, Spotify local and cast, calls, download and navigation, lock, split screen, PiP, notification shade, permission revocation, service restart and recovery review. Check only available services. Stop after any failure, severe heat, instability or uncertain recovery. Never interrupt essential activity for a test.

Visible-only diagnostics stop on loss of focus. These observations cannot demonstrate continuity during a future privileged session. A separate reviewed disposable-app protocol is needed for actual wireless shell identity, timing races, foreground/media detection, notification denial, update, reboot, disk failure, process death, unresolved journals, external conflicts and exact restoration on the real firmware. API 35 previously failed to restore an absent AppOps entry exactly. No live mutation backend or automatic recovery is enabled.

## Offline triage

Use Python 3 from an extracted trusted package. Check the package hashes before use. Run python3 field_review.py . Brick-F7-field.json and optionally append a matched runs.json. No downloads, installation commands or device modifications occur. The results are blockers, not attestation. Verify report origin independently. No raw phone reports belong on GitHub.

Follow docs/phase-d/PHASE_D.md in the source archive for measured frame intervals. Pair baseline and test with case, Game Turbo, blur, settings, brightness, replay, battery, network, room and starting temperature matched. Use at least five alternating pairs per baseline, CPU, memory, mixed and 30–60 minute scenario. Never manufacture heat. Record all failures and retain raw source traces. Validate layer, renderer, duration and frame coverage manually. Check within-pair changes and spread. Flag >2% median baseline FPS loss or >5% p95 increase, seek ≥5% p95 or 1% low improvement under contention. Evaluate battery, temperature, combined steady CPU <0.1% one core and PSS <35 MiB separately. The historical 4224/3803 result is context only. No benefit can be inferred from this build.

## Build and signing

Run sh core/run-tests.sh and python3 tools/test_field_review.py. The Android workflow builds both variants, checks the manifests and runtime components, rehearses offline signing on a throwaway key, then runs emulator controls. Keep the private release key offline. Never use the debug or rehearsal key as a permanent signing identity. See the Phase E signing procedure with the new Phase F application ID. Verify any pending changes in the originating app before migration. Never clear data as a signing workaround.
