# Video Saver (Android)

Ek link paste karo (ya YouTube / Instagram / kisi bhi app se **Share → Video Saver**),
quality chuno, video seedha phone ke `Downloads/VideoSaver` me save.
Andar yt-dlp + ffmpeg bundled hai -> 1000+ sites.

## APK banane ka tarika (sirf phone se, GitHub Actions)

1. github.com par free account banao, ek naya **private** repo banao (jaise `VideoSaver`).
2. Termux me:

```bash
pkg install -y git unzip
cd ~
cp ~/storage/downloads/VideoSaver-Android.zip .
unzip VideoSaver-Android.zip
cd VideoSaver
git init -b main
git add .
git commit -m "Video Saver app"
git remote add origin https://github.com/<USERNAME>/VideoSaver.git
git push -u origin main
```
   (Push ke time password ki jagah GitHub **Personal Access Token** daalna:
   GitHub -> Settings -> Developer settings -> Tokens (classic) -> `repo` permission.)

3. Repo me **Actions** tab kholo -> "Build APK" chalega (5-10 min).
4. Complete hone par run kholo -> neeche **Artifacts -> VideoSaver-apk** download karo,
   zip kholo, `app-debug.apk` install karo ("Install unknown apps" allow karna padega).

## Android Studio (PC) se
Folder open karo, Gradle sync, Run. (Gradle 8.7 + JDK 17 chahiye.)

## Notes
- Pehli baar app khulne par engine setup / update hota hai (kuch seconds).
- YouTube kabhi kabhi badalta hai: app ke neeche "Update download engine" dabao.
- DRM wali sites (Netflix, Prime, Hotstar) aur private videos nahi chalengi.
- Download chalte waqt app ko background me mat chhodo (abhi foreground service nahi hai).
