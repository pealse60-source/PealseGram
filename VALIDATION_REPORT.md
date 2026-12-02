# Validation report — 1.0.0-rc2

## Passed locally
- ZIP extraction and project structure inspection.
- AndroidManifest.xml parses as valid XML.
- `bash -n` passes for `scripts/build-tdlib-android.sh`, `scripts/import-tdlib-android.sh`, and `scripts/verify-tdlib-runtime.sh`.
- The strict TDLib verifier correctly refuses the current workspace because official generated Java bindings and `arm64-v8a/libtdjni.so` are absent.

## Not performed
- Full Gradle / Android compile: no Gradle executable or Android SDK is installed in this environment.
- Official TDLib native build: not performed; it requires Android SDK/NDK, CMake, OpenSSL and a substantial native toolchain.
- APK creation, installation, Telegram login, server operations and device testing: not performed.

## Release path
Run the manual GitHub Actions workflow `PealseGram release APK` with an official TDLib ref. It builds and imports the matching Java/JNI runtime, runs the runtime verifier, then builds and uploads `app-debug.apk` with a SHA-256 checksum. A successful CI artifact is still a debug-signed APK; production signing and real-device validation remain release gates.
