# Phase F · POCO F7 physical validation

30 December 2026 SGT. Read-only test build. The release decision is BLOCKED. The uploaded master §§00–06 and 11–17 require physical evidence, safe recovery, independent review and zero unresolved P0 defects. No emulator, self-report or historical 3DMark score can satisfy those gates.

## F17 GPU diagnostics

Open **Find connection and inspect** after pairing, then tap the line under the metrics for per-method results. If the clock or utilisation is missing, a short Perfetto system trace may run automatically. See [GPU audit and phone test](F17_GPU_VERIFICATION.md).

## F17 Cadence

1. Allow notifications. Use **Pair by notification** for this separate installation, then **Find connection and inspect**. Check that the wireless snapshot completes. Leave the main Wireless debugging switch on.
2. Within five minutes, open **Games**, tap the game and tick **FPS test**. Tap **Compare run**. Max skips the test even when checked.
3. Play for 90 seconds. The private notification has a Stop button. Keep the game on screen and the phone unlocked. The test requests short presentation histories at about 45, 65 and 85 seconds. To avoid loading screens, start from an already loaded game when possible.
4. After the notification disappears, return through Recents. Read the last FPS card below the game button. Hold to copy. Results live in memory only. Repeat with the same game and comparable conditions to see the change from the previous complete run. A missing or ambiguous history leaves the reading unavailable.
5. A GPU clock denial can coexist with a driver busy estimate or valid presentation times. The driver ratio has an unknown averaging period. Neither CPU nor GPU load proves a cause. For suspected background competition, run **Compare background apps** before launching and check the readiness warning. No other app is stopped.

## Retained Apex+ launch behavior

Tap **Games** to scan. Mobile Legends: Bang Bang, Clash Royale and Pokémon GO now have package and title hints. Max remains the primary launch action. HyperOS controls Game Turbo, WildBoost and power management. Cadence does not change those settings or register apps with Xiaomi. No pairing is needed to scan or launch.

## Retained automatic game library

Tap **Games**. Cadence scans main-space launcher apps when the tab opens and saves games matching Android category or one of the 27 title hints. Verify the package before launching. Tap a row and choose **Max** to open the game and close Brick, or **Compare run** to keep return metrics. Neither changes graphics, thermal controls, hardware speeds or Battery Saver. Hold a row to change sampling profile or remove it from future automatic scans. Use **Add an installed game** for missed titles, hidden games or a changed installation.

For the GPU clock, pair Cadence and tap the metrics row. A driver reading may reflect the target frequency. Access denied, missing files and invalid or zero samples are reported separately. No GPU usage percentage or FPS is inferred.

## Retained F16.1 dashboard and Gaming mode

Battery charge and RAM refresh on entry or a tap on the RAM card. For CPU and the optional GPU requested clock, pair Cadence once, then tap the metrics row. Results expire after 60 seconds or on leaving. A missing, denied or malformed KGSL reading is unavailable. MHz describes a clock request, never load or game FPS. CPU is system-wide. No continuous sampler is added.

After selecting a game, tap **Check and open game**. **Max** asks Android to launch it, then finishes the Brick activity. No return comparison or new monitoring service runs. Android may cache the process. **Compare run** retains the earlier comparison path. Neither option changes device performance settings.

## Retained F16 local readiness and game launch

Tap **Home → Check gaming readiness** for a single thermal, RAM, battery and saver check. No game, pairing or new permission is needed. For a launch, tap **Choose a game → Add an installed game**, verify the package, then **Save and select → Check and open game → Compare run**. Opening is optional. A locked screen, low memory, uncertain readings, heat at moderate or above, interrupted session or recovery issue blocks the launch path. The explicit launcher is limited to the confirmed main-space installation.

After leaving the game, bring Cadence back from Recents. If the original activity survived a full stop, a temporary card compares the two device snapshots. It expires after two hours away. A short interval below ten seconds omits process CPU. This CPU figure covers only Brick during the interval, including transition costs. Elapsed time away can include other apps. The return snapshots are separate from the optional FPS test.

## Retained F15 dashboard

