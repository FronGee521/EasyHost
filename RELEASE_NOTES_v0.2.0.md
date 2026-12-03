# Easy Host v0.2.0 — Release notes / Что нового

## English
### Added
- **Foreground Service**: the server now keeps running when the app is minimized. An ongoing notification shows the project, local and LAN URLs, and has a **Stop** button.
- **Localization**: English and Russian UI, notification and HTTP error messages (the language follows the system; per-app language is available in Android 13+ settings).
- Wi-Fi lock while the server is running, so LAN clients don't lose the connection when the screen is off.
- More reliable LAN IP detection (also works when the phone is the hotspot).
- MIT license, GitHub Actions workflow that publishes an APK to Releases on `v*` tags.

### Changed
- The UI state is restored from the service when you reopen the app.
- Error responses no longer reveal the internal folder URI.

### Removed
- Duplicate notification code from `MainActivity` and the stray `EasyHost-Android-Source-1.zip`.

### Still not included
PHP runtime and WebSocket chat (see README).

## Русский
### Добавлено
- **Foreground Service**: сервер продолжает работать при сворачивании приложения. Постоянное уведомление показывает проект, локальный и LAN-адреса и содержит кнопку **«Остановить»**.
- **Локализация**: интерфейс, уведомление и ответы HTTP-сервера на русском и английском (язык берётся из системы; на Android 13+ язык приложения можно выбрать в настройках).
- Блокировка Wi-Fi на время работы сервера, чтобы LAN-клиенты не теряли соединение при выключенном экране.
- Более надёжное определение LAN IP (работает и в режиме точки доступа).
- Лицензия MIT, workflow GitHub Actions: APK публикуется в Releases по тегам `v*`.

### Изменено
- Состояние интерфейса восстанавливается из сервиса при повторном открытии приложения.
- Ответы с ошибками больше не раскрывают внутренний URI папки.

### Удалено
- Дублирующий код уведомлений из `MainActivity` и лишний `EasyHost-Android-Source-1.zip`.

### По-прежнему не включено
PHP-интерпретатор и WebSocket-чат (см. README).
