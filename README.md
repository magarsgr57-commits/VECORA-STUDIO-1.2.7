# Vexora Studio (`com.vexora.studio`)

Professional multi-track Android video editor built with **Kotlin**, **Jetpack Compose**, **AndroidX Media3 (ExoPlayer + Transformer + Effects)**, and **Firebase**.

## Download Android APK

When pushed to GitHub, the **Build Vexora Studio APK** workflow (`.github/workflows/build-apk.yml`) automatically runs unit tests, builds the APK, and attaches it in two places:

1. **GitHub Releases** (Direct Download): Open the **Releases** tab on the repository page and download `Vexora-Studio-v1.0-android.apk`.
2. **GitHub Actions Artifacts**: Open **Actions -> Build Vexora Studio APK -> Artifacts -> `Vexora-Studio-APK`**.

## Minimum Requirements

- **Android Version**: Android 7.0+ (API 24 to API 36)
- **RAM**: 3 GB+ recommended (480p Proxy Preview built in for smooth low-RAM editing)
- **Local Build**: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
