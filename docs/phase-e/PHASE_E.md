# Phase E · Game library, local diagnostics and signing

20 December 2026 SGT. Changes from Phase D cover master sections 04, 08, 11–15 and 17. The safety gates in issue 2 still apply. No boost, cleanup, AppOps, media or chat action can be approved in this build. No new permission, service, remote storage or analytics.

## Using the build

- Home shows selected game, recovery and Shizuku status, pressure monitor and read-only session controls. Diagnostics collect only while visible. Choose a game again after leaving the screen. Endurance slows the adaptive monitor. Safe is the default. Settings changes theme and the monitor limit from 15 to 120 minutes.
- Games compares 24 hints and the platform game category with installed launchable apps. Casino Slots is a truncated hint. Confirm the package and SHA-256 signer manually. No automatic enrollment. Add an unrecognized game or remove a false positive. The 128-entry library binds the primary user's package, UID, signer, install time, version and update time. Reopen the list to reconcile changes. A changed or missing entry needs removal or explicit confirmation. Confirmation adds permanent protection. Removing a game does not remove that protection.
- Protect lets you bind personal exceptions individually, including Hush and AdGuard. Never guess their IDs from a name. Review the package, full certificate, inventory and safety reasons. All apps are excluded from intervention. Shizuku, App Finder, Truecaller and communication apps must remain protected. There is no bulk approval.
- History is off by default. When enabled it retains 96 successful local samples. The most recent 12 matching installation, version, profile and thermal observations form a moving average. Changes isolate old observations. No inference about gameplay or treatment effect is possible. Learning has no effect on permissions, scheduling or limits. No action history is fabricated. Delete local samples to reset trends without changing protections or journal. A user-selected JSON export includes time and measurements but omits game identity. Delete external copies separately.

## Build, installation and migration

The bundled diagnostics APK is debug signed. Check SHA256SUMS and APK_SIGNATURE.txt. Use a clean isolated test environment. The AndroidTest APK is for disposable CI only. Do not uninstall or clear data to work around a certificate mismatch. End previous sessions, verify original settings and preserve recovery records in the originating installation before any migration. This build cannot restore another app's settings. It retains the prior journal schema and stores optional preferences separately. Missing or corrupt journal data remains a blocker.

Build with JDK 17, Android SDK 35, Build Tools 35.0.0 and Gradle 8.11.1. Run sh core/run-tests.sh and the pinned Android workflow. For private signing, locally build the reviewed source using gradle :app:assembleRelease. Keep the keystore and passwords outside the repo. Set ANDROID_HOME, F7_STORE_PASSWORD and F7_KEY_PASSWORD in a trusted local environment. Run the following with your existing external keystore, alias and independently pinned lowercase SHA-256 certificate fingerprint.

```sh
python3 tools/sign_private.py app/build/outputs/apk/release/app-release-unsigned.apk private.apk "$KEYSTORE" "$ALIAS" "$CERT_SHA256"
```

The output path must be new. The script checks identity, version, absence of debug flag, ZIP integrity, alignment, v2 signature and pinned certificate. CI tests the script with a separate one-use PKCS12 test key, verifies a wrong pin fails, and discards the rehearsal APK. No user key is generated, stored or uploaded. No production release or signing continuity is claimed. The CycloneDX runtime inventory covers resolved third-party Maven artifacts only. Physical device gates, review of release credentials and production qualification remain open.

The [first build](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50616944483) passed compilation and lint but the signing test assumed a default debug keystore path that was unavailable. Generate the CI fixture explicitly in temporary storage and pin it from the exported public certificate.

Runtime review on 20 December 2026 covered the [Shizuku API project](https://github.com/RikkaApps/Shizuku-API) (MIT), its [13.1.5 metadata](https://central.sonatype.com/artifact/dev.rikka.shizuku/api/13.1.5) and [AndroidX Annotation 1.3.0](https://mvnrepository.com/artifact/androidx.annotation/annotation/1.3.0) (Apache 2.0). The [Shizuku API advisory page](https://github.com/RikkaApps/Shizuku-API/security/advisories) listed no published advisories when checked. This is a limited upstream review. A full advisory scan, redistribution notices and artifact provenance review remain release checks. Versions and actual resolved file hashes are in runtime.cdx.json.

The [second run](https://github.com/hellonenermy1/Brick-F7Booster/actions/runs/50617174031) rejected the rehearsal because default verification did not confirm v2 for a minimum API 33 APK. The revised [apksigner](https://developer.android.com/tools/apksigner) check verifies the v2 block in the API 24–27 verification range and v3 in the actual app range. Both must report the same pinned signer. The manifest still requires API 33. This is not a compatibility claim for older devices.
