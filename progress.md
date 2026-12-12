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

## 2026-12-12 — Фикс зависания формы API-доступа

### Причина

- `AuthViewModel.init` запускал `client.initialize()` даже без `api_id`/`api_hash`.
  Пока клиент не присылал `updateAuthorizationState`, экран оставался в
  `AuthState.Idle`, который рендерился как вечный спиннер «Подключаемся…».
- `saveApiConfig()` устанавливал `isLoading = true` и не имел таймаута, поэтому
  при зависшем подключении кнопка «Сохранить и подключиться» оставалась
  заблокированной.

### Исправление

- В `AuthViewModel` подключение запускается только при наличии ключей в
  DataStore или `TelegramConfig`. Без ключей сразу показывается ошибка
  «Не заданы api_id и api_hash», нативный клиент не трогается.
- `saveApiConfig()` валидирует `api_id`/`api_hash` до запуска подключения.
- Все операции подключения (`initialize`, `submitPhone`, `submitCode`,
  `submitPassword`, `retryConnection`) обёрнуты в общий `connect()` с таймаутом
  30 секунд, сбросом `isLoading` в `finally`-подобной логике и переходом в
  состояние ошибки.
- Добавлен watchdog: если после таймаута авторизационное состояние всё ещё
  `AuthState.Idle`, UI разблокируется и показывает ошибку.
- `AuthScreen`: `AuthState.Idle` при наличии ошибки и завершённой загрузке
  рендерится как шаг ввода, а не как спиннер.
- `TdLibTelegramClient.initialize()` читает ключи до проверки `initialized` и
  повторно запрашивает `getAuthorizationState`, если клиент уже запущен.
- Плашка ошибки остаётся в обычном потоке `Column` перед кнопкой «Продолжить»,
  без абсолютного позиционирования и наложений по z-порядку.

### Проверка

- `./gradlew :app:compileDebugKotlin -Ppealsegram.native=false --offline` — успешно.
- `./gradlew :app:testDebugUnitTest -Ppealsegram.native=false --offline` — успешно.
