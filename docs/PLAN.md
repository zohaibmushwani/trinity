# Trinity editor plan

Status on 2026-12-30: all 8 stages are in the code. What was tested, and how, is in [REPORT.md](REPORT.md). The sections below are the plan as it was approved on 2026-12-27.

The work is on the Compose editor added in commit `c224e2f`. The older sample app is in `legacy/` and is not being developed.

- Designs and reasons: [design/SCREEN_CHOICES.md](design/SCREEN_CHOICES.md)
- Research and sources: [RESEARCH.md](RESEARCH.md)
- Instructions log: [guidelines/GUIDELINES_LOG.md](guidelines/GUIDELINES_LOG.md)

## Where the app is today

This comes from reading the code. The app has not been compiled or run on a phone for this plan.

| Area | Already in the code | Missing |
|---|---|---|
| Timeline | Import, split, duplicate, delete, move left or right, zoom, undo and redo | Drag to trim, drag to reorder, snapping to clip edges, more than one video or music track |
| Undo | Covers most button actions | Does not cover sliders or dragging text and stickers |
| Clip tools | Speed, filters, colour, 15 effects, keyframes | Transitions are stored but never drawn; clip volume has no control; keyframes have no volume |
| Text and stickers | Can be added and dragged in the preview | They are left out of the saved video |
| Captions | Typing and Android speech recognition | SRT and LRC import, editing the timing |
| Sound | One music track, voice recorder | Music and voice-over are left out of the saved video; fades have no effect; no ducking |
| Saving | MP4, progress, cancel, size estimate | Time left, background saving, a chosen region, platform presets, safe-area guides |
| Projects | Manual save | Automatic save, so leaving the editor can lose work today |

The most serious problem is that **the saved video does not match the preview**. Text, captions, stickers, picture-in-picture, transitions, music and voice-over do not reach the saved file. If a project has music, the saved video has no sound at all. The cause is that preview and saving use two separate drawing systems.

## The engine, and the licence problem

