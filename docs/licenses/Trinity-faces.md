# Faces in the live camera

## Finder: MediaPipe Tasks Vision 0.10.29

`com.google.mediapipe:tasks-vision` and `tasks-core`, Copyright The MediaPipe Authors, Apache License 2.0
(https://github.com/google-ai-edge/mediapipe/blob/master/LICENSE). The model
`app/src/main/assets/faces/face_landmarker.task` is MediaPipe's face landmarker (float16, version 1), also under the
Apache License 2.0, unchanged from
https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task,
SHA-256 `64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff`.

`calmFace` in `FaceMap.kt` holds 169 points of MediaPipe's canonical face model (Apache License 2.0).

Faces are found on the phone. No picture and no point leaves it. The library brings Google's `datatransport`, which would
report how the library is used. Trinity takes the internet permission and the parts that send out of the manifest, so the
reports are dropped. Whoever gives the app the internet permission later should leave those parts out.

Why this one: ML Kit's face detection also works offline, but it is under Google's own ML Kit terms, sends usage
reports as well, and gives no depth for its points. MediaPipe gives 478 points with depth, from which the turn of the head
and the edges of eyes and lips come. 0.10.29 is the smallest version found that has 64-bit x86, runs from Android 7 (API 24)
and is laid out for 16 KB pages; from 1.3.0 on it needs Android 9.

## Drawings

All face effects are drawn by the app's own code in `FaceArt.kt`, and are under the licence of this repository.

## Photo for tests

`app/src/androidTest/assets/faces/astronaut.png` is a portrait of the astronaut Eileen Collins from NASA's Great Images
database, in the public domain ("No known copyright restrictions, released into the public domain"), as it comes with
scikit-image 0.24 (https://github.com/scikit-image/scikit-image/blob/v0.24.0/skimage/data/astronaut.png). It is used by tests
only and is not part of the app. `app/src/test/resources/faces/astronaut.txt` holds the points found in it.
