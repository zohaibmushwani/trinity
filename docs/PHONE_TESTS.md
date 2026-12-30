# Phone par test ki list (sab se zaroori pehle)

Purani Trinity app phone mein ho to pehle uninstall karein (is APK ka signature alag hai). Us ke purane projects uninstall se chale jayenge.

## Hath se

| # | Kya karein | Kya hona chahiye |
|---|---|---|
| 1 | App kholein, "Use ours to try" se video banayein, Save dabayein | Video Gallery mein aaye, title aur music ke sath |
| 2 | Record kholein, Looks mein koi filter chunein, 10 second record karein, Edit dabayein | Filter foran screen par lage aur screen jam na ho. Live, record hui clip aur editor teeno ka rang aik jaisa ho. **Emulator filter chunne par jam ho gaya tha, is liye yeh sab se zaroori hai** |
| 3 | Recording ke dauran filter badlein, phir koi effect lagayein | Recording na ruke, badla hua look usi waqt se clip mein ho |
| 4 | Front camera par yehi karein | Clip waisi ho jaisi screen par dikhi (sheesha jaisi) |
| 5 | Faces mein har sticker aur makeup lagayein, sar ghumayein aur jhukayein | Cheez chehre par tiki rahe, kaanpe nahi, zyada peeche na rahe |
| 6 | Beauty mein Smooth aur Brighten ko 100% karein | Jild saaf lage, aankhein, baal aur daarhi dhundli na hon |
| 7 | Background mein Blur, phir apni photo lagayein | Aap saaf katein, video ruk ruk kar na chale |
| 8 | Gaana chunein, speaker par record karein, taali bajayein. Phir taar wale aur Bluetooth headphones se | Editor mein taali aur gaana ussi jagah milein jahan record karte waqt thay |
| 9 | 3 clips record karein, darmiyan wali speed 2x, aakhri delete karein, phir dobara record karein | Gaana har baar wahin se chale jahan pichli clip khatam hui |
| 10 | Sab looks laga kar 5 minute camera chalayein | Phone zyada garam na ho, tasveer atke nahi |
| 11 | Recording ke dauran Home dabayein, ya call aane dein | Jitna record hua woh clip project mein mile |
| 12 | Record rok kar foran doosra project kholein, phir pehle mein wapas aayein | Clip pehle project mein mojood ho |
| 13 | Apni asli videos layein (portrait, landscape, HDR), split, speed curve, reverse, crop, Undo | Seedhi dikhein, rang sahi hon, Undo har cheez wapas kare |
| 14 | Urdu mein title aur captions likhein, .srt file layein | Huroof jure hue hon, waqt sahi ho |
| 15 | 1080p aur 4K mein save karein, darmiyan mein app se bahar jayein | Save background mein chalti rahe, notification aaye, preview jaisi ho |
| 16 | Camera ya mic ki ijazat na dein | Saaf baat likhi aaye, app band na ho |

Kuch ghalat lage to: phone ka model, kya dabaya, aur screen recording bhej dein.

## Project se chalne wale tests

Phone ko cable se jorein aur USB debugging on karein. **Yeh tests khatam hone par app uninstall kar dete hain, is liye pehle hath wale test kar lein.**

```
bash gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.trinity.sample.LiveCameraOnDeviceTest
```

Isi tarah aakhri naam badal kar:

- `LiveCameraOnDeviceTest`: live filter aur effects editor se milte hain, dono camera record hote hain
- `FaceOnDeviceTest`: stickers, makeup, jild
- `BackdropOnDeviceTest`: background, aur aik frame ka waqt (log mein)
- `SongOnDeviceTest`: gaana aur video ka milna
- `SaveOnDeviceTest`, `ClipReverserOnDeviceTest`: save aur reverse

`RealMediaOnDeviceTest` ko download kiye hue samples chahiye jo is zip mein nahi hain, is liye woh khud skip ho jata hai.

Computer par sab tests: `bash gradlew :app:testDebugUnitTest`
