# Guidelines log

Instructions from the project owner, newest last. The original wording is kept.

## 2026-12-27, full brief

> Trinity: turn this into a complete, working video editor for TikTok, Instagram and YouTube, with the features people expect from CapCut, InShot and VN, and a UI that a first-time user finds easier.
>
> START FROM
> - Repo zohaibmushwani/trinity, an Apache 2.0 project by wlanjie (Wang LianJie). Keep the LICENSE, the copyright lines and a credit to the original author in the README.
> - Read README.md, app/src/main/java/com/trinity/sample/ and library/src/main/cpp/ first. Note what the existing code actually does (MediaCodec/MediaMuxer export, x264/ffmpeg native encoders) before changing it.
>
> CLEAN UP FIRST (stage 0, its own commit)
> - Remove from git: app/build/, the other build outputs, trinity.apk, the xcuserdata files, memory.png and screen_shot.gif if not needed. Add them to .gitignore.
> - Check secret.gradle and local.properties: no real credentials may stay in the repo. Load secrets from a local, ignored file.
> - Keep the app building after the clean-up.
>
> BEFORE CODING
> - Research CapCut, InShot, VN and Canva: what people use most, and what they complain about (menus too deep, tiny controls, slow export).
> - For each main screen (home, timeline, text, audio, export) write 2-3 designs, compare them for a first-time user on a small phone, and pick the simplest one. Record the choice and reason in docs/.
> - Show me the plan and mockups, and wait for my OK before stage 2.
>
> STAGES (each builds, passes its tests, and ends with an APK)
> 1. Timeline editor: multiple video and audio tracks, drag to trim, split, duplicate, delete, reorder, zoom, snapping to clip edges and beats, and undo/redo for every change.
> 2. Clip tools: speed, volume and fades, transitions, filters and effects, and keyframes for position, scale, opacity and volume (labelled "animate" in the UI).
> 3. Text, stickers and images on the video: direct touch, live editing, and playback that does not stop while they are edited.
> 4. Captions: type or import SRT/LRC and edit them on the timeline.
> 5. Audio: volume, fades, ducking under voice-over, and voice-over recording.
> 6. Platform presets: 9:16, 1:1, 16:9 with safe-area guides for TikTok, Reels and Shorts; export presets with size and length estimates.
> 7. Export: a chosen region only, progress with time left, cancel, keep the project, run in the background, and share to the chosen app.
> 8. First-run guided start that makes a short video in under two minutes.
>
> RULES
> - Keep the native rendering and encoding in C++ where it is heavy.
> - All text in string resources with right-to-left and large-text previews.
> - Every control at least 48 dp, one main action per screen, Undo always visible.
> - Test on a device before saying a feature works. In each report, list what was tested on a phone, what only in code, and what not at all.
> - Work on one new branch. Don't push to wlanjie's upstream.
> - Record each instruction from me in docs/guidelines/GUIDELINES_LOG.md.
>
> use small model for small work and big and low medium according to work. Visual test and ux user ease aesthetic usability both balanced.
>
> some advance features can be blocked for premium user but the tool will be production ready and usefull for common user.

How it is applied: the plan is shown before stage 1, which is earlier than the brief requires, because the engine choice in stage 1 is the hardest thing to change later. All work goes to the branch `trinity-video-editor`.

## 2026-12-27, the GitHub version changed

> claoud version on github is updated by google ai stdui

How it is applied: the plan starts from commit `c224e2f`, the version made with Google AI Studio.

## 2026-12-27, which app to work on

> you are now only working on this modern editor.

How it is applied: only the Compose editor is developed. The old sample app is kept in `legacy/`, outside the build.

## 2026-12-27, the plan is approved

> Approve and start stage 1

(Chosen on the question "Approve the plan and screen designs so stage 1 can start?")

How it is applied: stage 1 is built from `docs/PLAN.md` and the approved designs.

## 2026-12-27, looks

> look wired and plain na ho blkul perfect production grade UI/UX ho.

How it is applied: no screen may look odd or plain. Every screen was redrawn with one set of parts (`ui/components/StudioKit.kt`): the three lane colours, one slider, one large button and choices that show their result on the user's own video. Every later stage uses the same parts, and its screens are checked in pictures on a small phone, with large text and right to left.

## 2026-12-27, a richer design

> ui sahi hai leken mai mai expect kar raha tha functionality k sath dunya ki behtareen app banegi jis mai user ko asaani ho look aisy attractive hogi kisi b type ki user usko easily smajhy clean nice look ho koyi wired plainness na ho us mai aap ne jo screens dekeyi hai production k laiaq nahi richness nahi design mai.. interaction blkul easy ho jaisy aapko samjh aati hai har aik interaction look ko re-imagine kar k choose the best and usable one..use sonnet for small routine tasks and opus for hard and haiku for easy repeated tasks.

