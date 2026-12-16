# FW Clicker — Android alpha

**Version 0.1.16-alpha** · Native Kotlin Android source project · Manual GitHub updates; no ads, screenshots, screen-content retrieval or accounts.

## 0.1.16 multi-finger taps

- Add Multi-tap from the green plus palette. Two independent numbered markers are placed initially. Drag either marker; tap one and choose Record finger positions to set two through five locations, one at a time, then Save.
- One native Android gesture contains every contact with identical start and duration; repetition, random timing, delay, group sequencing and bounded shared jitter still apply. Contact is limited to 1–1000 ms in this release. No moving multi-touch or indefinite simultaneous hold. Existing single-touch engine unchanged.
- Gesture Lab counts primary and secondary pointer down/up events, active fingers and peak simultaneous contact count. Clear before testing each action. For one five-finger tap expect DOWN 5, UP 5, CANCEL 0, Fingers 0 and Peak 5. Device validation remains required.
- Existing JSON schema remains 1; older profiles load unchanged. Profiles with the new MULTI_TAP kind require this or a later app version. Export before downgrade/uninstall.

## 0.1.15 branding correction

- Use the approved FW Clicker artwork from Drive → Logos → FW-Clicker.png (https://drive.google.com/file/d/1MytP0RW_WUIWdj4aiZL1ci5vasazkfXy/view). Original landscape raster preserved in Drive; app asset is a centred square crop, resized and WebP-encoded for efficient distribution. Adaptive icon uses inset artwork over a dark background for mask safety. Dashboard uses the same artwork and a purple brand accent. No gesture, security, package or signing changes.
- Device-check launcher icon, circular/squircle mask and dashboard alignment.

Historical build notes (not current status): Build five successfully compiled and uploaded the debug APK for version 0.1.4-alpha. Lint reported one API compatibility error and seventeen warnings. This revision removes the API-27-only navigation bar appearance override from the common theme, keeping Android 8.0 (API 26) support and the default dark-theme navigation appearance. The 0.1.5 build passed compilation and lint; initial physical testing found the toolbar and sequence issues addressed in 0.1.6. The new revision remains uncompiled and untested on a device.

## 0.1.10 changes

- Gesture Lab hides the Android status and navigation bars using immersive fullscreen mode. System bars can temporarily be revealed by an edge swipe; normal Android navigation is not disabled.
- Full canvas hides the lab header, counters and buttons as well, so they cannot intercept test touches. Counters still record; use Android Back to restore the controls, then Back again to leave. Physical display cutouts remain subject to Android layout policy.
- Existing routines, signing key and gesture engine unchanged. Fullscreen behavior needs device testing.

## 0.1.9 changes

- A collapsed controller is one 36 dp square: tap to play/pause/resume, long press to expand, drag to move. It stays collapsed on natural completion or stop. Full stop controls remain in expanded mode; configured volume emergency shortcuts still work.
- Single-line settings fields have a Done action; touching elsewhere in the scrollable form dismisses the keyboard. Dialogs request resize rather than cover input controls.
- Editing dialogs retain the controller window and suspend gesture markers until dismissal. Keyboard-related configuration changes no longer tear down overlays; genuine screen geometry changes still stop safely.
- No profile schema or signing-key change. Android build/lint and physical testing are separate from the 36 passing standalone tests.

## Core functionality implemented in source

- Tap, long press, straight swipe and arbitrary freehand drag.
- Continuous press → initial hold → movement → final hold → release. Android `StrokeDescription.continueStroke` is used to keep the same contact between phases. Straight swipes and recorded drags both support pre/post holds.
- Fixed or uniformly random repetition count; fixed or random contact duration, initial hold, final hold and post-action delay. Random counts are drawn once per action/group entry; timings are drawn per repetition. `5-100` means an inclusive range. The overall routine can also use a fixed, random or continuous loop.
- Optional random position radius; the entire path is offset together, preserving the path shape and staying on the recorded display.
- Ordered action list with nested repeat groups, explicit waits, action duplication, reordering and deletion.
- Record paths over a target app using a transparent accessibility overlay; reverse and numerically edit saved coordinates. A straight swipe uses its first and last recorded points; a freehand drag uses the entire recorded polyline.
- Floating movable toolbar with Run, Pause/Resume, Stop, Record, Test and Edit; collapsible tools; one-action test mode.
- Local named profile copies; active routine autosave; JSON import/export using Android's file picker. Saved copies are explicit snapshots, not automatically overwritten by edits.
- Optional hardware volume-button emergency stop: Off (default), Volume down, Volume up or Either. It is an app-wide setting, not part of an exported routine. A selected button press during a run (including pauses and waits) requests stop; the matching key release and repeats are consumed, with other keys and idle volume passed through. Android key filtering is requested only when enabled or finishing a consumed key press. No key events are stored.
- Gesture Lab canvas reports actual touch down, move, up and cancel counts, and last contact duration to help test gestures on-device.

## Requirements and build

- Android 8.0 (API 26) or later. Development compile SDK: Android 35; target SDK: 34 (chosen for a sideloaded alpha, not a Play Store distribution claim).
- JDK 17, Gradle 8.9 and Android SDK platform 35 / build tools 35.0.0. AGP 8.7.3 and Kotlin Android plugin 2.0.21 are pinned in the Gradle files.
- No Gradle wrapper binary is bundled. Use installed Gradle 8.9 or generate a wrapper with `gradle wrapper --gradle-version 8.9` once the build tooling is available.

From the project root:

```sh
gradle :app:assembleDebug :app:lintDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. Install only a build from a trusted source. Debug signing is intended for testing; establish a stable signing key before distributing updates. A new ephemeral CI signing key may require uninstalling an old test build (export profiles first).

### Phone-only GitHub route (when repository access is available)

1. Create a public or private repository, such as `FW-Clicker`, and allow the required repository permissions.
2. Upload the contents of this source archive, including the hidden `.github/workflows/android.yml` directory, to the repository root.
3. Enable GitHub Actions if needed. The supplied workflow builds and lints on push or manual dispatch; it uses Java 17, Gradle 8.9 and the Android SDK.
4. Open the Actions run, inspect the result, and download the `FW-Clicker-debug` artifact. Unzip it to get the debug APK.
5. Sideload the APK, enable its accessibility service, and run the device test checklist below. On newer Android versions, sideloaded apps may require explicitly allowing restricted accessibility settings. If the device or policy does not permit this, do not bypass it.

GitHub Actions has not run, and repository access was not used in creating this project.

## How to use (once the app builds)

1. Open FW Clicker; read the accessibility description and enable the FW Clicker gesture service in system settings. You can disable this service whenever you want.
2. Add a gesture. For example, choose Custom drag / hold and drag, enter `1000` for initial hold, `500-1000` for movement, `250` for final hold, `5-100` for repetition, and `100-300` for post-action delay.
3. Select that gesture, then open Gesture Lab or the desired target app. Show the floating toolbar and tap Record. Draw a path on the target screen (this capture does not inject a touch into the target). Save it. The recorder can move its controls from top to bottom using Flip.
4. Move the toolbar away from the recorded path and use Test to run the selected gesture once. Verify it works on the lab canvas before using other apps.
5. Add actions or groups and repeat steps as needed. Use Run for the active routine, Pause for a pause after the current gesture, and Stop to halt it. Save a named profile or export a JSON backup.

## Timing, scope and safety limitations

- Millisecond input is a configuration unit, not a promise of exact hardware timing. Android scheduling, callbacks, device load and target apps affect actual timing. Long gestures are broken into continuation strokes of up to 400 planned milliseconds, except stationary Hold actions whose initial stroke can last up to 1000 ms, so an uninterrupted contact can span the phases; callbacks may introduce extra latency. The Gesture Lab is intended to confirm that continuation works on the target device.
- Stop prevents new work and requests release at the next segment boundary. It is not an instantaneous OS-level touch cancellation guarantee. The volume shortcut uses the same stop mechanism; a pending delay is cancelled immediately, while a dispatched gesture releases at the next continuation boundary (up to 1000 planned milliseconds for the first Hold stroke, otherwise 400 ms, plus callback/system latency). Android may withhold hardware key events, including when another accessibility service owns key filtering or system shortcuts intervene. Verify on the actual device; keep the floating Stop control available. A real user touch (including toolbar interaction) or another accessibility service can cancel an injected stroke; the engine stops if Android reports cancellation. Pause preserves the pending delay and pauses after the current gesture when not cancelled. This behaviour must be device-tested.
- Moving gestures use a single touch track. Multi-finger taps support 2–5 simultaneous stationary contacts; coordinated moving multi-touch and long multi-finger holds are not implemented. Mid-path configurable holds are not implemented yet. Paths can be edited by coordinate or re-recorded, not visually dragged by waypoint. Freehand recording captures a shape, not the original finger velocity or dwell timing. There is no continuous multi-action recording, scheduler, screenshot capture, image recognition or conditional automation.
- Absolute display coordinates are saved per gesture. Playback refuses a changed display size; re-record after rotation, changes to resolution, or moving to another device. Layout changes within a target app may still move controls even with the same resolution. The toolbar collision check is conservative (segment bounding boxes) and may require moving the toolbar farther away.
- A screen-off broadcast and configuration changes request stop. Android may reject or cancel some gestures. Automation is deliberately not automatically resumed after a restart. Avoid using it on sensitive, irreversible or financial screens and use only where automation is permitted.
- Profile limits: 2000 actions total, nested groups up to 12 levels, 10000 recorded points per gesture, 5 MB imported profile, random repetition range 1–100000, timings up to 600000 ms per field, random offset up to 500 px. Infinite repeats are explicit. Empty groups or unplaced gestures cannot run. An infinite action prevents later actions from running.

## Tests and next steps

Run the pure Kotlin model tests with a local `kotlinc` and `java`:

```sh
./tests/run.sh
```

See `tests/RESULTS.txt` for the actual test output. These tests cover sequence order, random bounds, loop nesting, infinite laziness, path continuity, stationary holds, jitter bounds, validation, total planned duration and the emergency-stop key policy. They do not test Android SDK classes or the UI.

See `DEVICE-TESTS.md` for the remaining device checklist. Next milestone: compile APK, fix any Android compilation/lint findings, install on the target device, and verify continuous gestures and emergency stop. Only after the gesture foundation is reliable should we add simultaneous touch, graphical waypoint editing and other advanced features.

## Continuous scroll (0.1.3-alpha)
Choose Continuous scroll, set speed in pixels per second (10–2000, default 200), and record a straight two-endpoint track in finger-motion direction. Swipe up to read further down; reverse to change direction. Horizontal tracks work on supporting apps. Default is until stopped, with a 30 ms reset gap. Set a finite count if desired. Speed is configured before running. Test runs one pass. Pause and optional volume emergency stop apply.
This is repeated touchscreen dragging, not mouse-wheel injection. Each pass releases and restarts at the initial endpoint. Nominal finger speed is constant; content speed, momentum, and reset interruptions depend on the app and Android callback latency. Short or slow tracks may register as taps or holds. No new permissions.

## Scroll termination modes (v0.1.3)
Choose **Scroll count**, **Scroll time**, or **Until stopped**. Count and time both accept a fixed integer or inclusive random minimum–maximum range. Counts measure finger passes; time is in seconds (1–86400), sampled once per action entry. Timed scrolling budgets movement and reset gaps, shortening the last pass without speeding it up. Pauses and Android dispatch latency are not included, so actual elapsed wall time can be longer. A timed or counted action advances to the next action when complete. Test always performs one full pass. Old profiles retain their original count/continuous setting.

### Alpha 0.1.6 — device feedback and updater

* New scroll actions default to a finite count, and the editor warns about an endless action blocking later steps. Scroll actions have a separate settling delay after the last pass. If a gesture overlaps the toolbar, the overlay temporarily hides only when a volume stop shortcut is enabled; otherwise it stops safely with a message.
* Toolbar: collapse/expand, opacity 30–100%, automatic collapse on run, optional full hide with double-press shortcut. Compact mode keeps the stop control visible. The volume shortcut can either stop on the first press or reveal on first press and stop on a second distinct press within 800 ms. Idle keys pass through. Verify hardware behavior in Gesture Lab before using hidden controls.
* Manual Check for updates reads public GitHub releases, selects APK assets named `FW-Clicker-<versionCode>.apk`, verifies the download digest if supplied and validates package, newer version, and signing certificate before opening the Android installer. No automatic network activity or profile uploads. Android installation confirmation and system security rules still apply. Network and request-install permissions are new in this release.
* Release signing: configure `FW_SIGNING_KEYSTORE_BASE64`, `FW_SIGNING_STORE_PASSWORD`, `FW_SIGNING_KEY_PASSWORD`, and `FW_SIGNING_KEY_ALIAS` as private Actions secrets. Keep an independent, secure backup of the keystore and passwords; never commit them or post them in chat. Manually run the Publish signed FW Clicker APK workflow with the matching version tag after a successful debug build. Debug builds from different runners may not share signing keys. Export profiles before migrating once to a permanent signed release; a signature mismatch requires uninstall/reinstall, which erases local profiles. Import exported profiles afterward. Subsequent releases must use the same key and increasing versionCode. No release is published until the key is configured and the workflow is explicitly run.

## Alpha 0.1.7: post-scroll settling
New scroll actions default to a 500 ms settling delay after the final pass and before the next action. The delay is editable, accepts a fixed value or random range, and is outside the timed scroll budget. Existing saved actions retain their configured delay; set it to 500 ms manually if needed. Verify both count-limited and timed scrolling followed by a tap on device. The reported workaround is evidence of a possible settling issue, not proof of its cause.

## 0.1.8-alpha — live overlay editor
- Green plus opens the action palette; tap for defaults or hold for settings before insertion.
- Drag numbered start handles to translate a gesture; drag end handles to adjust its endpoint. Use Draw / record path for arbitrary curved paths.
- Hold an existing marker to edit timings, repeats and its sibling sequence position; tap for path tools. Waits and groups are available in the Sequence menu, with nested numbering.
- Collapsing and playing remove editing markers. The mini controller retains play/pause, stop, close, expand and move. Closing stops execution and keeps the draft.
- Main dashboard uses matching rounded dark tiles and action colors. Existing profile schema and updater are retained.
- Up to 100 placed gestures shown in the visual editor; the sequence list remains available for larger routines.
- Android overlay placement, touch routing and keyboard dialogs require physical-device verification.

### 0.1.11-alpha
Stationary Hold starts with a single native stroke of up to 1000 ms; longer holds continue in 400 ms checkpoints. Stationary paths are moveTo-only. Existing saved hold durations are unchanged. Verify real contact times and emergency-stop latency in Gesture Lab.

### 0.1.12-alpha
Stationary continuation strokes use a one-pixel excursion and wait for the planned duration. Rejected continuations attempt a cleanup touch on a temporary input-consuming overlay. If release is unconfirmed, turn the screen off. Device validation required.

## Alpha 0.1.13 — Security and privacy

See [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md). Existing users must approve the new accessibility disclosure once; no profile migration or signing-key change. Updates now require an official release checksum and signing identity. Android compilation, signed publishing and device verification are separate checks.

## Alpha 0.1.14 — Falcon Blue visual polish
Shared FW brand palette from FW Apps and FW Author, new launcher icon, consistent gradient surfaces and focus/ripple feedback, dashboard direct save button, more polished overlay and Gesture Lab. No gesture engine, permissions, signing or updater changes. Android rendering and device interaction must be tested before approval.
