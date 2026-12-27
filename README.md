# PiCheck

[![Paper](https://img.shields.io/badge/Paper-26.2-2f6fb3?style=flat-square)](https://papermc.io/)
![Minecraft](https://img.shields.io/badge/Minecraft-26.2-3fa34d?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![Version](https://img.shields.io/badge/version-2.1.0-blue?style=flat-square)

Плагин проверки игроков для администрации. Позволяет начать проверку через меню с вариантами AnyDesk, Discord и Telegram, заморозить подозреваемого, вести историю проверок и заметки, получать уведомления.

[Скачать последний релиз](https://github.com/InkVortexOff/PiCheck/releases/latest) · [Все релизы](https://github.com/InkVortexOff/PiCheck/releases) · [Сообщить о проблеме](https://github.com/InkVortexOff/PiCheck/issues)

## Возможности

- **Меню проверки** — варианты AnyDesk, Discord, Telegram с настраиваемыми предметами и слотами.
- **Заморозка** — проверяемый игрок не может двигаться и взаимодействовать, пока идёт проверка.
- **Типы проверок** — настраиваются в секции `checks`; права — `picheck.check.*`.
- **Таймер и кулдауны** — ограничение частоты проверок и времени.
- **История и заметки** — `/picheck history`, `/picheck note`, `/picheck notes`.
- **Уведомления** — оповещение администраторов с правом `picheck.notify`.
- **Логирование** — в консоль и файлы в папке `logs`.
- **Действия при выходе** — настраиваемое поведение, если игрок вышел во время проверки.

## Команды

| Команда | Описание |
| --- | --- |
| `/picheck help` | Справка (алиас: `check`) |
| `/picheck reload` | Перезагрузка конфигурации |
| `/picheck menu <игрок>` | Открыть меню проверки игрока |
| `/picheck check <игрок> <тип>` | Начать проверку (типы: `anydesk`, `discord`, `telegram`) |
| `/picheck pass <игрок>` | Завершить проверку успешно |
| `/picheck cancel <игрок>` | Отменить проверку |
| `/picheck history <игрок>` | История проверок игрока |
| `/picheck note <игрок> <текст>` | Добавить заметку |
| `/picheck notes <игрок>` | Заметки по игроку |
| `/picheck info <игрок>` | Информация об игроке |

## Права

| Право | Назначение |
| --- | --- |
| `picheck.use` | Доступ к `/picheck` |
| `picheck.reload` | Перезагрузка конфигурации |
| `picheck.menu` | Открытие меню проверки |
| `picheck.pass` | Пропустить/завершить проверку |
| `picheck.cancel` | Отмена проверки |
| `picheck.history` | Просмотр истории |
| `picheck.note` | Добавление заметок |
| `picheck.info` | Просмотр информации |
| `picheck.notify` | Получение уведомлений |
| `picheck.bypass.cooldown` | Обход кулдауна |
| `picheck.check.anydesk` | Проверка AnyDesk |
| `picheck.check.discord` | Проверка Discord |
| `picheck.check.telegram` | Проверка Telegram |

## Установка

1. Скачайте `PiCheck-2.1.0.jar` со страницы релизов.
2. Положите jar в папку `plugins/` сервера Paper.
3. Установите библиотеку [PiLib](https://github.com/InkVortexOff/PiLib).
4. Настройте `plugins/PiCheck/config.yml` (меню, проверки, сообщения).

## Конфигурация

```yaml
config-version: 2

options:
  log-to-console: true
  log-folder: "logs"
  database-file: "data.db"
  permission-per-check: true

menu:
  title: "&#ff5555PiCheck &8| &7%player%"
  size: 27

cooldown:
  enabled: true
  seconds: 60
```

## Сборка из исходников

```bash
mvn clean package
```

Готовый jar появится в `target/PiCheck-2.1.0.jar`. Перед сборкой установите `pi-lib` (`mvn install`).

## Автор

Разработано студией **InkVortexOff** — автор **f1xal**.

## Лицензия

MIT — см. файл [LICENSE](LICENSE).
