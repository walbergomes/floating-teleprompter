# Floating Teleprompter

[![CI](https://github.com/walbergomes/floating-teleprompter/actions/workflows/ci.yml/badge.svg)](https://github.com/walbergomes/floating-teleprompter/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)
![Hilt](https://img.shields.io/badge/DI-Hilt-2196F3)
![License](https://img.shields.io/badge/license-MIT-blue)

An Android teleprompter that **floats over your camera app**. Record with the phone's own camera (or Instagram,
TikTok, Google Meet…) while your script scrolls in a small window right below the front lens, so you keep
looking at the camera.

<p align="center">
  <img src="docs/images/floating-window.png" width="250" alt="The script scrolling in a floating window at the top of the screen, over the camera app">
  &nbsp;
  <img src="docs/images/full-screen.png" width="250" alt="Full-screen mode: large text on a black screen with a reading line">
  &nbsp;
  <img src="docs/images/editor.png" width="250" alt="Script editor with pause and reminder markers">
</p>

> The app's interface is in Brazilian Portuguese (strings are in `strings.xml`, ready for translation).

## Why

Most teleprompter apps record the video themselves, so you lose what the phone's camera app does best:
stabilization, HDR, high bitrates, the microphone of your choice. This one takes the opposite approach:

- **It never records.** Your usual camera app does, at full quality.
- **The text never shows up in the video.** The camera records its sensor, not the screen.
- **No camera, microphone or internet permission.** Scripts stay on the phone.

When the phone is used *only* as a prompter (say, under a beam-splitter glass while another camera records),
a **full-screen mode** turns the whole screen into the teleprompter.

## Features

### Floating window

- **Reading line** a third of the way down: the text starts on it, so the first line doesn't vanish a second
  after pressing play, and every line spends the same time on screen after being read. Text already read and
  text still to come is dimmed.
- Smooth, frame-time based scrolling at 60/90/120 Hz, with the speed shown as a multiplier (`1.0×`, `1.5×`…).
- Tap the text to pause or resume; the controls fade out while reading. Optional countdown before starting.
- **Adjust mode** to move and resize the window. The handles sit away from the screen edges, where Android's
  back gesture would otherwise kick you out of the camera app. Position and size are remembered separately for
  portrait and landscape.
- A notification to pause or close the teleprompter from anywhere.

### Full-screen mode

- Immersive black screen that stays on, with the text kept clear of the camera hole.
- Its own font size (up to 120 sp, readable from a couple of meters) and speed, adjusted on the screen itself.
- Orientation lock: a phone lying flat under a teleprompter glass can't tell which side is up.
- **Volume keys change the speed**, so a cheap Bluetooth selfie remote works as a speed control.

### Scripts

- List with search and estimated duration; editor with word count.
- **Markers** in the text:
  - `[pausa]` stops the scrolling until you tap;
  - `[pausa 3s]` stops for 3 seconds and goes on by itself;
  - any other `[note]` is a reminder (highlighted, not meant to be read aloud).
- **Import** from the clipboard, from a `.txt` file (UTF-8 or Windows-1252), or with *Share* from any app.
- **Mirrored text** for beam-splitter glass teleprompters.

## Screenshots

| Scripts | Choosing the mode | Adjusting the window | Font and orientation | Settings |
|:---:|:---:|:---:|:---:|:---:|
| <img src="docs/images/scripts.png" width="160" alt="Script list"> | <img src="docs/images/start-mode.png" width="160" alt="Choosing between floating window and full screen"> | <img src="docs/images/adjust-mode.png" width="160" alt="Adjust mode with move and resize handles"> | <img src="docs/images/full-screen-panel.png" width="160" alt="Font size and orientation panel in full screen"> | <img src="docs/images/settings.png" width="160" alt="Reading settings with live preview"> |

## How it works

```mermaid
flowchart LR
    subgraph app["Floating Teleprompter"]
        screens["Compose screens<br/>scripts · editor · settings"]
        service["TeleprompterService<br/>foreground service"]
        overlay["Floating window<br/>TYPE_APPLICATION_OVERLAY"]
        full["Full-screen mode<br/>ViewModel"]
        session["TeleprompterSession<br/>script + ScrollEngine"]
        data[("Room: scripts<br/>DataStore: preferences")]
    end
    camera["Camera app<br/>records video and audio"]

    screens -->|"start(scriptId)"| service
    screens -->|navigate| full
    service --> overlay
    service --> session
    full --> session
    session --> data
    screens --> data
    overlay -.->|"floats over, never takes focus"| camera
```

Some details worth a look in the code:

- **Compose inside a service.** The floating window is a `ComposeView` added to the `WindowManager` by a
  foreground service (`specialUse`). The service provides its own lifecycle, saved state and view model store
  owners, since there is no Activity behind it. The window is `FLAG_NOT_FOCUSABLE`, so the camera app keeps the
  focus.
- **Frame-time scrolling.** [`ScrollEngine`](app/src/main/java/com/floatingteleprompter/scroll/ScrollEngine.kt)
  is plain Kotlin with no Android dependency: it advances by the real time between frames (`withFrameNanos`),
  in dp/s so it reads the same on any screen, with a capped frame delta and a `Double` accumulator. It handles
  countdown, pause markers and timed holds, and is covered by unit tests.
- **No recomposition per frame.** The scroll offset is read only in the draw phase (`graphicsLayer`), and the
  reading line's dimming is a single alpha mask (`BlendMode.DstIn` on an offscreen layer).
- **One session, two hosts.** [`TeleprompterSession`](app/src/main/java/com/floatingteleprompter/teleprompter/TeleprompterSession.kt)
  holds the loaded script and the engine. The service hosts it for the floating window and a ViewModel hosts
  it for the full screen; each mode keeps its own font size and speed.
- **Dragging a window that moves under your finger.** The adjust mode works with raw screen coordinates
  (`MotionEvent.rawX/rawY`), since coordinates relative to the window change while it moves. The handles are
  excluded from system gestures.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.4 (100%) |
| UI | Jetpack Compose, Material 3 (Material You colors, always dark), also inside the overlay |
| Architecture | MVVM + unidirectional data flow, `StateFlow` |
| Async | Coroutines + Flow |
| Persistence | Room (scripts), DataStore Preferences (reading preferences, window bounds) |
| DI | Hilt (KSP) |
| Navigation | Navigation Compose with type-safe routes |
| Build | Gradle Kotlin DSL, version catalog, AGP 9 |
| SDK | min 26 · target 36 · compile 37.2 |
| Tests | JUnit 4, kotlinx-coroutines-test, Turbine, Compose UI tests |

## Project structure

```
app/src/main/java/com/floatingteleprompter/
├── ui/              # Compose screens: scripts, editor, settings, onboarding, full screen
├── teleprompter/    # session and reading view shared by the floating window and the full screen
├── overlay/         # foreground service, overlay window, adjust mode
├── scroll/          # ScrollEngine: frame-time scrolling, no Android dependency
├── importing/       # clipboard, .txt and share import
├── data/            # Room database, DataStore preferences, repositories
├── domain/          # models (scripts, preferences, markup parsing)
├── permissions/     # overlay and notification permission checks
└── di/              # Hilt modules
```

## Building

Requirements: **JDK 17** and the **Android SDK Platform 37.2** (Android 17 QPR, required by the current AndroidX
libraries).

```bash
./gradlew installDebug                 # build and install on a connected device
./gradlew testDebugUnitTest            # unit tests
./gradlew lintDebug                    # Android lint
./gradlew connectedDebugAndroidTest \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true   # instrumented tests, keeps the app's data
```

On first launch the app asks for the *display over other apps* permission (granted by the user in the system
settings) and, on Android 13+, for notifications.

## Roadmap

- [x] **MVP**: scripts, floating window with scrolling and controls, foreground service, settings
- [x] **UI/UX**: reading line, adjust mode away from the back gesture, Material 3 redesign
- [x] **Scripts**: mirrored text, import, pause and reminder markers
- [x] **Full-screen mode**: own font size, speed and orientation, volume-key speed control
- [ ] To evaluate: in-app camera (CameraX), voice-guided scrolling in full screen, iOS via Kotlin Multiplatform

## License

[MIT](LICENSE)
