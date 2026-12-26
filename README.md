# BakeMate

An Android baking companion built with Kotlin, Jetpack Compose and SmartSpectra.

## Run in Android Studio

1. Open this folder in Android Studio and allow Gradle to sync. Install the Android SDK packages requested by the IDE. The project supports Android API 28 or newer.
2. Select an emulator or connected Android phone and press Run.
3. Before starting a bake, complete the camera and gesture setup. Button controls remain available if camera gestures are unavailable.

## Setup and controls

- Before baking, setup asks for camera, microphone and timer notification permissions, then calibrates open eyes and head tilts.
- Tilt right to advance a recipe step. Return to center between tilts. Tilt left to go back.
- Hold both eyes closed for about one second, then release, to start or pause the current recipe step timer.
- Blink both eyes twice quickly to start or stop voice listening. Say a phrase containing **checklist** to open the recipe checklist, or **baking** to return to the current step. Listening ends after 15 seconds or a second double blink.
- Hold one eye closed while the other stays open to read the current step aloud.
- Open **Help** from the home screen for the gesture guide. On-screen controls remain available.

## Recipe checklist and timers

Each sample recipe includes ingredients, equipment and preparation items. Check items individually or use **Select all**. Starting with unchecked items shows a warning and lets you review or continue.

Timed recipe steps have a suggested timer. **All timers** keeps multiple timers visible and lets you add a labeled timer for another task, such as icing. Timer alerts use Android notifications. Android may require the optional exact-alarm setting for the most precise background alerts; timers still use a best-effort alarm if that setting is off.

## Bake & Unwind

A breathing break opens its own summary. Choose **Resume baking** to return to the same step. Live breathing sensing needs the face and upper chest visible and may take about 30 seconds to settle.

## Enable live sensing

1. Copy `secrets.properties.example` to `secrets.properties` in the project root.
2. Set `SMARTSPECTRA_API_KEY` to your Presage key.
3. Sync and rebuild, select **Live camera** during setup, grant permissions and calibrate.

The secrets file is ignored by Git. The key is included in the debug APK, so use the SDK's OAuth setup for production and avoid distributing a key-bearing build. The app disables SmartSpectra's optional telemetry before starting a session.

Emulators are useful for UI and integration checks, but their virtual camera may not provide a real face for gesture analysis. Physical-device testing is needed to assess gesture reliability. The app keeps manual controls available.

## Project layout

- `BakeViewModel.kt` holds sample recipes, navigation, checklists and timers.
- `BakeMateUi.kt` contains Compose screens.
- `SmartSpectraController.kt` manages camera lifecycle and face gesture recognition.
- `HeadTiltRecognizer.kt` contains calibrated head-tilt navigation.
- `HeadNodRecognizer.kt` contains the retired experimental recognizer and is not connected to app actions.
- `ReadAloudController.kt` manages Android text-to-speech.
- `VoiceCommandController.kt` manages timed Android speech recognition and command matching.
- `TimerAlarmReceiver.kt` posts timer completion notifications.
- `MainActivity.kt` connects the UI and controllers.

On Windows, use `.\gradlew.bat :app:assembleDebug` to build. Gradle needs internet access on the first build.

The recipes are sample content. Gesture thresholds are experimental and need physical-device testing. The breathing display is for general wellness and has no diagnostic interpretation.
