# F7 Game Booster V1

Phase A4 read-only diagnostics candidate. Full Phase A is not signed off.

## What works in the verified build

- Native Android diagnostics with manual memory, thermal and lock snapshots.
- Optional Shizuku shell-UID-only service with a fixed read-only command API.
- Installed-package preview with UID/signer/static protection reasons; every app remains blocked from intervention.
- Strict memory/PSI parsers, session/protection policy, recovery interlock and durable journal prototype.
- 1822 JVM assertions, manifest negative tests, Android lint, APK/test-APK assembly, artifact/signature checks and four passing Android emulator instrumentation tests.

No cleanup, restriction or restore operation is exposed. GPU utilization, actual FPS, exclusive foreground and live protected-role/media state remain unverified. This separate diagnostics app cannot restore an older booster's transactions.

## Build and inspect

Use JDK 17, Gradle 8.11.1, Android SDK/build tools 35. Dependencies and action revisions are pinned in source; a Gradle wrapper has not been checked in.

```sh
sh core/run-tests.sh
python3 tools/test_manifest.py
gradle --no-daemon :core:safetyTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```

[Verified build and hashes](docs/phase-a/VERIFICATION.md) · [A4 work and 24-finding audit](docs/phase-a/2026-12-19-a4.md) · [Remaining qualification](docs/phase-a/DEVICE_TESTS.md)

Remaining full Phase A acceptance is tracked in [issue #2](https://github.com/hellonenermy1/Brick-F7Booster/issues/2).

## Workflow

Every phase retains its own branch, timestamped change history, reasons, audit, tests and blockers. Main records progress; incomplete source stays on the phase branch. No force-push, unverified privileged merge, signing secrets or personal device identifiers.

Roadmap: A safety foundation; B optional cleanup; C transactional restrictions; D measured adaptation; E UI/personalization/signing; F actual F7 qualification. No mutation release until its independent executor, journal authority and device gates pass.
