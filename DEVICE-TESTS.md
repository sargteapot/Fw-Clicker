# On-device acceptance checklist (not yet run)

Start in Gesture Lab, not an external app. Move the toolbar outside the target canvas area. Use a small repeat count until stop behaviour is verified.

| Test | Expected behaviour | Status |
|---|---|---|
| Build APK and Android lint | Clean compile; assess lint and permissions | Pending |
| Launch and enable service | Explicit user permission, toolbar opens | Pending |
| Single tap | Lab records one DOWN, one UP and zero CANCEL | Pending |
| Long press 1000 ms | Single DOWN/UP pair; contact is about 1000 ms | Pending |
| Straight swipe | Moves straight from first to last coordinate | Pending |
| Squiggle drag | Traces recorded turns rather than a straight line | Pending |
| Hold 1000 ms, drag 1100 ms, hold 700 ms | One DOWN and one UP; no intermediate release; about 2800 ms plus system latency | Pending |
| Reverse and numeric path edit | Modified geometry matches preview/recorded coordinates | Pending |
| Fixed 10 repetitions | Exactly ten completed taps | Pending |
| Random 5–100 repetitions | Completed count within bounds; varies across runs | Pending |
| Nested groups | Correct action order and multiplication | Pending |
| Wait / random delay | Delay remains within approximate configured range | Pending |
| Single-action Test | Executes selected gesture once, no rest of routine | Pending |
| Pause / resume during delay | Stops scheduling; resumes remaining delay | Pending |
| Pause during gesture | Pauses after contact, or stops on Android cancellation; no unexpected extra touches | Pending |
| Stop during drag or hold | No further actions; releases or Android cancels contact | Pending |
| Volume shortcut off / idle | Both volume buttons retain normal behaviour | Pending |
| Volume down / up / either | Selected key stops active routine, unselected key adjusts volume; matching release/repeats do not change volume | Pending |
| Volume stop during delay, paused state and infinite loop | No new actions, no automatic restart | Pending |
| Volume stop during long hold / drag | Release at next continuation boundary; measure actual latency and verify no stuck touch | Pending |
| Volume shortcut with other accessibility services and system shortcuts | Confirm key delivery; keep toolbar Stop available if unavailable | Pending |
| Volume setting persists after app restart | Selected mode retained; no automation automatically resumes | Pending |
| Stop infinite loop | No new actions after stop; no automatic restart | Pending |
| Screen off / orientation change | Stops; changed geometry rejected | Pending |
| Toolbar intersects gesture | Refuses to run rather than injecting into its controls | Pending |
| Save, load, export, import | Profile structure, paths and ranges survive; overwrite confirmed | Pending |
| Device rotation and gesture coordinates | Re-recording required if display dimensions changed | Pending |
| Battery and Android 17 accessibility restrictions | Verify permission setup, foreground longevity and cancellation | Pending |

Record the device model, OS version, APK build, actual outcomes and logs. Confirm stable Android behaviour before distributing an APK to other users.

## Continuous scroll
- Test a long vertical list at 100 and 400 px/s; compare speed, direction, release/reset and momentum. Reverse the track; test horizontal scrolling.
- Test one pass, finite and infinite repeats, pause/resume and volume emergency stop mid-pass. Verify no restart.
- Export/import and verify speed, gap and track persist. Check short or slow paths on a safe screen.

- Test fixed count and random count, fixed time and random time, including the shortened final pass and a following action. Compare planned duration to actual wall time; pause and resume and verify no extra passes. Verify export/import retains the selected mode, including older profiles.

## Alpha 0.1.6 additions
- Record a finite count scroll followed by tap in Gesture Lab; confirm both run, including a separate settling delay. Repeat with timed and random modes. Confirm indefinite scroll followed by tap is rejected with a clear message.
- Collapse and expand the toolbar, adjust opacity, drag it, and run with compact mode. Check overlapping gestures, both with hardware shortcut enabled and disabled. Verify Stop remains accessible.
- Test single press stop and double-press mode: first press reveals controls, second distinct press within 800 ms stops; held volume key does not count twice. Test after timeout, with idle volume keys, and during long drag. Only enable full auto-hide after verifying the shortcut works reliably on this device.
- Check for updates with no release and while offline. Once stable signed releases exist, test newer release detection, certificate mismatch rejection, download, user-confirmed install, profile retention and Android's security prompts. Do not bypass Play Protect.

## Alpha 0.1.7: post-scroll settling
New scroll actions default to a 500 ms settling delay after the final pass and before the next action. The delay is editable, accepts a fixed value or random range, and is outside the timed scroll budget. Existing saved actions retain their configured delay; set it to 500 ms manually if needed. Verify both count-limited and timed scrolling followed by a tap on device. The reported workaround is evidence of a possible settling issue, not proof of its cause.

