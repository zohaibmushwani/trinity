# Screen designs and choices

Every design was drawn at 360 × 640 dp, a small phone. The comparison asks what a first-time user sees first, how many choices they face, and whether they can get back from a mistake. These are design judgements. No one outside the project has tried them yet.

"Today" is the current app, redrawn from its code, so small details may differ.

## Shared look

![Three looks](looks.jpg)

The first version had a light background, and the user found it not rich enough. Three richer looks were drawn, and the user chose **A, Screen glow**: a dark studio lit by the colours of the user's own video, one bright colour per tool, and white for whatever is selected. Lane colours are still blue for video, pink for text and amber for sound, each with an icon.

The layouts below were drawn before this choice, so their colours are out of date. The choices of layout still hold.

## How the tools are used

| Action | What the user does | Why |
|---|---|---|
| Change a clip | Opens a tool; it works on the clip on screen | Nobody has to learn to select first |
| Set an amount | Drags one large slider; round buttons choose what it changes | Rows of small sliders are hard to hit on a phone |
| Try filters | Swipes across the video, or taps a picture of their own frame | The result is seen, not guessed from a name |
| Place text | Drags it on the video; one corner makes it larger and turns it | Two-finger gestures are hard to find and hard to do |
| Animate | Stops at a moment and moves the picture; the point is kept | No separate "add point" step to forget |
| Play or pause | Taps the video | The largest target on the screen |
| Undo | One tap, always beside the play button | Trying things out must be safe |
| Find a tool | Scrolls one bottom row; a tool with choices opens them in the same place | The way other editors work, so it is already known |
| Change speed over time | Drags points on a graph, or taps a ready shape | The shape shows where the clip is fast and slow |
| Join two clips | Taps the button on the cut and picks a moving picture of their own clips | The result is seen before it is chosen |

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

Photos in the three looks: flower by danielbuechele, temple by vultilion, both from scikit-learn's sample images (CC BY); coffee from scikit-image. They are not part of the app.
