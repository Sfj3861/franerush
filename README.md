# FrameRush

A deliberately simple native Android app built with Kotlin, Jetpack Compose and AndroidX Media3.

## What it does

- Opens the phone's camera app to record a video.
- Imports a video from device storage.
- Plays the selected video inside the app.
- Lets the user choose a virtual-FPS target from 3 to 480.
- Reads the source video's nominal frame rate from its video-track metadata when available.
- Calculates playback speed from the source and target frame rates.

## Playback calculation

```
playback speed = requested virtual FPS / source video FPS
```

For example, a 30 FPS recording with a 120 FPS target plays at 4x speed. A 30 FPS recording with a 3 FPS target plays at 0.1x speed.

The app limits playback speed to 0.05x–32x. If the requested target would exceed that range, the UI shows the effective virtual FPS.

**Important:** this is temporal acceleration/deceleration, like increasing or decreasing an emulator's emulation speed. It does not create intermediate frames and does not change the phone screen's physical refresh rate.

If the file does not contain usable frame-rate metadata, the app assumes 30 FPS and labels the value as estimated.

## Build

Open the repository in Android Studio, let Gradle sync, then run the `:app` configuration on an Android device or emulator.

## Current scope

FrameRush is intentionally a small first version: camera capture, video import, FPS selection and playback. It does not yet export a newly encoded copy of the processed video. The project has not yet been verified by a successful Android build on a device.
