# Trinity: dobara shuru karne ke liye

> **Naya haal, 2026-12-30:** kaam dobara shuru hua aur plan ke saare 8 stage code mein aa gaye. Kya bana, kya test hua aur kya baqi hai: [REPORT.md](REPORT.md). Neeche ka hissa 2026-12-27 ka purana haal hai, sirf wajah samajhne ke liye.

Tareekh: 2026-12-27. **Trinity ki coding abhi HOLD par hai.** Wajah: Claude limit kam hai aur doosre projects ki priority zyada hai. Kab shuru karna hai, ye project owner batayenge.

Ye file pehle parhein, phir [PLAN.md](PLAN.md), [design/SCREEN_CHOICES.md](design/SCREEN_CHOICES.md) aur [guidelines/GUIDELINES_LOG.md](guidelines/GUIDELINES_LOG.md). Jahan purani files is file se takrayein, wahan is file ki baat nayi hai.

## Maqsad

CapCut, InShot aur VN jaisa poora video editor: performant, achhi look, aur har user ke liye asaan. UI/UX production grade ho, ajeeb ya saada na lage.

## Chuni hui look: A, Screen glow

Dark studio jo user ki apni video ke rangon se roshan hota hai, rangeen tools, aur selected cheez safed. Ye look pasand ki ja chuki hai. Isay badalna nahi; ab zor tools aur unke asaan istemal par hai.

![Teen looks](design/screen-glow/three-looks.jpg)

![Editing screens](design/screen-glow/screens-editing.jpg)

![Home se save tak](design/screen-glow/screens-home-to-save.jpg)

Ye tasveerein app ke code se computer par banayi gayi hain, phone par nahi. In mein **More** button abhi mojood hai, jo agle kaam mein hatana hai. Sample photos: phool (danielbuechele) aur mandir (vultilion), scikit-learn ke sample images (CC BY); coffee scikit-image se.

## Agla kaam (abhi code mein nahi)

Project owner ka paighaam, 2026-12-27:

> look buhut behtar hua wo more ka button na ho bass saary menu sb menu aur bottom toolpance speed curve har tool aik standard video editor ki tarha ho new features add hoty jayengy sath sath

1. **More button khatam.** Saare tools neeche aik hi line mein, jo side par scroll ho.
2. Sub menu usi line ki jagah khule, baayein taraf back button ke saath.
3. Har tool ka panel neeche se khule, video nazar aati rahe, aur ✓ se band ho.
4. **Speed curve** (neeche CapCut study dekhein). Abhi sirf tayyar presets hain, draggable graph nahi.
5. Har tool aik standard video editor ki tarah chale. Naye features saath saath aate rahein.

## Code kahan ruka

Branch `trinity-video-editor`. `main` ko nahi chhera; naya version theek chalne tak waisa hi rahega.

- Naya Screen glow design aur asaan tools: commit `b323495`.
- Us ke baad do compile errors theek hue: `5554580` aur `225ac39`.
- **Naye design ka test nahi hua.** `trinity-stage-1-debug-3.apk` project files mein mojood hai, lekin us ke test ka koi nateeja report nahi hua. Aakhri tested APK `trinity-stage-1-debug-2.apk` hai (purani look).
- **Transitions adhoori hain.** Editor thread ne nau qism ki drawing tayyar batayi thi, lekin ye branch par push nahi hui lagti: code mein sirf model (`TransitionPreset`) hai. Dobara likhne ke liye tayyar rahein.
- Asli phone par ab tak kuch test nahi hua.

## Khule faults aur kaam

Pehle round mein mile teen faults. Editor thread ke mutabiq naye design mein inka hal shamil tha, lekin **dobara check nahi hua**:

1. Android 9 par portrait 720p save "This phone cannot save 720p" de kar ruk jata hai. Encoder height limit 1088 batata hai, jabke 720x1280 chal jata hai.
2. Android 9 par awaaz 21 se 52 ms late.
3. "From phone" se chuna gana foran add hota hai, aur "Add" dabane par doosri baar.

Baqi:

