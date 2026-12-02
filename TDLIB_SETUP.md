# TDLib runtime setup for PealseGram 0.7.0

## Current integration status

`TdLibClientAdapter` is now implemented against the official `org.drinkless.tdlib.Client` / `org.drinkless.tdlib.TdApi` Java API. The project intentionally loads these generated classes at runtime through reflection. This keeps the app source buildable before the generated bindings are added, but does **not** replace the Java bindings or native runtime.

The repository does not include third-party/prebuilt TDLib binaries. The project now includes scripts to build and import official artifacts from a single TDLib checkout. The official TDLib Android example describes the supported build process and output locations: https://github.com/tdlib/td/tree/master/example/android

### Automated official build (recommended)

Run from the PealseGram project root in Bash on Linux, macOS, or WSL:

```bash
./scripts/build-tdlib-android.sh
```

The helper clones the official repository, runs the upstream environment check, SDK fetch, OpenSSL build and TDLib Android build scripts, then imports the Java API and native libraries from the same checkout. It writes the exact TDLib Git commit to `app/tdlib-runtime/BUILD_INFO.txt`. See `scripts/README.md` for branch/tag selection and the import-only workflow.

This is a native C++ build and can take substantial time and memory. The upstream example expects common build tools, a C++ compiler, JDK, PHP, Perl and `gperf`; it documents Android SDK / NDK and CMake requirements. On Windows, use a Bash environment such as WSL. This project has not executed the build script here.

## Required files

The app resolves TDLib classes by their official fully qualified names at runtime. The included `app/proguard-rules.pro` keeps those generated bindings intact if release shrinking is enabled. Keep the Java API and native libraries from exactly the same TDLib revision.

The runtime expects:

- Java classes `org.drinkless.tdlib.Client` and `org.drinkless.tdlib.TdApi`.
- Matching native library `libtdjni.so` for every ABI you package.
- Any additional shared `.so` dependencies produced by the same build (for example the shared C++ runtime, if your build uses it).

Supported integration layouts:

### Option A — generated Java source

Copy the generated `org/drinkless/tdlib` Java source directory into:

`app/src/main/java/org/drinkless/tdlib/`

Android Gradle will compile the generated sources with the app.

### Option B — generated JAR

Compile the generated Java bindings and place the JAR in:

`app/libs/tdlib.jar`

`app/build.gradle.kts` already includes `*.jar` files from `app/libs`.

### Native libraries

Copy the matching Android native library files into the corresponding ABI folders, for example:

```text
app/src/main/jniLibs/
├── arm64-v8a/
│   ├── libtdjni.so
│   └── <other matching shared dependencies, if any>
├── armeabi-v7a/
│   ├── libtdjni.so
│   └── <other matching shared dependencies, if any>
└── x86_64/
    ├── libtdjni.so
    └── <other matching shared dependencies, if any>
```

Only include ABIs for which you have a complete, matching set of native libraries. For a first phone test, `arm64-v8a` is normally the relevant ABI; for an emulator, use the ABI of that emulator image.

## Integration flow in this app

1. The user enters their own Telegram API ID and API Hash in the account screen. These are stored encrypted locally.
2. The app creates or retrieves a random 256-bit TDLib database key and stores it encrypted through Android Keystore-backed storage.
3. `PealseGramApplication` owns one `TdLibClientAdapter` for the process lifetime.
4. The adapter loads `Client` and `TdApi`, creates the TDLib client and processes asynchronous update callbacks.
5. On `AuthorizationStateWaitTdlibParameters`, it sends `SetTdlibParameters` with app-private database/file directories and the raw 32-byte key.
6. Authorization updates drive the UI through phone, code, email, two-step password, registration and ready states.
7. On ready, the adapter loads the Main chat list. Chat changes are received through TDLib updates; the app sorts chats using their Main-list positions.
8. Chat history is requested with `GetChatHistory`; text send requests use `SendMessage`.
9. Saved proxy settings are restored as soon as TDLib accepts proxy commands, which can be before phone/code authorization; this allows proxy use for the login connection itself.
10. Important UI operations await their TDLib callback, surface TDLib errors and time out after 30 seconds. The callback-backed bridge does not change TDLib's asynchronous execution model.
11. Phone/email verification can request a replacement code only where TDLib's current authorization state permits it and, for phone codes, after the server-specified cooldown.

TDLib is asynchronous. A request being sent is not the same as a successful server operation; errors arrive through result callbacks. The app forwards those errors through `TelegramEvent.OperationFailed`.

## Important verification checklist

After adding the runtime in Android Studio:

- Confirm that the Java bindings and `libtdjni.so` are from the same TDLib revision.
- Confirm that `Client` loads without `UnsatisfiedLinkError` on each packaged ABI.
- Check the `SetTdlibParameters` result and ensure the database key is accepted.
- Test phone, code, email-code (when Telegram requests it), two-step password and logout states.
- Confirm Main chat-list updates and archived-chat exclusion.
- Confirm message history, new message updates, edit/send-result updates and delete updates.
- Test text sending and each proxy type on a network where the chosen proxy is reachable.
- Test app restart and confirm that the TDLib session is restored from its encrypted local database.

No real-device or server verification has been performed in the current workspace. The next milestone is runtime installation and validation on an Android development machine.
