# Easy Host v0.3.0 — Release notes / Что нового


## Кастомная авторизация

- Вместо стандартного браузерного HTTP Basic prompt показывается встроенная адаптивная страница входа EasyHost.
- После правильного пароля выдаётся случайная HttpOnly cookie-сессия на 12 часов. Сессия общая для сайтов EasyHost на одном IP/домене.
- Доступ с самого телефона остаётся без пароля.
- Добавлена блокировка перебора: после пяти неверных попыток вход с IP временно блокируется на минуту.
- Выход: `/__easyhost/logout`.
- QR-сопряжение с телевизором не входит в эту реализацию.

## English
### Added
- **Multiple sites at once**, each on its own port (next free port is chosen automatically); per-site Start/Stop.
- **Password** for access from other devices (Settings). Not asked on the phone itself.
- **QR code** and **Share** for the LAN link.
- **Auto-reload** of pages when files change (Settings, off by default).
- **Custom 404**: `404.html` from the site folder, or a built-in themed page.
- **Auto-stop timer** (15 min – 4 h).
- **Home-screen widget** and **Quick Settings tile** (start last site / stop all).

### Changed
- One notification for all running sites, with **Stop all**.
- Settings: "Port" is now the *base* port.
- A `+` in a file name is no longer turned into a space.

### Not included
Custom `.local` domain name, HTTPS, PHP, WebSocket chat.

## Русский
### Добавлено
- **Несколько сайтов одновременно**, каждый на своём порту (следующий свободный выбирается автоматически); у каждого свои «Запуск/Стоп».
- **Пароль** для доступа с других устройств (в настройках). На самом телефоне не спрашивается.
- **QR-код** и **«Поделиться»** для LAN-ссылки.
- **Автообновление** страниц при изменении файлов (в настройках, по умолчанию выключено).
- **Свой 404**: `404.html` из папки сайта или встроенная страница в стиле приложения.
- **Таймер автостопа** (15 мин – 4 ч).
- **Виджет на рабочий стол** и **плитка в шторке** (запуск последнего сайта / остановка всех).

### Изменено
- Одно уведомление на все запущенные сайты, с кнопкой **«Остановить все»**.
- В настройках «Порт» теперь *базовый* порт.
- Символ `+` в имени файла больше не превращается в пробел.

### Не включено
Своё имя `.local`, HTTPS, PHP, WebSocket-чат.
