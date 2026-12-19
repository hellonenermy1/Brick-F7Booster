# Phase A5 installation and recovery

Install only the main diagnostics APK. `PhaseA5-AndroidTest.apk` is a CI test fixture, not the user application.

This is a read-only development application, not the completed V1 booster. It has no cleanup, restriction or restore-setting command. Requires Android API 33+. F7/HyperOS qualification remains outstanding.

1. Verify the APK and exact source archive against the bundled SHA256SUMS and SOURCE_COMMIT.txt. Inspect APK_SIGNATURE.txt. CI debug signing is not a permanent release identity.
2. Install the diagnostics APK beside the existing booster. Application ID is `com.brick.f7booster.diagnostics`. Do not replace, uninstall or clear an older booster to install it. It cannot restore that older application's sessions or access its journal.
3. If installation reports a certificate conflict with an existing diagnostics build, stop and retain the installed data. Do not clear data/uninstall to bypass the conflict. Stable key continuity is an E/F requirement.
4. Local diagnostics work without Shizuku. Optional Shizuku inspection requires standard ADB-mode Shizuku API 13+, explicit permission and shell UID 2000. Root is rejected. Do not weaken HyperOS, SELinux, debugging or battery safeguards.
5. Review the installed-package preview and all capabilities. Each unknown/denied source has a reason. PSI is whole-system stalled time, not CPU percentage or FPS. GPU and actual FPS are unqualified.
6. Use Permanently protect an app to manually identify Hush, AdGuard, App Finder, Truecaller, custom communications or other exceptions. Selection resolves current package/install/signer; names are never guessed. Protection does not grant action permission to any other app.
7. Choose a verified launchable game and read the confirmation. Read-only session has zero write targets, requires valid preflight and pauses/ends when evidence is unknown. Leaving diagnostics ends this Phase A session. There is no background boost service or auto-start.
8. Recovery status is visible on launch. After interrupted read-only work, acknowledge only when the journal is empty. Missing/corrupt/unresolved journal blocks new sessions; Review recovery keeps details visible even without notification/Shizuku permission. Do not delete active journal data. No guessed restore command is supplied.
9. Restore old active settings in the original application before future migration, uninstall or data changes. This APK does not promise cross-app recovery. Real authority/restore and signing/export migration gates must pass before enabling future persistent changes.

The CI harness terminates only a disposable emulator diagnostics application between two test processes. Those test commands are not included in the product executor or UI.