## 0.1.8 live editor regression
- Open a harmless target (Gesture Lab), use green plus to create tap, swipe and scroll; hold a palette item and cancel, verifying nothing was inserted.
- Drag numbered starts, drag endpoints, hold to edit sequence position; verify renumbering and persisted coordinates. Test nested groups and wait through sequence menu.
- Collapse, play, pause, stop, expand, close while active and while idle. Check no markers consume automated touches while running, and no overlay remains after close or screen-off.
- Check keyboard input in overlay settings, drawing a curved path, and moving controller to each screen edge. Verify opacity, volume shortcut, profile save/load, existing profile compatibility and scroll settling.

## 0.1.9 compact controller and keyboard regression

- Collapse: verify only a single 36 dp play square remains; tap starts/pauses/resumes; hold expands without triggering playback; drag relocates without triggering playback.
- Confirm natural finish and volume stop leave the square usable and do not force full expansion. Expand and use explicit Stop/Close.
- Open action settings on the target screen; edit numeric order/speed/jitter, tap blank area, use keyboard Done and Android Back. Verify the keyboard can dismiss, Save/Cancel work and markers/controller restore. Repeat for routine settings and main menu.
- Rotate screen with a routine loaded/running; verify geometry change still stops and removes stale controls. Check keyboard show/hide does not close them.
- Install over previous signed version using updater and verify existing profiles are retained.

## 0.1.10 immersive Gesture Lab
- Enter lab on Android 8 and a recent Samsung, verify both system bars hidden in portrait and landscape. Switch away and return; immersive mode reapplies.
- Select Full canvas, verify top lab controls disappear; run test taps at former header/navigation positions and check DOWN/UP counters after restoring controls.
- Reveal transient system bars by an edge swipe, use Back to restore lab controls, then exit; verify normal navigation in main app. Test with floating controller expanded and collapsed.
- Verify screen cutout layout on device; stop a routine before intentionally revealing system bars or leaving the lab.

### Stationary Hold regression
- In Gesture Lab, create one Hold at a clear canvas point with duration 1000 ms; expect one DOWN, one UP, zero CANCEL and about 1000 ms last contact. Repeat with 3000 ms to check continuation. Test volume stop within the first second; no further actions should run after release. Compare actual contact times and confirm the target app recognises the hold.

### 0.1.12 long hold regression
Test a 20000 ms Hold followed by a tap, then stop another long hold early. Check DOWN/UP/CANCEL and duration, and that no touch remains active. Repeat for hold-drag-hold. Verify recovery never taps the target app.

## v0.1.13 Security regression
See SECURITY.md for consent, signer, updater, permission and overlay tests. Keep Play Protect enabled.

## 0.1.14 Falcon Blue presentation regression
- Check portrait/landscape dashboard at normal and large font sizes: headings, cards, buttons and direct Save named routine are readable; no clipped text.
- Verify all toolbar icons and the side palette retain their existing tap/hold behaviour. Compact mode remains 36 dp and does not obstruct more screen area; check opacity and emergency stop.
- Verify numbered markers are legible over bright/dark screens; their coordinates and draggable hitboxes remain unchanged.
- Open action/settings dialogs, type values, dismiss keyboard and confirm Save/Cancel; check readable focus and disabled states.
- Check Gesture Lab controls and full canvas, privacy consent/revoke and signed updater. Re-run long hold and scroll-to-tap regression. Visual verification on a real phone remains required.

## 0.1.15 brand regression
- Confirm the actual neon-purple FW Clicker logo appears in launcher, Android app info and dashboard. Check circular and squircle launcher masks, dark/light launcher backgrounds and small display sizes. Confirm saved routines, gesture execution and signed updates remain functional.

## 0.1.16 multi-finger device regression
- Clear Gesture Lab and use Multi-tap from the green plus palette. Place both default markers in the canvas. Test selected gesture once. Expect DOWN 2 / UP 2 / CANCEL 0 / Fingers 0 / Peak 2.
- Tap a marker → Record finger positions → tap 3, 4 or 5 distinct places sequentially → Save. Repeat one-shot tests; expected down/up and peak equal recorded finger count, no stranded touches. Independently drag the first and last markers.
- Try 1000 ms contact and stop mid-contact: current short chord completes, no next action runs. Test repeated chords followed by ordinary tap/hold, nested group, random duration and shared jitter.
- Confirm toolbar collision guard, device rotation, screen-off, cancellation, profile save/load/duplicate/export/import. Invalid 1/6 points, duplicate pixel, or duration >1000 ms rejected. Keep tests on safe local screens.
- Run existing Hold regression (20 seconds, normal release and emergency stop), single tap, scroll, update and consent checks. Actual Android multitouch delivery requires owner device testing.