The original library contains a ready-made copy of FFmpeg, a video toolkit. That copy was built with an option that makes it illegal to pass on to other people. The file itself contains the text "nonfree and unredistributable", and [FFmpeg's licence page](https://ffmpeg.org/doxygen/8.0/md_LICENSE.html) says that option makes the result unredistributable. An app that contains it should not be published on Google Play or shared as an APK. The library also contains x264, whose GPL licence would require the whole app's source code to be published under the GPL, unless a commercial licence is bought.

The current app does not include that library, so it does not have this problem. The plan keeps it that way:

- **Video reading and writing** uses the encoder and decoder chips already in the phone, through Android's MediaCodec and MediaMuxer. This needs no bundled FFmpeg or x264, and is normally faster than encoding on the processor.
- **Drawing and sound mixing** move into a small new C++ engine. One engine draws both the preview and the saved video, so they match. It handles layers, transitions, effects, speed changes, volume, fades and ducking.
- **From the original project** we reuse only the parts we can license, mainly its effect shaders and the Sonic speed-change code, which is Apache 2.0. Credit to Wang LianJie stays in the README.
- **From the current app** we keep the project format, undo history, timeline maths, tests and Compose screens, and extend them.

The old FFmpeg and x264 files are still in `library/` in this public repository. They should be deleted once the reusable parts are copied out, at the end of stage 1. Older commits will still contain them, because removing them from history means rewriting it, which needs a separate decision.

This is a reading of the licences, not legal advice.

## Stages

Every stage builds, passes its tests, and ends with an APK and a report. The report has three lists: tested on a phone, checked only in code, and not tested.

### 1. Timeline editor
- New C++ engine: several video and sound tracks, one path for preview and saving.
- Drag to trim, drag to reorder, split, duplicate, delete, zoom, and snapping to clip edges, the playhead and beats.
- Undo and redo for every change. One drag counts as one step.
- Automatic saving of the project.
- The new timeline design, with text in string resources from the start.
- Done when: a project with two video tracks and two sound tracks saves to a file whose length, pictures and sound match the preview. Automated tests cover timeline maths, snapping, undo and saved-project loading, including projects saved by today's version.

### 2. Clip tools
- Speed, volume, fades, transitions, filters and effects, all present in the saved video.
- "Animate" for position, size, opacity and volume.
- Done when: test frames from the preview and the saved file match for each effect and transition.

### 3. Text, stickers and images
- Edit directly on the video by touch while playback continues.
- Done when: playback keeps running through typing, dragging and resizing, and the saved position matches the preview.

### 4. Captions
- Type captions, or import SRT and LRC, then edit words and timing on the timeline.
- Done when: import tests pass for good files, damaged files, Urdu and Arabic text, and overlapping times.

### 5. Sound
- Volume, fades, voice-over recording, and automatic lowering of music under speech.
- Done when: measured sound levels in the saved file match the settings, and voice stays in time with the picture on a phone.

### 6. Platform presets
- 9:16, 1:1 and 16:9, with safe-area guides for TikTok, Reels and Shorts, and size and length estimates.
- Done when: saved size is within 15% of the estimate on test videos. Limits and guides are kept in one file, because the platforms change them.

### 7. Saving
- Save all or a chosen part, with time left, cancel, background saving and sharing to the chosen app.
- Done when: saving finishes with the screen off and after switching apps, and cancelling or running out of space leaves the project intact.

### 8. Guided first video
- A short guided start on the real editor, which can be skipped.
- Done when: people new to the app finish a short video in under two minutes. This needs real people. A script cannot prove it.

## Free and premium

The free app is a complete editor. Premium adds extras for heavy users.

| Free | Premium |
|---|---|
| All tracks, trim, split, reorder and undo | 4K and high-bitrate HEVC saving, where the phone supports it |
| Speed, volume, fades, ducking and voice-over | Saving several platform sizes in one go |
| Transitions, filters, effects and animate | Saved brand fonts and colours |
| Text, stickers, and captions with SRT and LRC import | Importing your own colour filters (LUT files) |
| All platform presets, up to 1080p at 60 fps | Extra effect and font packs |
| Background saving, no watermark, no ads while saving | |

Three rules protect free users:
1. Premium tools are marked before they are used. Nobody finds out at the save step.
2. A project can always be saved for free, without the premium item.
3. A free feature never becomes paid later.

Until there is a Google Play payments account, premium is a switch inside the app and nothing can be bought.

## Rules for every screen

- Controls are at least 48 dp, with one main action per screen and Undo always visible while editing.
- All text is in string resources. Every screen has right-to-left and 150% text previews.
- Plain words: "Animate", not "Keyframe"; "Save video", not "Bake & Export".
- Colour is never the only signal. Lanes and states also have a label or icon.

## Model size

Small models handle small, checkable work such as moving text into string resources, previews and simple tests. Medium models handle ordinary screens and features. The largest handle the engine, sound timing, saving and final reviews.

## Publishing on Google Play

- Apps must target Android 16 (API 36) from [31 August 2026](https://developer.android.com/google/play/requirements/target-sdk). This app already does.
- From 1 February 2027, updates must support [16 KB memory pages](https://developer.android.com/guide/practices/page-sizes?hl=en). The new engine is built for this from the start.
- The oldest supported version stays Android 7 (API 24), which covers [about 99.4% of devices](https://composables.com/android-distribution-chart.md).
- All music and effects in the app are made by `tools/make_sounds.py` and are under this repository's licence. `test.mp3`, in the old library, has no recorded licence and must not be published.

## Risks

| Risk | What we do |
|---|---|
| Phones differ in how many videos they can decode at once | Ask the phone for its limit, and use lower-resolution copies for the preview when needed |
| Preview slows down on cheap phones | Lower preview quality first. The saved video keeps full quality |
| Sound drifts away from the picture | The sound clock leads and the picture follows it, checked with a long test video |
| No Android build tools in the cloud workspace | Builds, APKs and phone tests run on the project owner's PC and phone |
| Guided start is judged only by its makers | Try it with two or three people who have never used the app |