Open **Brick F7 Cadence GPU** in the main space. Tap the lavender RAM card to refresh available memory and thermal status. The dial shows available RAM as a percentage of total RAM. The time is the last sample, with no ongoing polling. **Run phone check** and **20s RAM check** need no pairing. The top recovery row opens details from any tab. Use the bottom bar for Games, Protect, History and Settings.

For wireless data, pair this separate install and tap **Find connection and inspect**, then **Run phone check** within 60 seconds without leaving the app. Check the summary for wireless inclusion. Release remains blocked.

## Retained F14 recovery rehearsal

In the main space open **Brick F7 Cadence GPU → Home → Run recovery rehearsal** below **Review recovery**. No game, pairing or new permissions are needed. Look for **Recovery rehearsal passed**. Run phone check in the same process to include the result. This reopens temporary files and simulates two interrupted restores. It does not alter another app or certify real Android restoration. A skipped run requires review. Keep previous builds and their data intact.

## Retained F13 cleanup assessment

Use **Home → Compare background apps** after pairing. Choose two or three apps, then **Compare run**. A single app also works through **Preview one app · CPU and cleanup**. No game is needed. Each row now compares two app CPU intervals with two corresponding system intervals. This is diagnostic evidence only. It never closes an app.

The experiment uses at least 8% of one core for the app and 75% across cores for the system, in both intervals. One spike is insufficient. A separate pressure sample is shown for context only. A missing system pair, changing processes or a long read can prevent a conclusion. The reads are sequential, so timing is approximate. Repeated overlap does not prove the app caused a slowdown. A protected app stays protected regardless of CPU rank.

The comparison pauses for low or critical RAM, abnormal or unavailable thermal state, screen lock or a sleeping screen. Recheck when conditions improve. No new privileges are needed. Completed checks retain only redacted metrics and the CPU pattern in **History → View saved comparisons**.

## Retained F12 protection check

Open **Protect → Check device protections**. Keep the screen open for about a second. No game, pairing or new permissions are needed. The result is a snapshot. Playback, communication, recording, navigation and alarm hints are device-wide. The network check watches for an increase of at least 256 KiB/s in either direction. This conservative heuristic may flag streaming, sync or unrelated traffic. Slow downloads and quiet intervals can be missed. Unknown signals keep intervention blocked.

**Check one app for cleanup blockers** adds the same review to a user-0 installation check. Additional profiles remain excluded. Wireless comparisons use audio hints around the CPU samples and preserve positive foreground evidence across retries. They omit the network burst heuristic to avoid counting their own wireless debugging traffic as transfer evidence. No activity details are added to saved comparisons or JSON exports.

## Retained F11 resource changes

Adaptive checks read total app PSS only. Graphics breakdown stays available in quick checks. Phone reports retain the full breakdown and reuse the same RAM, storage and thermal readings for the capability matrix. Unknown heat or Android low memory skips PSS. Closing Manual ports, switching tabs or leaving the screen removes the form and clears its code.


## First check on the phone

1. Install Brick-F7Booster-PhaseF-CadenceGPU.apk in the main space. This debug package uses com.brick.f7booster.cadencegpu. Keep previous apps and their recovery records intact. Never install the AndroidTest APK on a personal phone.
2. Open Brick F7 Cadence GPU. Choose Pair by notification and allow notifications. On the Developer options screen open Wireless debugging and enable it on trusted Wi-Fi. Tap Pair device with pairing code.
3. Keep the pairing dialog open. Expand the notification. When the pairing port is found, tap Enter code and send the six digits. If discovery stalls, tap Port + code and send the port from that dialog, one space and the code. Keep replies private. A visible foreground service runs for at most two minutes. Tap Cancel to stop the search.
4. Tap the success notification to connect. If the connection port cannot be found, leave Wireless debugging on and use the main Wireless debugging page. Paste the full IP:port from that page or just the port into Connection IP:port or port, then tap Connect and inspect. Pairing and connection ports differ. For manual pairing, use split screen and the IP:port in the pairing code dialog. Addresses must belong to this phone. Turn off wireless debugging after testing.
5. Keep Second Space and Dual Apps intact. Primary user measures the app's current unmanaged user 0. Visible profiles are a partial count. Cross-profile operations stay disabled. Main-space game selection is read only. Check selected game reports blockers without starting a session. Live session and write gates remain strict.
6. Check the phone's actual model and HyperOS version manually. Recheck after an update or reboot. Display refresh rate cannot establish game FPS.

