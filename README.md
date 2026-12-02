# PealseGram

Android Telegram-client project based on Kotlin, Jetpack Compose, MVVM and the official TDLib runtime.

## Current milestone
**1.0.0-rc2 — release automation and TDLib runtime gate.** Includes persisted accent color selection, global Compose font scaling, chat/archive/contact flows, message actions, media/file foundations, and a manual CI workflow that builds official TDLib Java/JNI artifacts before producing an installable debug APK.

> This is a source-code release candidate, not a verified production release. No APK is included. The Android SDK/Gradle toolchain and a real Telegram account/device were unavailable for this build session. Do not treat 1.0.0 as production-ready until CI and device validation pass.

## Build
- Open the project root in Android Studio (AGP 8.7.3, Kotlin 2.0.21, JDK 17; Android SDK 35).
- Or run `gradle :app:assembleDebug` with Gradle 8.9 and Android SDK 35.
- A GitHub Actions workflow at `.github/workflows/android-build.yml` builds a debug APK and publishes it as a workflow artifact after the project is pushed to GitHub.
- For live Telegram operations, import matching official TDLib Java bindings and `libtdjni.so` for the target ABIs using `TDLIB_SETUP.md`.

## Start here
- `PROJECT_STATUS.md` — handoff and remaining roadmap.
- `TDLIB_SETUP.md` — instructions for obtaining/building/importing TDLib runtime.
- `VALIDATION_REPORT.md` — exact checks and limitations for this milestone.
