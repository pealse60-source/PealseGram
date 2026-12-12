# PealseGram

PealseGram — приватный, быстрый и полностью настраиваемый клиент Telegram
на Kotlin + Jetpack Compose.

## Стек

- Kotlin 2.0.21, Jetpack Compose (Material 3), Compose BOM 2024.12.01
- AGP 8.7.3, Gradle 8.9, JDK 17, minSdk 26 / targetSdk 35
- TDLib 1.8.65: готовые `libtdjson.so` скачиваются Gradle-задачей и упаковываются в APK
- Room (кэш сообщений, чатов, пользователей, папок, архива)
- DataStore Preferences (все пользовательские настройки)
- Navigation Compose, WorkManager, Glance (виджет), BiometricPrompt, FCM
- KSP для Room

## Структура

```
app/src/main/java/com/pealsegram/app/
├── data/        # TDLib, Room, DataStore, медиа, ИИ, плагины, архив, уведомления
├── domain/      # доменные модели и бизнес-правила
└── ui/          # Compose-экраны, темы, ViewModel'и
```

Слои связаны через `data/ServiceLocator` (ручной DI без внешних фреймворков),
так что проект быстро собирается и легко тестируется.

## Возможности

1. Авторизация Telegram (номер, SMS-код, 2FA) с обработкой ошибок TDLib.
2. Список чатов, вкладки папок, карточки с аватаром, превью и временем.
3. Экран чата: пузыри входящих/исходящих, статусы, LazyColumn, отправка.
4. Медиа: фото, видео, стикеры, голосовые, кэш и автозагрузка.
5. Темы: светлая, тёмная, AMOLED, Material You (dynamic color).
6. Редактор интерфейса drag & drop: позиции кнопок, прозрачность, скругления.
7. Кастомные шрифты TTF/OTF с предпросмотром.
8. Настройка пузырей: цвета, формы, градиенты, обводки.
9. Ghost Mode: PIN/биометрия, скрытие контента в уведомлениях и task switcher.
10. Локальный архив с просмотром удалённых сообщений.
11. FCM push-уведомления и виджет рабочего стола.
12. Plugin API: включение/выключение, настройки, разрешения.
13. ИИ-ассистент (DeepSeek / OpenAI): перевод, суммаризация, генерация ответов.
14. Прокси: MTProto и SOCKS5, экран управления соединением.
15. Режимы энергосбережения Normal / Saver / Ultra.
16. Кастомные жесты и скрытые чаты.
17. Оптимизация релизной сборки и юнит-тесты.

## Сборка

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Release-сборка подписывается CI-ключом (`debug.keystore`), чтобы GitHub Actions
всегда отдавал устанавливаемый артефакт. Для публикации замените `signingConfigs.ci`
на реальный upload key.

## Setup

Для работы TDLib нужны `api_id` и `api_hash`, полученные на
[my.telegram.org](https://my.telegram.org) в разделе «API development tools».
Ключи не хранятся в исходниках и не коммитятся.

### Локальная сборка

Добавьте значения в `local.properties` в корне проекта (файл уже в `.gitignore`):

```properties
TELEGRAM_API_ID=1234567
TELEGRAM_API_HASH=0123456789abcdef0123456789abcdef
```

`app/build.gradle.kts` читает эти свойства и передаёт их в `BuildConfig`, поэтому
после изменения файла нужно пересобрать проект:

```bash
./gradlew assembleDebug
```

Можно не трогать `local.properties`, а передать значения через Gradle-свойства или
переменные окружения:

```bash
./gradlew assembleDebug -Ppealsegram.apiId=1234567 -Ppealsegram.apiHash=...
# или
PEALSEGRAM_API_ID=1234567 PEALSEGRAM_API_HASH=... ./gradlew assembleDebug
```

### GitHub Actions

Добавьте секреты репозитория в **Settings → Secrets and variables → Actions**:

- `TELEGRAM_API_ID` — числовой `api_id`;
- `TELEGRAM_API_HASH` — строка `api_hash`.

Workflow-файлы передают их в Gradle как `PEALSEGRAM_API_ID` / `PEALSEGRAM_API_HASH`.
Без секретов сборка остаётся зелёной: приложение покажет ошибку о недостающих
ключах на экране входа, а не упадёт.

## TDLib

Готовых нативных бинарников TDLib нет ни в Maven Central, ни в JitPack:
координата `com.github.tdlib:tdlib` не публикуется, а старый `local-repo/`
содержал пустой compile-stub без `.so`. Поэтому `app/build.gradle.kts` сам
скачивает проверенный prebuilt-релиз
[up9cloud/android-libtdjson](https://github.com/up9cloud/android-libtdjson)
версии 1.8.65 и распаковывает `libtdjson.so` в сгенерированную папку `jniLibs`.

По умолчанию упаковывается только `arm64-v8a`. Другие ABI можно включить так:

```bash
./gradlew assembleDebug -Ppealsegram.abis=arm64-v8a,armeabi-v7a
```

Скачанный архив кэшируется в `.gradle/tdlib-native/` (не попадает в git),
поэтому повторные сборки не требуют сети. Для полностью офлайн-сборки можно
заранее положить файл туда вручную или указать своё зеркало:

```bash
./gradlew assembleDebug -Ppealsegram.tdlib.url=https://example.com/jniLibs.tar.gz
```

В `android.packaging.jniLibs` включён `useLegacyPackaging = true`: при установке
`.so` извлекаются на диск, и JNI-прослойка находит `libtdjson.so` через
`dlopen("libtdjson.so")`.

Нативная часть:

- `app/src/main/cpp/tdjson_bridge.cpp` — JNI-прослойка, которая через `dlopen`
  находит `libtdjson.so` и вызывает `td_json_client_create/send/receive/execute/destroy`;
- `app/src/main/cpp/CMakeLists.txt` собирает `libpealsegram_tdjson.so`;
- NDK 27 и CMake 3.22 настраиваются в `app/build.gradle.kts`, CI устанавливает
  их перед сборкой;
- `TdLibNativeGateway` работает с JNI-мостом напрямую. Если нативная библиотека
  отсутствует, экран авторизации показывает красный текст ошибки под полем
  ввода; Demo-режима нет.

Для сборки без установленного NDK (только Kotlin-слой):

```bash
./gradlew assembleDebug -Ppealsegram.native=false
```

## CI

`.github/workflows/android.yml` собирает debug и release APK, запускает
юнит-тесты и прикладывает артефакты к запуску workflow.