## F17 saved checks

Open History → View saved comparisons. The newest five completed redacted comparisons are stored on-device by default. Select the text to copy it later, even after leaving the app. Disable future saves with the checkbox. Use Clear saved comparisons to erase the stored entries. This is separate from optional monitor history. No backfill from earlier builds. A failed connection produces no comparison.

NO_TICKS means stable counters did not advance in this short window. That cannot establish whether an app was frozen. NO_PROCESS requires both an Android absent state and an empty process list. HIDDEN means no process was visible. Other statuses distinguish changed processes, unavailable access, limits, timing, counters, format and identity. Partial estimates stay outside ranking. A valid second interval following a failed first can trigger one additional reading when time remains.

## F17 comparison

Open two or three ordinary apps in your main space and return to Apex. On Home choose **Compare background apps**, check their package names and tap **Compare run**. Keep the screen visible. After the results appear, scroll up to **Run phone check** and choose **View JSON** within 60 seconds. Share only shell.appComparison if desired. Reconnecting or leaving replaces the snapshot.

Three usable readings form two consecutive intervals. The ranking uses elapsed-time weighted CPU relative to one core. A dash means incomplete evidence. RSS includes shared pages and cannot establish how much memory could be freed. Activity across both intervals only shows that counters advanced. Pressure may remain unknown. No row can trigger an action.

## F17 single-app preview

After pairing open an ordinary app in the main space. Return to Apex, choose **Preview one app · CPU and cleanup** on Home and select the package. The preview uses the most recent verified port or performs a fresh lookup. If discovery fails, connect with **Manual ports** and retry the preview. Using **Find connection and inspect** afterwards replaces the preview with a system snapshot.

Choose **Run phone check** within 60 seconds, then **View JSON**. The shell.appComparison section includes three UID state hints, a positive focus flag and a CPU estimate only when stable process counters are available. Names, UID, PID, process labels and individual protection reasons stay out of that section. A false focus flag means no positive match was recorded. Cached hints, absence of a process and low CPU never authorize cleanup. The primary-user observer can work alongside extra profiles, but approval and intervention stay disabled. No game or Shizuku is required.

## Checking Apex without a game

The wireless debugging entry for this build is Brick-F7-CadenceGPU. A saved pairing is local history. Select Find connection and inspect for a new check. After Snapshot complete, tap Run phone check within 60 seconds and select View JSON or Save report. Keep the pairing code private. No screenshots of the pairing dialog are needed.

A wireless snapshot closes after use. Inspect again to check reconnection. A recent verified port can be reused for five minutes in the same activity. A refused cached connection can trigger one fresh lookup. Certificate or permission failures stop the attempt. After a failed attempt tap Find connection and inspect again for fresh discovery or use Manual ports. Turning off wireless debugging ends wireless access. Local diagnostics remain available.

For a local check skip wireless setup entirely. On Home tap **20s RAM check**. Keep the app in focus until the completion message after three samples. Tap **Run phone check**, then **View JSON**. The short check uses separate visible samples about ten seconds apart. The adaptive monitor keeps its longer intervals. Both stop when focus is lost. No game, shell or notification permission is required for the local test.

The latest run stays in process memory across activity stops and recreation. A new run replaces the previous series when a reading arrives. Clear it with **Clear monitor samples**. Process death discards it. Exports omit the series after ten minutes without a new sample. The report includes up to 12 app PSS samples, monotonic times and process CPU percentages relative to one core between samples. These describe Apex itself, excluding the shell and system services. The phone check's separate snapshot is outside the series.

## Renderer comparison

Apex starts with software drawing for its own activity. This is an experiment. It may trade lower graphics allocations for higher CPU cost. No device or game rendering settings change. The local check is at the top of Home. The first and second process CPU intervals include all threads. The main-thread series uses the same intervals. Worker times are measured per reading in nanoseconds. Do not add these overlapping numbers. A zero graphics entry records the platform return and does not establish zero graphics cost.

