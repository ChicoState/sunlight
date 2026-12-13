# Sunlight UI

## Intended experience

Use several chosen times each day to prompt a sunlight check, spend a chosen
amount of time in sunlight while only user-allowed apps remain available, then
regain app access automatically.
A hold-to-unlock emergency action should allow earlier access. Regular sunlight
checks during the routine remain planned; their cadence and interruption behavior
still need definition. Fifteen minutes is the default, not a fixed requirement.

## Current interface

- Home displays a labeled streak count and a flame beneath the subtitle.
  The flame uses the original colors of the highest milestone reached at 0, 1,
  7, 30, or 100 days.
- One morning panel shows the weekday and time of the next Sunlight Time above
  the sunlight duration. Its Add Sunlight Time action opens Alarms, where each
  row shows a clock time and its repeat days. The native picker lets users
  choose specific weekdays or Every day. The trash action removes the whole row.
- Keep the primary routine action directly below that panel. Show status inside
  the panel and a large time-remaining display only while the timer runs.
- Use “Sunlight Time,” “sunlight duration,” and “morning routine,” rather than
  “Focus.”
- Duration uses a native NumberPicker with 1–120 minutes, Save, and Cancel.
- Save the weekly schedule to local DataStore. Migrate previously saved times
  to repeat every day. Freeze edits while active.
- The normal routine waits until the next Sunlight Time before requesting camera
  permission or opening the camera. Each later time clears an active countdown or
  partial reading and starts a fresh check. If permission is denied, keep an Allow camera action.
  The light check requires three seconds of qualifying brightness. On phones
  with an ambient light sensor, the check requires at least 5,000 lux around
  the phone along with a bright overall camera frame, near-saturated pixels
  covering at least 10% of the frame, or a compact near-saturated spot such as
  the solar disk. If the sensor is absent or Android cannot enable it, a bright
  overall camera frame is required.
  Home shows when the surrounding light or the camera scene is too dim.
  Camera frames stay in memory. The app does not save or transmit images.
- Debug builds show a secondary “Debug: simulate sunlight” action. This starts
  a marked test immediately without camera access or changing the saved schedule.
  Simulated readings exercise the same three-second check as the camera.
  Release builds do not expose the action, and the handler rejects it too.
- During an active debug run, show a native Time speed slider from 1×–100×.
  Apply every drag update immediately, with an accessible current-speed label.
  A monotonic simulated clock preserves elapsed progress when speed changes;
  light detection, countdown display, and completion share that clock. Reset to
  1× on each new run. Normal routines keep real-time behavior.
- During a normal active routine, request the user-managed draw-over-other-apps
  permission and show a semi-transparent red/amber overlay through a foreground
  service only while Sunlight is in the background. Returning to Sunlight removes
  the overlay. This is an app overlay, not Android's global Night Light setting;
  it is unavailable when the user denies the permission and is disabled for debug
  runs.
- At the start of a normal routine, ask the user whether to open Android's Night
  Display settings. The app cannot enable or configure this system setting itself;
  users may enable it and choose its intensity there.
- Retain bottom navigation outside scrolling content: Home, Blocked apps, Alarms,
  Settings. Settings stays farthest right. Blocked apps provides nightly-lock
  controls, Alarms manages the weekly schedule, and Settings remains a title-only
  placeholder. Each icon has a text label and tab selection semantics.
- Blocked apps shows the lock status (live region), a setup row when the
  "Sunlight app lock" accessibility service is off (with links to Accessibility
  settings and App info), a "Lock apps nightly" switch, a lock time edited with
  the same native TimePicker dialog as wake-up time (default 10:00 PM), and a
  checkbox list of launchable apps with labels and icons. A Select all button
  beside the list heading selects every listed app and becomes Clear all once
  every app is selected. Sunlight, the phone
  app, Settings, and home-screen apps are not listed and are never locked.
  Changes save to the local `app_lock` DataStore and take effect from the next
  lock time. While locked, the controls are disabled and a hold-for-emergency-
  unlock action is shown.
- A locked app is dismissed with the accessibility Home action and then
  covered by a full-screen block screen with Go to home screen,
  Open Sunlight, and emergency unlock. Back goes home. Emergency unlock is a
  long-press (or named accessibility action) followed by a 10-second countdown
  that a tap cancels; it is recorded as an emergency, never as a completed
  routine. See [ADR-003](decisions/ADR-003-nightly-app-lock.md).
- Keep the hold-to-exit action fixed above navigation on every page during a
  routine. A tap does not exit; a named accessibility long-press action does.
- Preserve the charcoal/amber palette, dim red active display, system insets,
  wrapping text, scrollable Home, and minimum 48 dp navigation/56 dp action targets.

## Design guidance

[Material's card guidance](https://github.com/material-components/material-components-android/blob/master/docs/components/Card.md)
groups related content and actions in a common surface. This informs the unified
morning panel instead of visually independent time and routine cards.
[Material lists](https://m3.material.io/components/lists/overview) inform the repeated
label/value/action structure. [Android's permission guidance](https://developer.android.com/training/permissions/requesting)
recommends requesting permission in context and allowing graceful denial; this
informs the delayed camera request and explicit retry action. These are layout
and permission choices. App blocking follows ADR-003; no alarm is implemented.

## Remaining preview limitations

The foreground prototype waits for each scheduled time, checks brightness,
stops the camera, then runs the chosen timer. A later scheduled time resets that
timer and requires a new check. Bright artificial light can pass the check. No
alarm rings and sunlight is not checked continuously
between scheduled times. The UI describes this as a preview. See
[ADR-002](decisions/ADR-002-routine-light-input.md) for shared light-input behavior
and [ADR-004](decisions/ADR-004-weekly-sunlight-times.md) for weekly scheduling.
An active routine survives rotation and process recreation; a partially detected
light check restarts. [ADR-003](decisions/ADR-003-routine-state-ownership.md) records
that `SunlightViewModel` owns this state and the Activity only hosts the UI.

Apps selected on Blocked apps are locked from the nightly lock time until a real
(non-debug) routine reaches its finished state. Ending early or the app being
killed mid-countdown does not unlock them; restarting the routine waits for the
next wake-up time, so the emergency unlock is the way out that day. Locking
needs the accessibility service and is not a device lock: disabling the service,
uninstalling, split-screen, or picture-in-picture can bypass it.

## Verification

Run `./gradlew --no-daemon verify` for logic, compilation, and static checks;
`./gradlew --no-daemon :app:connectedDebugAndroidTest` for picker persistence,
navigation, custom duration, debug input, waiting behavior, hold-to-exit, and the
Blocked apps page and block screen (checkboxes, setup row, frozen edits,
emergency countdown). Actual blocking of another app needs a device or emulator
with the accessibility service enabled.
Visually inspect Home, the duration picker, active timer, small screens, and
enlarged text. A physical device is still needed to validate the light heuristic.
