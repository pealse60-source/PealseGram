# PealseGram

PealseGram — приватный, быстрый и полностью настраиваемый клиент Telegram
на Kotlin + Jetpack Compose.

## Стек

- Kotlin 2.0.21, Jetpack Compose (Material 3), Compose BOM 2024.12.01
- AGP 8.7.3, Gradle 8.9, JDK 17, minSdk 26 / targetSdk 35
- TDLib 1.8.28 через JitPack (`com.github.tdlib:tdlib`)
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

## TDLib

По требованию проекта TDLib подключается только через JitPack:

```kotlin
implementation("com.github.tdlib:tdlib:1.8.28")
```

Maven Central (`org.drinkless:tdlib`) не используется. В `settings.gradle.kts`
добавлен репозиторий `https://jitpack.io`, а также локальное зеркало
`local-repo/` с теми же координатами — оно нужно, чтобы CI мог собрать APK,
если JitPack недоступен.

Нативная часть:

- `app/src/main/cpp/tdjson_bridge.cpp` — JNI-прослойка, которая через `dlopen`
  находит `libtdjson.so` и вызывает `td_json_client_create/send/receive/execute/destroy`;
- `app/src/main/cpp/CMakeLists.txt` собирает `libpealsegram_tdjson.so`;
- NDK 27 и CMake 3.22 настраиваются в `app/build.gradle.kts`, CI устанавливает
  их перед сборкой;
- `TdLibNativeGateway` работает с JNI-мостом напрямую. Если нативная библиотека
  отсутствует, экран авторизации показывает понятную ошибку — Demo-режима нет.

Для сборки без установленного NDK (только Kotlin-слой):

```bash
./gradlew assembleDebug -Ppealsegram.native=false
```

## CI

`.github/workflows/android.yml` собирает debug и release APK, запускает
юнит-тесты и прикладывает артефакты к запуску workflow.