- Naye touch controls test karne hain: tap se play, swipe se filter, text ko kone se resize, Animate, slider ka aik undo.
- Glow background ke saath timeline scroll ki speed, chhoti screen (360x640) aur bara text.
- Camera, voice recording, sharing aur 1080p test nahi hue.
- `library/` (purana FFmpeg aur x264) delete karna.
- Stage 2 se 8 [PLAN.md](PLAN.md) mein hain.

## CapCut study (mukammal)

Phone par CapCut dekha gaya. Code nahi badla.

Jo pakka ho chuka hai:

- More button nahi. Saare tools aik side-scrolling line mein.
- Sub menu usi line ki jagah, back button ke saath (Edit → Speed → Curve).
- Panel neeche se khulta hai, video upar dikhti hai, ✓ se band.
- Normal speed: 0.1x se 100x slider, purani aur nayi duration, aur "Change audio pitch" switch.
- Speed curve: presets Custom, Montage, Hero, Bullet, Jump Cut. Preset par dobara tap se graph: 0.1x se 10x, beech mein 1x. Points kheench sakte hain, Add beat / Delete beat, aur duration saath badalti hai.

Doosre round ke nateeje:

- **Transitions:** do clips ke jor par chhota button, us se categories wali list khulti hai, aur "Apply to all" hai.
- **Crop** poori screen leta hai, rotate ka ruler aur ratio ke buttons ke saath.
- **Ratio** aur **Background** (Color, Image, Blur) neeche ka chhota panel hain.
- **Text:** likhne ke box ke neeche tabs: Templates, Fonts, Styles, Effects, Animations, Bubbles.
- **Adjust:** brightness, contrast, saturation. **Beats:** manual aur auto dono.
- **Animations:** In, Out aur Combo mein bati hui.

**Nahi dekha:** Draw, Text template, Record, Replace aur AI tools ke andar; Retouch (CapCut ne face pehchanne ki ijazat maangi, jo nahi di gayi). Animation ki speed aur exact sizes nahi naapi.

## FStudio aur BeatViz se sabaq

Dono private repos hain aur ye repo public hai, is liye yahan sirf aam usool hain. File paths aur measurements wali poori notes project files mein hain: `notes/lessons-from-fstudio-beatviz.md`.

- Preview aur export ke liye aik hi renderer, smooth preview clock, parallel export, har frame par koi naya allocation nahi.
- Speed curve aur keep-pitch audio ka logic dobara istemal ho sakta hai; beat detection aur lyrics timing bhi.
- Setting ka naam nahi, us ka nateeja picture mein dikhayein. Pehle tap par hi achhi cheez bane.
- FStudio ke effects, filters aur mp3 ka koi licence nazar nahi aaya, is liye Trinity mein na daalein.

## Premium features

Poori report (private link): https://claude.ai/artifact/BmGmC3wVXTqTbkbwfpbRtT

- Zyada tar features phone par ban sakti hain, server ke kharche ke baghair: effects, filters, transitions, 4K/HEVC, buniyadi captions (whisper.cpp), background removal (MediaPipe), tracking, noise reduction, beat sync, speed curve.
- Server sirf behtar AI captions, AI video ya image, aur online templates ke liye.
- Tarteeb ka mashwara: pehle engine, effects aur 4K export; phir captions aur background removal; aakhir mein server wali cheezein.
- RobustVideoMatting (GPL-3.0) istemal na karein. ML Kit subject segmentation abhi beta hai aur sirf tasveeron par chalta hai.
- Free aur premium ki manzoor taqseem [PLAN.md](PLAN.md) mein hai.

## Kaam ke usool

- Aik hi branch; wlanjie ke upstream par kabhi push nahi. LICENSE aur author credit barqarar.
- Har stage ke aakhir mein APK, aur report: phone par test, sirf code mein check, aur bilkul test nahi.
- Project owner ki har hidayat GUIDELINES_LOG mein likhein.
- Tokens bachane ke liye chhota Sonnet model, quality kam kiye baghair. Bohat aasan dohraye jane wale kaam Haiku, mushkil kaam zarurat ho to bara model.
- Build cloud environment (AndroidProjects) mein hota hai. SDK 36, NDK 28.2.13676358, CMake 3.22.1. Gradle se pehle `LC_ALL=C.UTF-8`. Purane projects bachane ke liye wahi debug keystore istemal karein jo project files mein `stage-1/` mein hai.
