# Remaining qualification procedure

This is a read-only diagnostics candidate. Do not change package settings to test it.

1. Record firmware/API, app version and APK SHA locally; do not publish device identifiers. Confirm the diagnostics application installs beside the old booster. Restore any old boost session in its original app before migration work.
2. Open without Shizuku. Refresh local diagnostics, deny optional permission, rotate, background/foreground, rapidly refresh/cancel and lock/unlock. Confirm errors remain visible and stale callbacks do not replace newer results.
3. Start standard non-root Shizuku. Connect explicitly; confirm actual backend UID 2000, primary user and certificate validation. Test root/non-primary/shared UID and permission denied/revoked paths: no privileged read beyond identity may proceed.
4. Compare reported memory and PSI against independently captured read-only data, including units/window/time. Missing, denied, truncated or malformed data must remain unknown. Do not call PSI CPU usage or refresh rate FPS.
5. Kill the diagnostics process and Shizuku while reading. Relaunch/reconnect manually. Confirm there is no surviving repeated scan, write or auto-start and no unhandled lifecycle crash. Test rapid binding and cancellation.
6. Validate file/directory sync, locking, corruption, disk-full and interrupted journal transitions in private test storage. This candidate does not create package-setting transactions. Never test real restrictions on an essential service.
7. Before any future mutation backend: independently implement/validate foreground, roles, media/call/transfers, installation identity, immutable approvals, write-ahead ownership and recovery conflicts. Use a disposable package; prove timeout-after-write reconciliation and restoration. No generic restore/set/reset endpoint.
8. For release qualification later: measure combined app/shell/system overhead, privacy, protected-app availability, matching A/B gameplay and package/OTA/reboot/revocation scenarios. Keep missing evidence open. Do not enable cleanup/restrictions to satisfy a completion percentage.

Record actual observations, timestamps, firmware scope and failures. AOSP emulator results cannot close HyperOS/Shizuku compatibility requirements.
