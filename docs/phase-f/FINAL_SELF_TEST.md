# Final milestone · full app self-test

Requested 29 December 2026. Deferred until the end of the project. This is a delivery requirement, not an implemented feature.

Add a visible **Run full self-test** action and a coverage register. Every shipped action, screen, adapter, permission and failure path must map to a test or a guided manual check. Compare the register against the shipped controls and capabilities in CI so new functions cannot silently go untested.

1. Exercise startup, navigation, appearance, accessibility, large fonts, rotation, screen lock, split screen, PiP and cancellation.
2. Verify pairing, discovery, manual ports, stale credentials, disconnection and recovery without exporting keys or codes.
3. Check every signal, unit, timestamp, missing permission, malformed reading, threshold, cost and sampling interval.
4. Test game selection, identity changes, launch, return, history, export, privacy, deletion and migration. Cover dual spaces and clones.
5. Validate protections for messaging, calls, playback, downloads, VPN, navigation, system roles and user exceptions. Exercise all profiles and decision vetoes.
6. Rehearse interruption, low storage, journal corruption, process restart, conflicting state, restoration and retry in isolation. Destructive tests belong on disposable fixtures only.
7. Compare CPU, memory, thermal, battery and frame metrics against matched baselines. Separate measured regression from advice and unknown data.

Provide progress, stop, retry failed cases and a redacted local report. Record pass, failure, skipped, blocked, unsupported and manual evidence separately, with expected and actual results, reproduction steps, severity, improvements and retest status. Never mark skipped or simulated live checks as verified. Cover every feature and clearly report remaining gaps. A green result cannot guarantee absence of bugs or override release gates.
