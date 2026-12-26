# Trinity

Trinity is a modern Kotlin and Jetpack Compose short video recording, multi-segment editing, effects, background music, and MP4 export studio for Android.

## Features

- **Camera Recording Studio**: Real CameraX live preview and video capture with multi-session segmented progress bar, speed presets (`0.25x`, `0.5x`, `1.0x`, `2.0x`, `4.0x`), front/back camera flip, flash/torch cycling, tap-to-focus reticle, mute toggle, zoom/exposure/microdermabrasion sliders, bundled LUT filter strip, and configurable duration/resolution/bitrate/FPS settings.
- **Multi-Segment Video Editor**: Synchronized clip playback and background music mixing, drag-and-tap timeline scrubber with effect overlays, per-clip trim range slider, clip add/replace/remove via the Android Photo Picker, effect stamping with undo/clear, and filter intensity controls.
- **Background Music Picker**: Preview and trim the bundled Trinity sample track (`douyin_quanjiwu.mp3`) or import local audio files with an animated waveform visualizer, search, and category filters.
- **MP4 Export Studio**: Real multi-segment trimming and MP4 muxing via `MediaExtractor` + `MediaMuxer` with configurable encoding profile (persisted with DataStore), progress tracking, cancel support, inline playback preview, Gallery copy saving (`MediaStore`), and sharing via `FileProvider`.

## Permissions

- `CAMERA` and `RECORD_AUDIO` (requested at runtime for shooting video)
- `VIBRATE` (tactile shutter feedback)
- Zero broad storage permissions: video import uses Android Photo Picker (`PickVisualMedia`) and audio import uses the Storage Access Framework (`OpenDocument`).

## Requirements

- Android 7.0+ (API 24+)
- JDK 21, AGP 9.1.1, Gradle 9.3.1

## Credits

Trinity is based on [wlanjie/trinity](https://github.com/wlanjie/trinity), an open source short video SDK by Wang LianJie (wlanjie). The native recording, editing and export engine in `library/` is that work.

## License

Copyright 2019 Trinity, Inc.
Copyright (C) 2019 Wang LianJie

Licensed under the Apache License, Version 2.0. See `LICENSE` for details.
