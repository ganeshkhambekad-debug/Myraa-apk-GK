# Myraa APK (GK)

Jarvis/Myraa app ka Android wrapper — ek WebView jo `app/src/main/assets/index.html` ko load karta hai.

## Structure

- `app/src/main/assets/index.html` — app ka HTML code (Jarvis 2, Myraa)
- `app/src/main/java/com/myraa/gk/MainActivity.java` — WebView activity (JS, DOM storage, mic permission)
- `app/src/main/AndroidManifest.xml` — permissions (INTERNET, RECORD_AUDIO)
- `.github/workflows/build-apk.yml` — GitHub Actions se APK build

## APK build

Har push par `main` branch me APK apne aap banta hai:

- **Releases** page par: `apk-v<N>` tag wala release, usme `Myraa-GK.apk`
- **Actions** run me artifact: `Myraa-GK-apk`

Manual build: Actions tab → **Build APK** → Run workflow.

## App badalna

`app/src/main/assets/index.html` ko badlo, commit + push karo — naya APK ban jayega.
