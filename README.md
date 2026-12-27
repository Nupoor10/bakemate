# BakeMate

BakeMate is an Android baking companion for guided recipes, hands-free step navigation, kitchen timers, and short breathing breaks.

## Features

- **Guided recipes:** Browse five sample recipes, view preparation and nutrition information, and check off ingredients, equipment, and prep tasks before baking. Starting with unchecked items gives the option to review the checklist or continue.
- **Baking mode:** Follow recipe instructions one step at a time. On-screen controls remain available throughout the flow.
- **Camera gestures:** After eye and head-tilt calibration, tilt right to advance a step and left to go back. A deliberate double blink reads the current step aloud or stops playback; closing both eyes for about a second toggles the current step's suggested timer. A long wink switches between an active bake and Unwind.
- **Read aloud:** Uses Android text-to-speech to read the current recipe step.
- **Kitchen timers:** Start suggested step timers or add labeled timers from All timers. Timers can be paused, resumed, or removed.
- **Timer notifications:** The calibration screen requests camera and notification access when needed. On Android 12 and later it also provides access to the system's alarms-and-reminders setting for more reliable timer delivery.
- **Unwind:** Preview the camera and position your face and upper chest before starting. Live breathing metrics may take time to appear, but the three-minute session can start while they load. Pause, resume, or finish early; a summary appears when the session completes. The live camera preview is hidden during the session.
- **Resume:** The app restores an in-progress checklist or bake and saved timers after it is closed.
- **Help:** An in-app guide explains setup, gestures, timers, and Unwind.

## Technical overview

- **Platform:** Kotlin, Android SDK (minimum API 28, target API 35), Java 17, Jetpack Compose, and Material 3.
- **UI and state:** Compose screens are driven by `BakeState` in `BakeViewModel`. `MainActivity` connects the view model, camera/sensor controller, read-aloud controller, and timer alarms.
- **Camera and sensing:** SmartSpectra SDK 3.5.0 uses the front camera for face landmarks and breathing metrics. `SmartSpectraController` manages the SDK lifecycle and gesture recognition; `HeadTiltRecognizer` handles step navigation, while `BreathingSignalTracker` filters and presents live breathing data. Live sensing requires a configured API key and camera access.
- **Persistence:** Jetpack DataStore stores the current recipe/checklist or baking step and timer state locally so they can be restored later.
- **Alarms and notifications:** `TimerAlarmReceiver` schedules timer completion alarms with `AlarmManager` and posts notifications through a dedicated Android notification channel. It uses exact alarms when permitted and an inexact fallback otherwise; Android may delay alerts if exact-alarm access is unavailable or notifications are disabled.
- **Text-to-speech:** `ReadAloudController` uses the device's Android TTS engine.

## Run in Android Studio

1. Open this folder in Android Studio and allow Gradle to sync. Install the Android SDK packages requested by the IDE.
2. Select an emulator or connected Android phone and press Run.
3. Before hands-free baking, use the calibration screen to grant permissions and follow the eye and head-tilt prompts. You can use on-screen controls if camera sensing is unavailable.

On Windows, build the debug APK with:

```powershell
.\gradlew.bat :app:assembleDebug
```

Gradle needs internet access on the first build.

## Enable live sensing

1. Copy `secrets.properties.example` to `secrets.properties` in the project root.
2. Set `SMARTSPECTRA_API_KEY` to your Presage key.
3. Sync and rebuild, then grant camera access and complete calibration.

The secrets file is ignored by Git. The key is embedded in the debug APK, so do not distribute a key-bearing build; use the SDK's OAuth setup for production. BakeMate disables SmartSpectra's optional telemetry before starting a session.

## Project layout

- `app/src/main/java/com/bakemate/app/BakeMateUi.kt` — Compose screens and user interactions.
- `app/src/main/java/com/bakemate/app/BakeViewModel.kt` — sample recipes, app state, navigation, checklists, and timers.
- `app/src/main/java/com/bakemate/app/BakeSessionStore.kt` — local session and timer persistence.
- `app/src/main/java/com/bakemate/app/SmartSpectraController.kt` — camera lifecycle, face metrics, and blink/wink recognition.
- `app/src/main/java/com/bakemate/app/HeadTiltRecognizer.kt` — calibrated head-tilt navigation.
- `app/src/main/java/com/bakemate/app/BreathingSignal.kt` — breathing-signal tracking and guide timing.
- `app/src/main/java/com/bakemate/app/ReadAloudController.kt` — Android text-to-speech.
- `app/src/main/java/com/bakemate/app/TimerAlarmReceiver.kt` — timer alarms and completion notifications.
- `app/src/main/java/com/bakemate/app/MainActivity.kt` — app entry point and controller wiring.

## Notes

The recipes are sample content. Gesture thresholds are experimental and should be tested on a physical device; an emulator camera may not provide a usable face signal. Breathing guidance is for general wellness and is not a medical or diagnostic tool.
