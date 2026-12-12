# Progress

## 2026-12-12 — Этап 1 и Этап 2

### Этап 1. Верстка экрана входа

- `LoginScreen.kt` в проекте отсутствует; актуальный экран — `ui/auth/AuthScreen.kt`,
  и он уже построен на `Column`, без абсолютного наложения элементов.
- Ошибки на шагах кода и пароля вынесены из `supportingText` в отдельный красный
  блок `AuthErrorCard` под полем ввода.
- `AuthErrorCard` теперь работает и без кнопки повтора; «Повторить подключение»
  остаётся только на шаге ввода номера.
- Подсказки, поля, ошибки и кнопки идут в нормальном потоке `Column` со
  `Spacer`/`padding`, поэтому кнопки больше не перекрываются текстом.

### Этап 2. Ключи Telegram вне кода

- `app/build.gradle.kts` читает `TELEGRAM_API_ID`/`TELEGRAM_API_HASH` из
  `local.properties`, Gradle-свойств и переменных окружения
  (`PEALSEGRAM_API_ID`/`PEALSEGRAM_API_HASH`, `TELEGRAM_API_ID`/`TELEGRAM_API_HASH`).
- Добавлен `data/telegram/TelegramConfig.kt` поверх `BuildConfig`.
- `TdLibTelegramClient` берёт ключи из `TelegramConfig`; ключей в исходниках нет.
- Удалены демо-заглушки: demo-mode, кнопка демо-режима и авто-сид фейковых чатов.
- В `README.md` добавлен раздел «Setup» для `local.properties` и GitHub Secrets.
- Workflows `android.yml` и `build.yml` прокидывают секреты
  `TELEGRAM_API_ID`/`TELEGRAM_API_HASH` в Gradle.
- `local.properties` уже был в `.gitignore`; добавлены только закомментированные
  подсказки, реальные ключи не коммитятся.

### Проверка

- `./gradlew :app:compileDebugKotlin -Ppealsegram.native=false --offline` — успешно.
- `./gradlew :app:testDebugUnitTest -Ppealsegram.native=false --offline` — успешно.

### Замечание

- `CONTEXT.md` в репозитории отсутствует, как и `progress.md` до этой сессии;
  файл `progress.md` создан заново.
