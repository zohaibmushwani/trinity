# Trinity

Trinity is a video editor for Android, made for short videos on TikTok, Instagram and YouTube. It is written in Kotlin and Jetpack Compose, with a C++ engine that draws and mixes both the preview and the saved file.

## Features

- **Timeline**: several video, text and sound lanes. Drag to trim or move, split, duplicate, delete, reorder and zoom. Items snap to clip edges and beats, and every change can be undone. Works upright, on its side, on tablets and in full screen.
- **Clip tools**: speed from 0.1x to 100x with curves you can draw, reverse, crop, turn and mirror, own look per clip, transitions, effects, filters (also your own .cube files), frame shape and background, ready movements and own movements.
- **Text, stickers and pictures** on top of the video, with fonts, styles you can save, and movements.
- **Captions**: type them, tap along with the voice, speak them, or import and share SRT and LRC. The word that is spoken can light up.
- **Sound**: music from the phone, made-for-Trinity music and sound effects, sound taken from a video, voice recording, a volume line, fades, and lower music under a voice.
- **Live camera**: the editor's own filters and effects, face stickers, makeup, skin smoothing, and a blurred or replaced background. What is seen is what is recorded and what the editor shows. Records several clips in a row, with a timer, a speed and a song. Faces and people are found on the phone itself ([licences](docs/licenses)); the app has no internet permission.
- **Saving**: MP4 up to 1080p at 60 fps (4K and HEVC are premium, where the phone can), all or a part, for TikTok, Reels, Shorts, YouTube and WhatsApp, with a cover. It goes on in the background.
- **Guided first video**: five small steps on the real editor, which can be skipped.

The plan and its stages are in `docs/PLAN.md`.

## Permissions

- `CAMERA` and `RECORD_AUDIO` (requested at runtime for shooting video)
- `VIBRATE` (a small tap when items snap or recording starts)
- `READ_MEDIA_AUDIO` (`READ_EXTERNAL_STORAGE` on Android 12 and older): asked for only when the user wants to see the songs on the phone; a file can also be chosen without it
- `POST_NOTIFICATIONS`, foreground service and `WAKE_LOCK`: saving in the background, with its progress in a notification
- `WRITE_EXTERNAL_STORAGE` on Android 9 and older only, to add saved videos to the gallery
- Videos and photos are chosen with the Android picker, which needs no permission.

## Requirements

- Android 7.0+ (API 24+)
- JDK 21, AGP 9.1.1, Gradle 9.3.1

## Credits

Trinity is based on [wlanjie/trinity](https://github.com/wlanjie/trinity), an open source short video SDK by Wang LianJie (wlanjie). The native recording, editing and export engine in `library/` is that work.

## License

Copyright 2019 Trinity, Inc.
Copyright (C) 2019 Wang LianJie

Licensed under the Apache License, Version 2.0. See `LICENSE` for details.
