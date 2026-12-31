# Changes

## 0.5.1 · Build 63

- Retain the current confirmation setting on partial popup updates. Reset pending confirmation on changes. Validate the JSON types of action and confirmation fields.
- Protect connection setup, phone setup and sensitive dialogs from ordinary screen captures. Limit each setup request to 15 seconds, remove the session fragment and clear the web form when leaving it.
- Localise credential errors, reduce routine diagnostics and keep the steel-blue theme. Display the build number from Gradle.
- Add a local privacy summary under About in eight languages. Publisher information still needs to be supplied before store distribution.\n- Include full licence texts, list runtime coordinates and check archive hashes. See docs/THIRD-PARTY.md before distributing binaries.

## Build 62 — release candidate
- Updated source and host tests from the latest B62 fix script.
- Steel-blue interface and updated navigation, guide and timeout logic.
- Proposed licence change to PolyForm Noncommercial 1.0.0; rights review required.

## 0.5.1 · Build 60

- Android 16 target, system back handling and stricter release checks. Minimum API remains 26.
- Hardened live switching on recognised Mi TV models, including LibVLC release ordering, audio track refresh and startup handling.
- Provider-specific ARTE matching, catalogue fallback, guide limits and stale overlay handling.
- Same picon sizing in list and guide with unchanged guide rows.
- Independent menu and EPG idle timers on TV and in phone setup. 60 seconds by default, adjustable in five-second increments or disabled. Previous backups can omit both new fields.
- Build 60 moves the guide summary slightly below the grid and shares the settings list background. Row and logo dimensions are preserved.
- Build 59 adds a text-only laundry layout with a highlighted event and up to eight wrapped lines. Includes German and English guides and refreshed simulated scenes.

## 0.5.0 · Build 51 · preparation

- First standalone source tree for the public release candidate after private build 50. Existing application ID retained.
- Portable Android build, Gradle wrapper, language checks, host tests, lint, ABI and memory alignment checks. No embedded deployment or signing configuration.
- LibVLC 3.7.8, compile SDK 36, bundled UI languages, dynamic version in replay requests.
- Protected storage for the event token with migration from the existing preference. Clear stale password fields after host or username changes.
- API v2 Basic authentication restricted to the configured sender and fixed callback. One OK by default, optional explicit second confirmation.
- Separate Node-RED package. Two user manuals, interface reference, privacy notes and simulated TV gallery.

This release contains no prebuilt application.
