# Security Policy / Политика безопасности

**EN** · [Русский ниже](#русский)

## Supported versions
Only the latest release receives security fixes.

| Version | Supported |
| ------- | --------- |
| latest (0.3.x) | ✅ |
| older | ❌ |

## Reporting a vulnerability
**Please do not open a public issue for security problems.**

Report privately via GitHub: [Report a vulnerability](https://github.com/FronGee521/EasyHost/security/advisories/new) (Security tab → *Report a vulnerability*).

Please include: affected version, a description, steps to reproduce or a proof of concept, and the possible impact.

You can expect an initial reply within about 7 days. We will keep you updated, release a fix as soon as reasonably possible and credit you in the release notes if you wish.

## Scope and known limitations
Easy Host is meant for **trusted local networks**.
- No HTTPS: the password and session cookie travel over plain HTTP and can be sniffed.
- Password protection keeps casual guests out; it is not strong protection against an attacker on the same network.
- Out of scope: issues that require physical access to an unlocked phone, or a malicious site that the user themself chose to host.

In scope, for example: path traversal outside the shared folder, authentication or session bypass, remote crashes of the server, leaking files that are not meant to be shared.

---

## Русский

### Поддерживаемые версии
Исправления безопасности выпускаются только для последнего релиза.

| Версия | Поддержка |
| ------ | --------- |
| последняя (0.3.x) | ✅ |
| старые | ❌ |

### Как сообщить об уязвимости
**Пожалуйста, не создавайте публичный issue для проблем безопасности.**

Сообщите приватно через GitHub: [Report a vulnerability](https://github.com/FronGee521/EasyHost/security/advisories/new) (вкладка Security → *Report a vulnerability*).

Укажите: затронутую версию, описание, шаги воспроизведения или proof of concept и возможные последствия.

Первый ответ — примерно в течение 7 дней. Мы будем держать вас в курсе, выпустим исправление как можно скорее и по желанию укажем вас в заметках к релизу.

### Область действия и известные ограничения
Easy Host предназначен для **доверенных локальных сетей**.
- Нет HTTPS: пароль и cookie сессии передаются по обычному HTTP и могут быть перехвачены.
- Пароль отсекает случайных гостей, но не защищает от злоумышленника в той же сети.
- Вне области: проблемы, требующие физического доступа к разблокированному телефону, или вредоносный сайт, который пользователь сам решил раздавать.

В области, например: выход за пределы раздаваемой папки, обход аутентификации или сессии, удалённое падение сервера, утечка файлов, которые не должны раздаваться.
