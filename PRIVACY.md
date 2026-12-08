# FW Clicker privacy policy

Effective: 9 December 2026. Applies to the independent Android distribution, beginning with v0.1.13-alpha.

FW Clicker is an open-source, user-controlled gesture automation application distributed by Ford Walls through the public [FW Clicker repository](https://github.com/sargteapot/Fw-Clicker). It has no user accounts, advertising SDKs, analytics SDKs or developer-operated collection server.

## Accessibility and consent

FW Clicker uses Android's AccessibilityService API to dispatch user-configured taps, holds, swipes and drags and display its floating controller. These gestures can interact with other apps at the positions you choose. The optional emergency shortcut processes volume-key events while a routine is running (and consumes a matching release if necessary); other key events are passed through. The service does not retrieve window content, capture screenshots, collect typed text or upload accessibility data. Window-state notifications requested in the service declaration are ignored. The Gesture Lab records touch paths and event counts temporarily in its own screen memory for testing.

A separate in-app consent screen explains this before the service is used, followed by Android's own accessibility settings. You may decline, stop a routine, close the overlay, revoke consent from Privacy & accessibility, or disable the service in system settings. Only automate permitted and safe interactions; do not automate passwords, payments, ads, security settings, or permission prompts. The app cannot reliably identify every sensitive screen.

## Local data and export

Routine names, gesture coordinates, timing settings and app preferences are stored in private local Android storage. Android cloud backup is disabled for this app. You can export and import routines using the system file picker; you choose the destination and are responsible for any copies you share. Remove saved routines individually or clear app data/uninstall to remove locally stored routines and consent. Clearing data or uninstalling is irreversible unless you previously exported routines.

## Network access and updates

Manual update checks and downloads contact GitHub over HTTPS. GitHub receives normal network request data (such as IP address and request metadata) according to [GitHub's privacy statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement). No routine content, accessibility data or personal profile data is included in update requests. FW Clicker verifies the APK digest, application ID, higher version and official signing certificate before opening Android's installer. Installation requires user approval; no silent installation. No automatic polling. Opening a privacy-policy link may also contact GitHub via your browser. Temporary downloaded files are held in the private app cache, which Android or the user can clear.

## Contact and changes

Report privacy concerns using [GitHub Issues](https://github.com/sargteapot/Fw-Clicker/issues). Do not include private routines, credentials or sensitive screen information in public issues. Changes to this policy will be published in the repository and material accessibility changes will require updated consent. Google has not reviewed or approved this release as of publication.
