# PealseGram — project status / handoff

Last code milestone: **1.0.0-rc2 — release automation and TDLib runtime gate**.

## Product decisions
- Kotlin + Jetpack Compose + Material 3.
- Visual baseline: supplied Telegram Android screenshot; avoid a purple redesign.
- One TDLib client owned by `PealseGramApplication`; UI observes the `TelegramClient` domain interface.
- TDLib account/session data and secrets stay app-private.
- Demo chats are preview-only and are not represented as a live Telegram connection.

## 1.0.0-rc2 changes
- Added persisted accent palette selection (Telegram blue, green, terracotta, violet, amber).
- Added global text scale from 85% to 125%, applied through Compose `LocalDensity` while preserving Android's system font scale.
- Appearance preferences persist in DataStore and apply at the root theme.
- Added GitHub Actions workflow to assemble a debug APK on push, pull request or manual dispatch and upload the APK artifact.
- Disabled cleartext traffic in the manifest; Android app backup remains disabled.
- App versionName `1.0.0-rc2`, versionCode `14`.

## Existing feature foundations
- Chat list, contacts search, private-chat opening, archive navigation and message actions (0.7–0.8).
- Media picker, sending photo/video/audio/document, file download progress, photo preview and auto-download preferences (0.9).
- TDLib integration is reflection-based and requires matching official Java bindings + JNI libraries.

## Validation / release gate
- Source archive integrity and XML/shell checks can be run locally in the workspace.
- Appearance settings and DataStore integration are source-implemented; full Compose compilation has not been run.
- No Android SDK or Gradle executable/wrapper is available in this environment; no APK has been generated.
- No actual TDLib Java/JNI bundle, Telegram login, upload/download or physical-device validation has been performed.
- GitHub Actions workflow is authored but has not run; it will produce an APK artifact only after the project is pushed to GitHub and the workflow succeeds.
- Do not call this a production 1.0.0 release until CI build, TDLib runtime integration, login/session restoration, messaging/media tests and install test pass.

## Next major work
1. Import and verify matching official TDLib Java/JNI runtime for supported ABIs.
2. Run CI/Android Studio build and fix all real compiler/linker errors.
3. Device validation: authorization, chats, contacts, message actions, media transfer, offline/reconnect, process restart.
4. Add local app lock/biometric and notification privacy implementation only after a threat-model and platform test.
5. Produce signed release APK/AAB after release gate passes.


## Release gate status

- Added `scripts/verify-tdlib-runtime.sh` to reject a release build unless generated `Client.java` / `TdApi.java`, arm64 `libtdjni.so`, provenance metadata and checksums are present.
- Added manual workflow `.github/workflows/release-apk.yml`: builds official TDLib Android artifacts from the selected upstream ref, imports matching Java/JNI outputs, verifies them, then assembles and uploads a debug APK plus SHA-256 checksum.
- The ordinary source compile workflow is explicitly labelled as a shell-only compile check and must not be mistaken for a Telegram-ready build.
- This environment still has no Android SDK, Gradle installation, generated TDLib Java bindings or native `libtdjni.so`; therefore no APK was built or device-tested here.
