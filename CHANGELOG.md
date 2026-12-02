# Changelog

## 1.0.0-rc2

- Added manual release workflow to build official TDLib Android Java/JNI artifacts, verify matching runtime provenance and produce an installable debug APK artifact.
- Added strict TDLib runtime verification script (Java bindings, arm64 JNI library, build metadata and checksums).
- Renamed the ordinary CI job to make clear that its APK is a source compile check without the Telegram runtime.
- Updated app version to 1.0.0-rc2 / versionCode 14.

## 1.0.0-rc1
- Added persisted appearance customization: five accent palettes and global text scaling (85–125%).
- Connected appearance preferences to the root Material 3 theme and Compose density.
- Added GitHub Actions Android debug-build workflow with downloadable APK artifact.
- Hardened manifest defaults by disabling cleartext network traffic; app backup remains disabled.
- Updated app version to 1.0.0-rc1 / versionCode 13.
- This is a release candidate source milestone only; APK and device validation are pending.

## 0.9.0
- Added Android document picker, media sending, download progress, photo previews and per-type auto-download settings.

## 0.8.0
- Added archive navigation, server-side chat search and message edit/delete/forward foundations.

## 0.7.0
- Added real TDLib contacts search and private-chat opening foundation.

## 0.6.0
- Added older-message pagination, read marking, local message search and retry for failed outgoing messages.
