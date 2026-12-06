# All Media (Android)

All Media ka native Android downloader ab bundled Stitch screens ko WebView me chalata hai.
Welcome, Home, Downloads, Queue, Settings, About aur secondary screens `app/src/main/assets/screens/`
me hain; inke relative links local assets par hi rehte hain. First launch par Welcome dikhta hai,
aur uske baad app seedha Home kholta hai. Home, download history aur queue native yt-dlp engine
se connected hain.

Android app ka APK GitHub Actions se banane ke liye:

1. Is repository ko GitHub par push karo.
2. Repository ke **Actions** tab me **Build APK** workflow run hone do.
3. Successful run kholkar `all-media-debug-apk` artifact download aur unzip karo.
4. `app-debug.apk` ko Android device par install karo. Zaroorat padne par
   **Install unknown apps** permission enable karo.

Manual build ke liye Android Studio me project folder open karke Gradle sync karo,
phir `:app:assembleDebug` run karo. Is project ke liye JDK 17 aur Android SDK 34 chahiye.

## Firebase controls

Firebase Android app ka package name `com.videosave.app` hai. `google-services.json`
`app/google-services.json` me rakha gaya hai; Google Services aur Crashlytics Gradle plugins
build ke waqt apply hote hain.

- **Maintenance mode:** Firebase Remote Config me `maintenance_mode1` (Boolean) aur
  `maintenance_message` (String) parameters banao. `maintenance_mode1=true` publish karne par
  app real-time full-screen maintenance screen dikhati hai; false karne par normal app use aur
  waiting downloads resume hote hain. Firebase Remote Config ka real-time update listener enabled hai.
- **Push announcements:** Firebase Cloud Messaging me `all_users` topic ko target karke
  notification bhejo. App launch par topic subscribe karti hai; Android 13+ par notification
  permission maangi jayegi.
- **In-app messages:** Firebase In-App Messaging me campaign banao aur Analytics events
  (`media_link_analyzed`, `download_completed`) ko targeting/triggers ke liye use karo.
- **Analytics and crash reports:** Analytics me link analysis/download completion events record
  hote hain (video URLs record nahi hote); Crashlytics SDK automatic crash reports bhejta hai.
- **Storage Manager:** Downloads/VideoSaver ke video/audio sizes, temporary cache aur device
  free space actual storage se read hote hain. Clear Temporary Cache sirf app cache aur temporary
  download files delete karta hai; saved media safe rehti hai, aur active download ke waqt cleanup
  blocked hota hai.

## Notes
- App ka naam **All Media** hai.
- Pehli baar app kholne par Ayush Welcome screen dikhegi; **Start App** dabane ke baad woh dobara nahi dikhegi.
- Pehli baar app khulne par engine setup / update hota hai.
- DRM wali sites aur private videos nahi chalengi.
- Download chalte waqt app ko background me mat chhodo (abhi foreground service nahi hai).
- Export me `components/` directory nahi thi; Tailwind config har HTML me inline tha. Ek shared copy
  `app/src/main/assets/tailwind.config.js` me rakhi gayi hai. Web fonts aur Tailwind CDN styling ke
  liye internet connection chahiye.
