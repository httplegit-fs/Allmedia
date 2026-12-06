# All Media (Android)

Android app ka APK GitHub Actions se banane ke liye:

1. Is repository ko GitHub par push karo.
2. Repository ke **Actions** tab me **Build APK** workflow run hone do.
3. Successful run kholkar `all-media-debug-apk` artifact download aur unzip karo.
4. `app-debug.apk` ko Android device par install karo. Zaroorat padne par
   **Install unknown apps** permission enable karo.

Manual build ke liye Android Studio me project folder open karke Gradle sync karo,
phir `:app:assembleDebug` run karo. Is project ke liye JDK 17 aur Android SDK 34 chahiye.

## Notes
- App ka naam **All Media** hai.
- Pehli baar app kholne par Ayush welcome dialog dikhega; **Start App** dabane ke baad woh dobara nahi dikhega.
- Pehli baar app khulne par engine setup / update hota hai.
- DRM wali sites aur private videos nahi chalengi.
- Download chalte waqt app ko background me mat chhodo (abhi foreground service nahi hai).
