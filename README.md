# FrameRush

Android app for recording or importing videos and controlling playback speed through a virtual-FPS target.

## Concept

Choose a target virtual FPS (3–480). FrameRush reads the source video's nominal frame rate and derives a playback speed multiplier:

`playbackSpeed = targetFps / sourceFps`

This changes elapsed video time, not the physical refresh rate of the phone display and not the number of unique frames captured by the source.

## Status

Initial project setup. Android implementation follows in subsequent commits.
