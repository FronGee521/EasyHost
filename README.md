# Easy Host (Изи Хост)

**EN** · [Русский ниже](#русский)

Serve static websites straight from your Android phone. Pick a folder, press **Start**, and open the site on the phone or on any device in the same Wi-Fi network.

<!-- TODO: add screenshots, e.g. docs/screenshots/main.png, and embed them here:
![Main screen](docs/screenshots/main.png) -->

## Features
- **Many sites at once**: every sub-folder of your "Host" folder is a separate site with its own Start/Stop button and its own port (8080, 8081, … — the next free port is picked automatically).
- Runs as an Android **Foreground Service**: keeps serving when the app is minimized; one notification with a **Stop all** button.
- **Password** (Settings): asked only from other devices on the network, never on the phone itself.
- **QR code** and **Share** buttons for the LAN link; copy link, open in browser.
- **Auto-reload** (Settings, off by default): the browser tab refreshes when you change files.
- **Custom 404**: put a `404.html` in the site folder; otherwise a built-in page is shown.
- **Auto-stop timer**: 15 min – 4 h, so the server doesn't run forever.
- **Home-screen widget** and **Quick Settings tile**: start the last site / stop everything in one tap.
- Streams HTML, CSS, JS, images, fonts, audio and video (no full-file buffering).
- Path-traversal protection (`..`, backslashes, NUL).
- UI and server error pages in **English and Russian** (follows the system language).

## Install
Download the latest APK from [Releases](https://github.com/FronGee521/EasyHost/releases) and install it (you may need to allow installs from unknown sources).

## Usage
1. Create a folder, for example `Documents/Host`, with one sub-folder per site.
2. In the app choose that folder, then press **Start** on a project.
3. On the phone open `http://127.0.0.1:8080`; on another device in the same Wi-Fi use the LAN URL shown on the card (or scan its QR code).
4. Optional: set a password and turn on auto-reload in Settings; add the widget or the tile for one-tap start.

### Notes
- **Password** uses HTTP Basic (any user name, your password). Over plain HTTP it is not encrypted: it keeps casual guests out of your home network, it does not stop someone sniffing traffic.
- **Auto-reload** polls the project folder about once a second while a page is open, so it is off by default. It is best for small and medium sites.
- **Widget / tile** start the *last started* site on the base port. If Android blocks starting the service from the tile, the app opens instead.

## Build
1. Open the project in Android Studio (JDK 17, Android SDK 35, AGP 8.7.3).
2. Gradle Sync, then `Build > Build APK(s)`.

The Gradle Wrapper is not committed yet. Generate it once with `gradle wrapper --gradle-version 8.9` and commit `gradlew`, `gradlew.bat` and `gradle/wrapper/`. CI uses Gradle 8.9 directly.

Releasing: push a tag like `v0.3.0` and the **Release APK** workflow attaches the APK to a GitHub Release. The APK is debug-signed (installable, but not for Google Play).

## Adding a language
Copy `app/src/main/res/values/strings.xml` to `values-<code>/strings.xml`, translate it, and add the language to `res/xml/locales_config.xml`. Server error texts live in `ServerMessages.kt`.

## Limitations
- **PHP is not executed.** `.php` files answer `501 Not Implemented`. PHP needs a native runtime for each Android ABI plus a safe HTTP-to-interpreter bridge — it is a separate, large task.
- **WebSocket chat is not included.**
- No HTTPS yet, no custom `.local` domain name: use the IP address.
- LAN IP comes from the Wi-Fi/hotspot interface. Some networks isolate clients from each other.
- If you revoke the folder permission in Android, pick the folder again.
- Android may still limit background work on some vendor ROMs; if the server stops, disable battery optimization for the app.

## License
[MIT](LICENSE)

---

## Русский

Раздавайте статические сайты прямо с телефона на Android. Выберите папку, нажмите **«Запуск»** — и сайт открыт на телефоне и на любом устройстве в той же Wi-Fi сети.

<!-- TODO: добавьте скриншоты, например docs/screenshots/main.png, и вставьте сюда:
![Главный экран](docs/screenshots/main.png) -->

## Возможности
- **Несколько сайтов одновременно**: каждая вложенная папка корневой папки «Host» — отдельный сайт со своей кнопкой «Запуск/Стоп» и своим портом (8080, 8081, … — следующий свободный порт выбирается автоматически).
- Работает как **Foreground Service**: сервер не останавливается при сворачивании приложения; одно уведомление с кнопкой **«Остановить все»**.
- **Пароль** (в настройках): спрашивается только с других устройств в сети, на самом телефоне — никогда.
- **QR-код** и кнопка **«Поделиться»** для LAN-ссылки; копирование ссылки, открытие в браузере.
- **Автообновление** (в настройках, по умолчанию выключено): страница в браузере перезагружается при изменении файлов.
- **Свой 404**: положите `404.html` в папку сайта; иначе показывается встроенная страница.
- **Таймер автостопа**: от 15 минут до 4 часов, чтобы сервер не работал вечно.
- **Виджет на рабочий стол** и **плитка в шторке**: запуск последнего сайта и остановка всего одним нажатием.
- Потоковая отдача HTML, CSS, JS, изображений, шрифтов, аудио и видео.
- Защита от выхода за пределы папки (`..`, обратные слеши, NUL).
- Интерфейс и страницы ошибок на **русском и английском** (по языку системы).

## Установка
Скачайте последний APK в разделе [Releases](https://github.com/FronGee521/EasyHost/releases) и установите (может понадобиться разрешить установку из неизвестных источников).

## Как пользоваться
1. Создайте папку, например `Documents/Host`, и внутри — по папке на каждый сайт.
2. В приложении выберите эту папку и нажмите **«Запуск»** у нужного проекта.
3. На телефоне откройте `http://127.0.0.1:8080`; на другом устройстве в той же Wi-Fi — LAN-адрес с карточки сайта (или наведите камеру на QR-код).
4. По желанию: задайте пароль и включите автообновление в настройках; добавьте виджет или плитку для запуска одним нажатием.

### Примечания
- **Пароль** работает через HTTP Basic (любое имя пользователя, ваш пароль). По обычному HTTP он не шифруется: он не пускает случайных гостей в домашней сети, но не защитит от перехвата трафика.
- **Автообновление** примерно раз в секунду опрашивает папку проекта, пока страница открыта, поэтому по умолчанию выключено. Лучше всего подходит для небольших и средних сайтов.
- **Виджет и плитка** запускают *последний запущенный* сайт на базовом порту. Если Android не даёт запустить сервис из плитки, открывается приложение.

## Сборка
1. Откройте проект в Android Studio (JDK 17, Android SDK 35, AGP 8.7.3).
2. Gradle Sync, затем `Build > Build APK(s)`.

Gradle Wrapper пока не закоммичен. Создайте его один раз командой `gradle wrapper --gradle-version 8.9` и закоммитьте `gradlew`, `gradlew.bat` и `gradle/wrapper/`. CI использует Gradle 8.9 напрямую.

Выпуск релиза: отправьте тег вида `v0.3.0`, и workflow **Release APK** прикрепит APK к релизу на GitHub. APK подписан debug-ключом (устанавливается, но не подходит для Google Play).

## Добавление языка
Скопируйте `app/src/main/res/values/strings.xml` в `values-<код>/strings.xml`, переведите и добавьте язык в `res/xml/locales_config.xml`. Тексты ошибок сервера находятся в `ServerMessages.kt`.

## Ограничения
- **PHP не исполняется.** Для `.php` сервер отвечает `501 Not Implemented`. Нужен нативный PHP-runtime под каждую ABI Android и безопасный мост HTTP → интерпретатор; это отдельная большая задача.
- **WebSocket-чата нет.**
- Пока нет HTTPS и своего `.local`-имени: используйте IP-адрес.
- LAN IP берётся из интерфейса Wi-Fi/точки доступа. Некоторые сети изолируют клиентов друг от друга.
- Если отозвать доступ к папке в Android, её нужно выбрать заново.
- На некоторых оболочках производителей Android может ограничивать фоновую работу; если сервер останавливается, отключите для приложения экономию батареи.

## Лицензия
[MIT](LICENSE)


## Release signing (GitHub Actions)

Release APKs are built with a persistent upload key so users can install updates
without uninstalling the previous version. Create and securely back up one JKS
keystore, then configure these GitHub Actions repository secrets:

- `EASYHOST_KEYSTORE_BASE64` — Base64-encoded JKS file (`base64 -w 0 release.jks`)
- `EASYHOST_KEYSTORE_PASSWORD` — keystore password
- `EASYHOST_KEY_ALIAS` — key alias
- `EASYHOST_KEY_PASSWORD` — key password

Do not commit the keystore or passwords. Keep an offline backup: losing the
signing key prevents publishing compatible updates under the same application ID.
The release workflow intentionally fails if any signing secret is missing.


## Network access and EasyDrop

If no password is configured, the server remains accessible from the phone itself,
but requests from other devices receive HTTP Basic Authentication challenge (401).
Set a password in Settings to enable access from other devices. EasyDrop intentionally
does not impose an upload-size limit; uploaded files are subject to available device
storage. Only expose the server on networks you trust. HTTP does not encrypt credentials.
