# Screen designs and choices

Every design was drawn at 360 × 640 dp, a small phone. The comparison asks what a first-time user sees first, how many choices they face, and whether they can get back from a mistake. These are design judgements. No one outside the project has tried them yet.

"Today" is the current app, redrawn from its code, so small details may differ.

## Shared look

Light background, large plain labels, and three lane colours used everywhere: blue for video, plum for text, amber for sound. Each lane also has an icon and a name. The video is the most colourful thing on the screen.

## Home

| A. One big start (**chosen**) | B. Choose a platform first | C. Today |
|---|---|---|
| ![](mockups/Main.png) | ![](mockups/HomeB.png) | ![](mockups/HomeC.png) |

**A** has one obvious action, and recent projects sit below it. B asks for a decision before the user has picked a clip. C offers several ways to start and uses terms such as "LUT". The shape can be changed later in A, so nothing is lost.

## Timeline

| A. Three named lanes (**chosen**) | A, with a clip selected | B. Storyboard cards | C. Today |
|---|---|---|---|
| ![](mockups/TimelineA.png) | ![](mockups/TimelineA2.png) | ![](mockups/TimelineB.png) | ![](mockups/TimelineC.png) |

**A** shows what is on screen and what is heard at the same moment. Tapping a clip swaps the bottom row for that clip's tools and shows large trim handles. B is the easiest to understand, but cannot show when text or music starts. C puts up to three rows of controls above nine scrolling tools. Extra tracks in A open inside their lane, so beginners see only three.

## Text

| A. Edit on the video (**chosen**) | B. Separate text screen |
|---|---|
| ![](mockups/TextA.png) | ![](mockups/TextB.png) |

**A** keeps the video playing, so the result is always visible, and this is what stage 3 asks for. B gives more room to type but hides the video. The corner handles in the drawing are 32 dp circles. The built version gives them a 48 dp touch area.

### Captions

![](mockups/Captions.png)

A readable list where tapping a line jumps to that moment. Timing is also edited on the timeline.

## Sound

| A. One mixer (**chosen**) | B. Edit each sound |
|---|---|
| ![](mockups/AudioA.png) | ![](mockups/AudioB.png) |

**A** answers the usual question, "is the music too loud?", in one place, and turns ducking into one plain switch. B is better for precise fades, so its fade handles are used on the timeline when a sound is selected.

## Save

| A. Where is it going? (**chosen**) | A, while saving | B. Today |
|---|---|---|
| ![](mockups/ExportA.png) | ![](mockups/ExportA2.png) | ![](mockups/ExportB.png) |

**A** asks something everyone can answer and sets the technical options from it. Quality stays one tap away. B starts with resolution, frame rate and bitrate. While saving, the screen says how long is left and that it is safe to leave.

## Other languages and larger text

| Arabic, right to left | Text at 150% |
|---|---|
| ![](mockups/Rtl.png) | ![](mockups/Large.png) |

With larger text, the bottom row shows fewer tools and the rest move under "More". The Arabic wording is a placeholder and needs a native speaker's check.
