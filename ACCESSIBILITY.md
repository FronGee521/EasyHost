# Accessibility Statement / Заявление о доступности

**EN** · [Русский ниже](#русский)

## Our commitment
Easy Host should be usable by as many people as possible, including people who use screen readers, large text, high contrast or alternative input methods. We treat accessibility problems as bugs.

## Current state
- Interactive controls in the app use standard Android components and should work with **TalkBack**.
- The UI follows the system **font size** and **dark/light theme** settings.
- The app is available in **English and Russian** and follows the system language.
- Server pages (login page, built-in 404 and error pages) are responsive and available in both languages.

## Known limitations
- Not every image and control has a full content description yet (for example some icon buttons, the QR code and the widget).
- The built-in login page and error pages have not been audited with screen readers.
- Colour contrast and touch-target sizes have not been formally verified against WCAG 2.2 AA.

## Goals
- Add content descriptions to all icon buttons and the QR code (with the link as text alternative).
- Make sure all touch targets are at least 48×48 dp.
- Check contrast (WCAG 2.2 AA) in both themes and on the web pages served by the app.
- Test the main flows with TalkBack.

## Report a barrier
If you hit an accessibility barrier, please [open an issue](https://github.com/FronGee521/EasyHost/issues/new/choose) and describe the screen, the assistive technology used and what went wrong. Contributions that improve accessibility are very welcome (see [CONTRIBUTING.md](CONTRIBUTING.md)).

*Last reviewed: December 2026.*

---

## Русский

### Наша цель
Easy Host должен быть удобен как можно большему числу людей, включая тех, кто пользуется экранным диктором, крупным шрифтом, высокой контрастностью или альтернативными способами ввода. Проблемы доступности мы считаем багами.

### Текущее состояние
- Элементы управления в приложении используют стандартные компоненты Android и должны работать с **TalkBack**.
- Интерфейс учитывает системный **размер шрифта** и **светлую/тёмную тему**.
- Приложение доступно на **русском и английском** и следует языку системы.
- Страницы сервера (вход, встроенный 404 и страницы ошибок) адаптивны и доступны на обоих языках.

### Известные ограничения
- Не у всех изображений и элементов есть полное описание (например, у некоторых кнопок-иконок, QR-кода и виджета).
- Страница входа и страницы ошибок не проверялись с экранными дикторами.
- Контрастность и размеры областей нажатия формально не проверялись на соответствие WCAG 2.2 AA.

### Планы
- Добавить описания всем кнопкам-иконкам и QR-коду (со ссылкой как текстовой альтернативой).
- Обеспечить размер областей нажатия не менее 48×48 dp.
- Проверить контрастность (WCAG 2.2 AA) в обеих темах и на веб-страницах приложения.
- Протестировать основные сценарии с TalkBack.

### Сообщить о барьере
Если вы столкнулись с барьером доступности, [создайте issue](https://github.com/FronGee521/EasyHost/issues/new/choose): опишите экран, используемые вспомогательные технологии и что пошло не так. Вклад, улучшающий доступность, очень приветствуется (см. [CONTRIBUTING.md](CONTRIBUTING.md)).

*Последняя проверка: декабрь 2026.*
