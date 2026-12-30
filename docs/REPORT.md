# Trinity: kya bana, kya test hua (2026-12-30)

Base: branch `trinity-video-editor`, commit `1f48c16`. Plan ([PLAN.md](PLAN.md)) ke saare 8 stage ab code mein hain.

## Kya bana

| Stage | Ab app mein |
|---|---|
| 1. Timeline | Kai video, text aur sound lines. Kheench kar trim, tarteeb badalna, snap, zoom, + button jo har cheez add karta hai, awaaz band karne ka button line par, full screen, landscape aur tablet. Jo tool abhi kaam nahi kar sakta woh madham hota hai aur dabane par wajah batata hai. |
| 2. Clip tools | Crop, turn, mirror, picture par ungli se move, zoom aur ghumana. Speed 0.1x se 100x, tayyar curves aur khud banane wali curve, reverse, awaaz asli rakhne ka switch. In/Out/Always movements aur apni movements (Animate). Transitions aur effects dobara banaye gaye. Har clip ka apna filter aur colour, apni .cube file. |
| 3. Text, stickers | Likhte hi video par nazar aata hai. 13 title fonts (Urdu Nastaliq, Lateef aur Lalezar samet), apna font, styles, rang, edge, glow, background, apna style save. Shape stickers ka rang. |
| 4. Captions | List mein likhna, gana ya awaaz ke sath tap kar ke timing, bol kar likhna, SRT/LRC lana aur bhejna, looks, bola jane wala lafz roshan. |
| 5. Sound | Apna banaya music aur sound effects, phone ke gaane, video se awaaz, voice recording (3-2-1 ke sath), awaaz ki line, fades, har qism ki awaaz ka alag volume, bolte waqt music kam. |
| 6. Platforms | TikTok, Reels, Shorts, YouTube, WhatsApp aur Gallery, safe area guides, size aur length ka andaza. |
| 7. Saving | Poori video ya chuna hua hissa, cover, baqi waqt, background mein save, notification, app mein seedha share. |
| Live camera (naya) | Editor wale asli filters aur effects live: jo dikhe wohi record hota hai aur wohi editor mein aata hai. 10 chehre ke stickers, 6 makeup looks, smooth skin, brighten. Background blur, rang, tasveer ya apni photo. Gaane ke sath recording. Recording ke dauran bhi look badal sakta hai. Swipe se filter, pinch se zoom, daba kar rakhne se asli picture. |
| 8. Pehli video | 5 chhote qadam asli editor par, Skip ke sath, aur mashq ke liye tasveerein. |

Premium abhi app ke andar aik switch hai, jaisa plan mein likha hai. Asli khareedari nahi hai.

## 1. Emulator par test hua (Android 14)

Emulator bohat slow tha (record karte waqt 1 se 5 second mein aik tasveer), is liye neeche sirf woh likha hai jo waqai chala.

**Aakhri code par:**

- App khuli, pehle se bana project mehfooz tha, camera screen aur Looks ki tray khuli.
- App se filter laga kar record kiya: file mein filter mojood tha aur clip apne project mein aa gayi.
- Back camera se record karte waqt effect hataya: aik hi clip mein pehle effect wali aur phir saada tasveer thi, seedhi aur bina ruke. Test ne pehle isay fail kaha kyun ke woh jaldi khatam ho raha tha. Test badal diya gaya, clip khud dekh kar check ki gayi.

**Camera ke baad ke hisse judne se pehle ke code par:**

- Live tasveer har filter position (4 rukh, seedhi aur mirror) aur har effect mein editor jaisi (farq 255 mein se 4 se kam).
- App chhorne par recording bachi, aur lambai poori hone par khud ruki. Chehra dhoondne wala hissa asli tasveer par aankhon ki jagah sahi batata hai.
- Gaane ki raftaar har recording speed par editor jaisi.
- Reverse ke 6 aur save ke 6 tests: size andaze ka 98-99%, awaaz waqt par, tasveer preview jaisi.
- Aam user ki tarah pehli video: namoone ki tasveerein, trim, title, music, aur background mein save. Saved video khol kar dekhi.

**Emulator par poora nahi hua, is liye pass na samjhein:**

- Filter chunne ke baad emulator ki screen har dafa jam gayi (3 mein se 3). Recording chalti rahi aur file sahi thi, lekin **screen par filter lagta hua nahi dekha gaya**, aur wajah pakki maloom nahi. Phone par sab se pehle yehi dekhein.
- Stickers, makeup aur background ke device tests: aik chehra dhoondne mein 20 second se zyada lage, test poore nahi hue.
- Gaane aur video ka milna, aur front camera ki recording.
- Asli files wale 43 tests (`RealMediaOnDeviceTest`).
- Save aur reverse ke tests camera aur HDR ke badlao ke baad dobara nahi chale.

## 2. Sirf computer par test hua

- 674 automatic tests pass: timeline ka hisaab, Undo, purane projects, captions ki files, speed, save ka hisaab, aur har screen ki tasveer (chhoti screen, 150% text, right-to-left).
- C++ engine ke tests: sound mixer aur picture banane wala hissa.
- Teen alag reviews ne 34 nuqs nikale. Sab theek kiye gaye.
- Khuli ijazat wali asli videos par chehre ke effects (sar hilna, do log, kam roshni) aur background. Beat dhoondna aik asli gaane par: librosa ke 99% ke barabar. Urdu aur Arabic captions 15 fonts mein.

## 3. Abhi test nahi hua, asli phone chahiye

- Koi bhi cheez asli phone par nahi chali: speed, garmi, touch ka ehsaas.
- Awaaz kaan se nahi suni gayi: music, effects, voice recording, reverse awaaz.
- Live camera ki speed, garmi, aur sasta phone background ke sath chal pata hai ya nahi.
- Gaane aur video ka speaker, taar wale aur Bluetooth headphones par milna. Bluetooth sab se zyada shak wala hai.
- Chehre ke effects: alag rang ki jild, daarhi, chashma, tez hilta sar. Bohat door ka chehra aur poora side pose kamzor hai. Chehre ke aage haath aaye to sticker haath ke upar banta hai.
- Background: andhere mein kaale baal ya kapre kamzor hain. Isay privacy ka zariya na samjhein.
- HDR videos ke rang, 8K, 4K60, HEIC, AC3.
- Bol kar captions, 4K aur HEVC save, TikTok ya Instagram mein share.
- Screen band kar ke lambi video save karna, aur phone ki jagah khatam hona.
- Android 9 ke do purane faults (720p portrait save, awaaz ka late hona) code mein theek kiye gaye, lekin Android 9 par dobara nahi chale.
- Pehli video 2 minute mein banti hai ya nahi: ye naye logon ke sath hi pata chalega.

## Malik ke faisle

- `library/`, `extra/`, `legacy/` aur `shell/` purana code hai aur app inhein istemal nahi karti. Plan mein `library/` delete karna likha hai. Is baar kuch delete nahi kiya, takay merge asaan rahe.
- `app/src/main/assets/effect` (13 MB) purane effects ki tasveerein hain aur ab istemal nahi hotin. Hatane se APK 13 MB chhoti hogi.
- `app/src/main/assets/filter` ke colour tables purani app se hain. Un ka alag licence likha hua nahi mila. Play Store se pehle check karein.
- Purani `douyin_quanjiwu.mp3` app se nikal di gayi, kyun ke us ka licence nahi tha. Git ki history mein abhi mojood hai.
