# Music and sound effects in `app/src/main/assets/sounds`

Every one of these sounds was made for Trinity. `tools/make_sounds.py` works them out from sine waves
and random numbers. No recording, sample, loop or other person's melody is in them.

They are under the licence of this repository, the Apache License 2.0 (see `LICENSE`), and may be used
in videos made with Trinity, also for money, without asking and without naming anyone.

To make them again: `python3 tools/make_sounds.py`. To measure them: `python3 tools/make_sounds.py --check`.
Both need numpy, and ffmpeg with libvorbis.
