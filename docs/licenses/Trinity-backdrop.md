# The background in the live camera

## Finder: MediaPipe's selfie segmenter

`app/src/main/assets/people/selfie_segmenter.tflite` is Google's "MediaPipe Selfie Segmentation" model, the general one of
256 x 256 pixels (float16), under the Apache License 2.0 as its model card says
(https://storage.googleapis.com/mediapipe-assets/Model%20Card%20MediaPipe%20Selfie%20Segmentation.pdf; Tingbo Hou, Siargey
Pisarchyk, Karthik Raveendran, Google, 6 May 2021). It is unchanged from
https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite,
249 537 bytes, SHA-256 `191ac9529ae506ee0beefa6b2c945a172dab9d07d1e802a290a4e4038226658b`.

It runs in MediaPipe Tasks Vision, which the app has for faces already; see `Trinity-faces.md`, also for the parts of that
library that are left out of the manifest. No picture leaves the phone.

The model is made for one or a few people close to the camera. It is weak for people far away, dark clothes in front of
something dark, and furniture that touches the person. The app does not promise that a room stays hidden.

Not used: Robust Video Matting (GPL-3.0, which does not fit this app), and MediaPipe's model for several classes, which is
16 MB large.

## Shaders and backgrounds

The shaders in `BackdropShaders.kt` and all backgrounds in `BackdropArt.kt` are the app's own work, under the licence of this
repository. A photo that the person picks is copied into the app's own folder and stays there until another one is picked.

## Photo for tests

The astronaut of `Trinity-faces.md`, on the phone and on the computer.