For an optional comparison, save the first report before using **Settings → Switch diagnostic renderer**. This clears the monitor series and recreates the activity. Return to Home and run the same local check. Match brightness, charging, temperature and time since startup. Resources may survive the switch, so one comparison cannot establish a sustained gain.

## Wireless boundary

INTERNET enables Android service discovery and the loopback socket. POST_NOTIFICATIONS and FOREGROUND_SERVICE support a user-initiated shortService with a private one-shot reply. The app stores no code. Discovery validates local addresses, checks stale ports without opening a client connection, and renews the search after 20 seconds. It stops on submission, cancellation or timeout. Connection lookup runs separately for up to 9.5 seconds. Android platform TLS and SSLSockets export replace bundled Conscrypt. User 0, shell UID, certificate checks and read-only boundaries remain. The initial daemon key depends on a trusted phone and correct port. The visible profile count cannot establish cross-profile safety.

Build from the repository root with python3 tools/prepare_wireless.py before Gradle. This checks out fixed libadb-android and spake2-java revisions, compiles the pinned Android JNI binding and its spake2-c gitlink using NDK 27.2.12479018 without running third-party build scripts, removes legacy AUTH and plaintext connections, confines socket creation and uses Android platform TLS. The source archive includes the preparation script and requires those upstream sources. Review third-party license and distribution obligations before redistribution. APK size and steady memory remain qualification targets.

The report includes system build, display mode, battery, free space, memory, thermal state, app package digest and signer, capability matrix, recent shell source statuses if available, this app's recovery state and manual answers. It excludes serials, account or contact details, installed app lists, raw logs and messages. Display Hz is not game FPS. Field observations are snapshots. The shell check records source status and does not test any write.

## Manual observations and safety

Leave untested items untested. Use Record manual observations only for things you personally checked. These are user statements, not automated passes. Record each under consistent conditions, rerun the check and export before leaving or rotating the activity. Do not include private message contents. Check WhatsApp, Instagram, Discord, Telegram, Snapchat and Gmail delivery, Hush and AdGuard continuity, Spotify local and cast, calls, download and navigation, lock, split screen, PiP, notification shade, permission revocation, service restart and recovery review. Check only available services. Stop after any failure, severe heat, instability or uncertain recovery. Never interrupt essential activity for a test.

Visible-only diagnostics stop on loss of focus. These observations cannot demonstrate continuity during a future privileged session. A separate reviewed disposable-app protocol is needed for actual wireless shell identity, timing races, foreground/media detection, notification denial, update, reboot, disk failure, process death, unresolved journals, external conflicts and exact restoration on the real firmware. API 35 previously failed to restore an absent AppOps entry exactly. No live mutation backend or automatic recovery is enabled.

## Offline triage

Use Python 3 from an extracted trusted package. Check the package hashes before use. Run python3 field_review.py . Brick-F7-field.json and optionally append a matched runs.json. No downloads, installation commands or device modifications occur. The results are blockers, not attestation. Verify report origin independently. No raw phone reports belong on GitHub.

Follow docs/phase-d/PHASE_D.md in the source archive for measured frame intervals. Pair baseline and test with case, Game Turbo, blur, settings, brightness, replay, battery, network, room and starting temperature matched. Use at least five alternating pairs per baseline, CPU, memory, mixed and 30–60 minute scenario. Never manufacture heat. Record all failures and retain raw source traces. Validate layer, renderer, duration and frame coverage manually. Check within-pair changes and spread. Flag >2% median baseline FPS loss or >5% p95 increase, seek ≥5% p95 or 1% low improvement under contention. Evaluate battery, temperature, combined steady CPU <0.1% one core and PSS <35 MiB separately. The historical 4224/3803 result is context only. No benefit can be inferred from this build.

## Build and signing

Run sh core/run-tests.sh and python3 tools/test_field_review.py. The Android workflow builds both variants, checks the manifests and runtime components, rehearses offline signing on a throwaway key, then runs emulator controls. Keep the private release key offline. Never use the debug or rehearsal key as a permanent signing identity. See the Phase E signing procedure with the new Phase F application ID. Verify any pending changes in the originating app before migration. Never clear data as a signing workaround.
