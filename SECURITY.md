# FW Clicker security and review notes

## v0.1.13-alpha scope (9 December 2026)

Source-level review and hardening, not an independent penetration test or Google approval. Baseline v0.1.12-alpha: Android 8+, Kotlin, no third-party runtime libraries, user-authored local routines, MIT project. Package `nz.co.fordwalls.fwclicker`. Release signing identity SHA-256 `321e6cff9b5627e85a9c229ed40a27c2e9cce901495f883c3a1b1d6ba46fa633`.

- INTERNET is used only for manual GitHub release metadata/downloads. REQUEST_INSTALL_PACKAGES is necessary for the independent updater; system confirmation remains mandatory. No SMS, contacts, location, microphone, camera or broad storage permissions. No window content access or screenshot API. Accessibility event callback ignores events; volume filtering requested only while running, plus matching release. Do not misrepresent this as a disability-focused accessibility tool.
- Consent gates service toolbar and playback; existing installations need one-time consent. Decline leaves routines intact; revoke when idle closes controls and disables the service. Platform permission controls remain intact. The application explicitly disables cleartext HTTP and Android app backup.
- Updater uses exact release asset paths and an HTTPS host allowlist, bounded downloads, mandatory SHA-256 digest, installed package/version and official certificate checks. It removes idle overlay/capture windows before update and permission flows. There is no claim to detect all sensitive screens in other apps. Do not run automation on sensitive screens.
- Release workflow rejects an unexpected signing certificate before publishing. Do not regenerate the permanent key or publish private signing credentials. Keep encrypted independent backup offline; restrict repository write access and enable account MFA. Debug APKs are not production distribution.
- Remaining limitations: targetSdk 34 / compileSdk 35 retained to avoid untested edge-to-edge, overlay and input changes; upgrade build tooling and SDK in a separate tested migration. Runtime security assessment, dependency/toolchain review, actual-device update/permission/consent testing, and Google review remain outstanding. Google may continue to block internet-sideloaded apps that use accessibility regardless of these improvements. Do not bypass Play Protect.

## Device regression checklist

On a safe stationary test device: decline consent and verify no toolbar or playback; accept and enable service normally; migrate existing profiles without data loss; revoke while idle and verify service disabled; confirm volume keys behave normally when idle and stop an active routine; verify Hold and scroll sequences in Gesture Lab; check update with Play Protect enabled; test missing/wrong digest or signer rejection with a controlled test fixture (never install untrusted APKs); verify no overlay on app-initiated settings/installer. Check Android 8 and current Android when available. Do not claim these tests passed until observed.

## Google review

Independent developers: [Android developer verification](https://developer.android.com/developer-verification/guides/android-developer-console). Register the exact package and signing certificate. Identity verification/package registration is distinct from Play Protect evaluation. [Play Protect warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance) and [appeal form](https://support.google.com/googleplay/android-developer/contact/protectappeals). Supply actual warning screenshot, exact signed version and APK/release URL, consent screenshots, privacy policy and source link. Describe accessibility and install permissions honestly. Request review; do not claim approval or guaranteed warning removal. Keep Play Protect enabled.

Report vulnerabilities privately via repository security reporting if enabled, or open an issue requesting a private contact channel without including exploit details or credentials.
