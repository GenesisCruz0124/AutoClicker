# AutoClicker

A customizable auto-clicker and macro app for Android. Tap multiple points, perform
swipes/slides, and build **macros** where each step defines how many times to click, the
interval between clicks, and the delay before the next step runs.

## Features

- **Multiple tap points and swipes** in a single macro, executed in order.
- **Per-step controls** ("job" settings):
  - *Times to click* — how many times the step repeats.
  - *Interval between clicks* — delay between those repeats.
  - *Delay before next step* — pause before the following step.
- **Macro looping** — repeat the whole sequence a fixed number of times or indefinitely,
  with an optional delay between loops.
- **Two gesture engines**:
  - **Accessibility (no root)** — works on any stock phone (Android 7.0+) using
    `AccessibilityService.dispatchGesture`.
  - **Root** — shells out to `input tap` / `input swipe` via `su` for rooted devices;
    falls back to accessibility when root isn't available.
- **Floating control bubble** to start/stop macros over other apps.
- **On-screen coordinate picker** — point to the exact spot instead of typing coordinates.
- **Save / load named macros** (Room database).

## Requirements

- Android 7.0 (API 24) or newer.
- Two permissions, granted from the in-app "Setup required" card:
  1. **Accessibility** — enables gesture output (Settings ▸ Accessibility ▸ AutoClicker).
  2. **Draw over other apps** — for the floating control bubble and picker.
- Notification permission is requested automatically on Android 13+.

## Project layout

```
app/src/main/java/com/autoclicker/app/
  model/     Domain models (Macro, MacroStep, StepType, EngineMode)
  data/      Room entities, DAO, database, repository
  engine/    GestureDispatcher (accessibility + root) and the MacroEngine executor
  service/   ClickAccessibilityService, MacroForegroundService
  overlay/   OverlayManager (control bubble + coordinate picker)
  ui/        Compose screens, ViewModels, navigation, theme
  util/      Permission helpers
```

## Building

```bash
./gradlew assembleDebug        # build the debug APK
./gradlew testDebugUnitTest    # run JVM unit tests
```

The build requires the Android SDK (set `ANDROID_HOME` or add a `local.properties` with
`sdk.dir=/path/to/Android/sdk`).

## How the pieces fit together

1. The user builds a macro in the **editor** (`MacroEditorScreen`); coordinates are captured
   by the overlay **picker** and delivered back through `PickerBus`.
2. Tapping **Run** arms `MacroForegroundService`, which shows the floating bubble.
3. Pressing ▶ on the bubble runs `MacroEngine`, which loops the steps and dispatches each
   tap/swipe through the accessibility or root `GestureDispatcher`.

## Testing

- **Unit tests** (no device): `MacroEngine` sequencing/looping/delays against a fake
  dispatcher, and `MacroRepository` persistence against an in-memory Room database.
- **Manual** (device/emulator):
  1. Enable Accessibility + overlay permissions from the setup card.
  2. Create a macro with two taps and a swipe; set click counts and delays; Run.
  3. Switch to another app and press ▶ on the bubble — confirm the taps/swipes land on the
     right spots, the sequence loops the configured number of times, and Stop halts it.
  4. On a rooted device, switch the engine to **Root** and re-run.

## Notes

Gestures use absolute screen pixel coordinates. Image/pixel-based triggers and
resolution-independent coordinates are possible future enhancements.
