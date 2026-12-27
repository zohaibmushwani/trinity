# Trinity

Trinity is a video editor for Android, made for short videos on TikTok, Instagram and YouTube. It is written in Kotlin and Jetpack Compose, with a C++ engine that draws and mixes both the preview and the saved file.

## Features

- **Timeline**: several video, text and sound lanes. Drag to trim or move, split, duplicate, delete, reorder and zoom. Items snap to clip edges and beats, and every change can be undone.
- **Clip tools**: speed, filters, effects, colours, frame shape, and moving a clip over time.
- **Text, stickers and pictures** on top of the video, and captions.
- **Sound**: music from the phone, voice recording, volume and fades.
- **Camera**: record several clips in a row with a timer, a speed and a filter.
- **Saving**: MP4 at 540p, 720p or 1080p, in the app and the phone's gallery.

The plan and its stages are in `docs/PLAN.md`.

## Permissions

- `CAMERA` and `RECORD_AUDIO` (requested at runtime for shooting video)
- `VIBRATE` (a small tap when items snap or recording starts)
- `WRITE_EXTERNAL_STORAGE` on Android 9 and older only, to add saved videos to the gallery
- Videos and music are chosen with the Android pickers, which need no permission.

## Requirements

- Android 7.0+ (API 24+)
- JDK 21, AGP 9.1.1, Gradle 9.3.1

## Credits

Trinity is based on [wlanjie/trinity](https://github.com/wlanjie/trinity), an open source short video SDK by Wang LianJie (wlanjie). The native recording, editing and export engine in `library/` is that work.

## License

Copyright 2019 Trinity, Inc.
Copyright (C) 2019 Wang LianJie

Licensed under the Apache License, Version 2.0. See `LICENSE` for details.
