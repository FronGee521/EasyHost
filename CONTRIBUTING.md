# Contributing to Easy Host / Участие в разработке

**EN** · [Русский ниже](#русский)

Thanks for your interest! Bug reports, ideas, translations and pull requests are all welcome. Please follow our [Code of Conduct](CODE_OF_CONDUCT.md).

## Reporting bugs and ideas
- Search [existing issues](https://github.com/FronGee521/EasyHost/issues) first.
- Use the issue templates. For bugs include: app version, Android version, device model, steps to reproduce, expected and actual result.
- **Security problems:** do not open a public issue, see [SECURITY.md](SECURITY.md).

## Development setup
1. Install Android Studio, JDK 17 and Android SDK 35 (AGP 8.7.3).
2. Fork the repository and clone your fork.
3. Open the project in Android Studio and run Gradle Sync.
4. Build: `gradle assembleDebug` (Gradle 8.9). Tests: `gradle testDebugUnitTest`.

## Making changes
1. Create a branch from `main`: `git checkout -b fix/short-description`.
2. Keep changes small and focused: one topic per pull request.
3. Follow the existing Kotlin style (official Kotlin conventions, 4 spaces).
4. Add or update tests when you change server behavior (see `app/src/test`).
5. Make sure the project builds and tests pass; CI runs the same checks.
6. Update `README.md` (both English and Russian parts) if user-visible behavior changes.
7. Commit with clear messages, e.g. `Fix 404 page for nested folders`.
8. Open a pull request and fill in the template.

## Translations
Copy `app/src/main/res/values/strings.xml` to `values-<code>/strings.xml`, translate it, add the language to `res/xml/locales_config.xml`. Server error texts are in `ServerMessages.kt`.

## Security-sensitive areas
Changes to path handling (`StaticSiteServer.kt`), authentication (`Auth.kt`) or sessions need extra care and a short explanation in the pull request.

## License
By contributing you agree that your contributions are licensed under the [MIT License](LICENSE).

---

## Русский

Спасибо за интерес к проекту! Приветствуются баг-репорты, идеи, переводы и pull request. Пожалуйста, соблюдайте [Кодекс поведения](CODE_OF_CONDUCT.md).

### Сообщения об ошибках и идеи
- Сначала поищите среди [существующих issue](https://github.com/FronGee521/EasyHost/issues).
- Используйте шаблоны. Для багов укажите: версию приложения, версию Android, модель устройства, шаги воспроизведения, ожидаемый и фактический результат.
- **Уязвимости:** не создавайте публичный issue, см. [SECURITY.md](SECURITY.md).

### Настройка окружения
1. Установите Android Studio, JDK 17 и Android SDK 35 (AGP 8.7.3).
2. Сделайте fork и клонируйте его.
3. Откройте проект в Android Studio и выполните Gradle Sync.
4. Сборка: `gradle assembleDebug` (Gradle 8.9). Тесты: `gradle testDebugUnitTest`.

### Внесение изменений
1. Создайте ветку от `main`: `git checkout -b fix/short-description`.
2. Делайте небольшие сфокусированные изменения: одна тема — один pull request.
3. Следуйте текущему стилю Kotlin (официальные конвенции, 4 пробела).
4. Добавляйте или обновляйте тесты при изменении поведения сервера (`app/src/test`).
5. Убедитесь, что проект собирается и тесты проходят; CI выполняет те же проверки.
6. Обновите `README.md` (английскую и русскую части), если меняется видимое поведение.
7. Пишите понятные коммиты, например `Fix 404 page for nested folders`.
8. Откройте pull request и заполните шаблон.

### Переводы
Скопируйте `app/src/main/res/values/strings.xml` в `values-<код>/strings.xml`, переведите и добавьте язык в `res/xml/locales_config.xml`. Тексты ошибок сервера — в `ServerMessages.kt`.

### Чувствительные части
Изменения в обработке путей (`StaticSiteServer.kt`), аутентификации (`Auth.kt`) и сессиях требуют особой аккуратности и краткого пояснения в pull request.

### Лицензия
Отправляя вклад, вы соглашаетесь, что он распространяется под [лицензией MIT](LICENSE).
