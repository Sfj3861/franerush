# FrameRush

Android app built with Kotlin and Jetpack Compose.

## Current MVP

- Record a video using the phone's camera app.
- Import an existing video.
- Play it inside FrameRush using AndroidX Media3.
- Select a virtual-FPS target from 3 to 480.
- Estimate source FPS from video metadata (fallback: 30 FPS).
- Calculate playback speed as:

```
playbackSpeed = targetFps / sourceFps
```

This changes the playback timeline: for example, a 30 FPS source with a 120 FPS target plays at 4x speed. It does **not** create new frames or change the phone display's physical refresh rate.

## Build

Open the repository in Android Studio (recent version with Android Gradle Plugin 8.7.3 support), allow Gradle sync, then run the `:app` configuration on an Android device or emulator.

## Current limitations

- The camera recording flow uses the device's installed camera application.
- Source FPS metadata is not present in every video; in that case FrameRush assumes 30 FPS.
- Playback speed is currently capped at 16x for stability.
- No APK has been built or device-tested yet.