How it is applied: the look and every interaction are designed again, richer and still clear to any user. Several directions are drawn, and the best and most usable is chosen and built. Small routine work goes to Sonnet, hard work to Opus and easy repeated work to Haiku.

## 2026-12-27, the look is chosen

> A: Screen glow

(Chosen on the question "Choose the look for the whole app (pictures in the next message)")

How it is applied: every screen is a dark studio lit by the colours of the user's own video, with a bright colour for each tool. The parts are in `ui/components/StudioKit.kt` and `GlowBackdrop.kt`.

## 2026-12-27, new tools and easy interaction

> jo ui aap ne dii thi behtareen thi leken ham ne ne tools aur usky sath interaction asaan banana hai.

How it is applied: the look stays. The work goes into tools and how they are used: a tool works on the clip on screen without selecting it first, shows one large slider at a time, and is moved, resized and turned on the video itself. New tools follow, starting with transitions between clips. The reasons are in `docs/design/SCREEN_CHOICES.md`.

## 2026-12-27, tools like a standard editor, then hold

> look buhut behtar hua wo more ka button na ho bass saary menu sb menu aur bottom toolpance speed curve har tool aik standard video editor ki tarha ho new features add hoty jayengy sath sath

How it is applied: not yet in code. Coding was put on hold in the same message, until the owner says to start again. The list is in `docs/RESTART.md`.

## 2026-12-27, study CapCut, FStudio and BeatViz

The owner asked for CapCut to be studied on the phone, for lessons to be taken from their FStudio and BeatViz apps ("acha app banana hai performant banana hai aur features b capcut ki tarah achi look behtareen easy to use ho"), and to learn how premium features are built. The smaller Sonnet model is preferred, to save tokens without losing quality.

How it is applied: study only. Results are summarised in `docs/RESTART.md`.

## 2026-12-27, keep the plan in the cloud

> plan aur screenshots cloud par rakhy taky batky na kabi aur start ho jaye

How it is applied: `docs/RESTART.md` and the screenshots in `docs/design/screen-glow/`.

## 2026-12-27, a standard editor's tools

> look buhut behtar hua wo more ka button na ho bass saary menu sb menu aur bottom toolpance speed curve har tool aik standard video editor ki tarha ho new features add hoty jayengy sath sath...abi claude ki limit kam hai mai apko batawonga kab start karna hai again dosry projects chal rahi hai uski priority zyada hai

How it is applied: there is no More button. Every tool is in one bottom row that scrolls sideways, and sub menus open in the same place with a back button. Speed has Normal and Curve, and the curve has points that can be dragged.

## 2026-12-27, a smaller model

> chota model sonnect use kara kar mere tokens save kari leken kaam acha karna hai

## 2026-12-27, premium features

> jo premium chezain hai wo tu sekhni he sekhni hai k wo kaisy bana karti hai barri companies kaisy ye app bana laity hai i just want a perfect trinity world class app.

## 2026-12-27, start again

> new updates start kar dai

## 2026-12-27, feedback on the debug-5 APK

> Ui bas teek he hai itna koyi khas nahi, leken mai mai expect kar raha tha functionality k sath dunya ki behtareen app banegi jis mai user ko asaani ho look aisy attractive hogi kisi b type ki user usko easily smajhy clean nice look ho koyi wired plainness na ho us mai aap ne jo screens dekeyi hai production k laiaq nahi richness nahi design mai.. interaction blkul easy ho jaisy aapko samjh aati hai har aik interaction look ko re-imagine kar k choose the best and usable one..use sonnet for small routine tasks and opus for hard and haiku for easy repeated tasks. jo audio editing ka kam hua hai hai us mai further customization aur ease laa sakty hai kuch effects full screen nahi ya sahi nahi lagti usko correct karday app ko dunya ki behtareen app banana hai asaani aur look and feel aisa lagy h dunya ki behtreen team ne kam kya hai es par.

## 2026-12-30, finish it

> trinity k repo mai plan hai already k ham usko update karny waaly thy capcut level app banany k khatir.

> OK wo start kardo mujhe zip chahye hoga at the end perfectly wo mai merge kar k push karunga

> jistrah melody ko kya hai usi trah trinity ko kam k hisab se model parallel mai

How it is applied: all stages of the plan were built side by side, each by a model that fits the work, and then joined. The owner's private apps were used for ideas only: no code, effects, filters or music of theirs is in this repository. Delivered as a zip; the owner merges and pushes.

## 2026-12-30, the live camera

> live camera waaly effects sahi apply nahi hoti us module ko update kya hoga aap ne wo zarori hai...jistrah hua ja sakty hai jaisy kisi dunya ki behtareen team kar kar rahi ho..

> usko update karny par kya new development laa sakty hai wo b karni hai

> aap download kare testing k leye samples jis jis feature ka test zarori ho

How it is applied: the camera draws through the editor's own engine, so the live picture, the recording and the editor are the same. New: face stickers, makeup, skin, background, recording to a song, all on the phone without a server. Tested with openly licensed videos, which are not in this repository.
