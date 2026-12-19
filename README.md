<div align="center">
  <p>Свободный AI-античит с открытым исходным кодом для Minecraft-серверов.</p>

  <p>
    <a href="README.en.md">English</a>
    ·
    <a href="README.md"><b>Русский</b></a>
    ·
    <a href="https://foxac.fun">foxac.fun</a>
  </p>

  <p>
    <a href="https://github.com/korpys667/FoxAC/actions/workflows/ci.yml">
      <img alt="CI" src="https://github.com/korpys667/FoxAC/actions/workflows/ci.yml/badge.svg">
    </a>
    <a href="https://app.codacy.com/gh/korpys667/FoxAC/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade">
      <img alt="Codacy" src="https://app.codacy.com/project/badge/Grade/fb90bca03b36460faab2cf86fc2178bd?branch=main">
    </a>
    <a href="https://github.com/korpys667/FoxAC/">
      <img alt="Views" src="https://api.visitorbadge.io/api/visitors?path=https%3A%2F%2Fgithub.com%2Fkorpys667%2FFoxAC%2FREADME.md&label=Views&countColor=%23555555&style=flat&labelStyle=none">
    </a>
  </p>
</div>

## Что такое FoxAC

FoxAC - combat-античит с открытым исходным кодом для Minecraft-серверов. AI-модель проверяет движения мыши игрока и обнаруживает killaura и aim assist.

## Важный момент перед установкой

AI-проверка FoxAC использует официальный FoxAC API. Зарегистрируйтесь на [foxac.fun](https://foxac.fun), чтобы получить доступ.

Чтобы подключить сервер к API, укажите в config.yml API-ключ.

При отсутствии доступа к API AI-проверку следует временно отключить.

## Требования

- Java 17+ для запуска плагина
- JDK 21+ для сборки проекта
- сервер на Paper или Folia

## Установка

1. Скачать актуальный релиз из [GitHub Releases](https://github.com/korpys667/FoxAC/releases).
2. Поместить основной `FoxAC-<version>.jar` в каталог `plugins/`.
3. Один раз запустить сервер, чтобы FoxAC создал конфиги.
4. Указать API-ключ в config.yml.
5. При необходимости настроить хранилище:
   - SQLite используется по умолчанию
   - MySQL и MariaDB тоже поддерживаются
6. При использовании WorldGuard можно исключить нужные регионы из AI-проверки.
7. Перезапустить сервер или перезагрузить конфигурацию плагина.

## Файлы конфигурации

- [`config.yml`](src/main/resources/config.yml): AI, база данных, Redis, межсерверные оповещения, алерты и обработка дублирующихся пакетов движения
- [`monitor.yml`](src/main/resources/monitor.yml): выводы, лимиты, темы и формат `/foxac monitor` и `/foxac view`
- [`punishments.yml`](src/main/resources/punishments.yml): правила наказаний
- [`messages/messages_en.yml`](src/main/resources/messages/messages_en.yml): английская локализация
- [`messages/messages_ru.yml`](src/main/resources/messages/messages_ru.yml): русская локализация

## Основные команды

| Команда | Что делает                                                          |
| --- |---------------------------------------------------------------------|| |
| `/foxac alerts` | Включает и выключает уведомления о нарушениях                       |
| `/foxac suspicious <list\|top\|flagged>` | Показывает подозрительных игроков и онлайн-игроков с флагами        |
| `/foxac profile <player>` | Открывает профиль игрока                                            |
| `/foxac monitor <player>` | Показывает AI-данные игрока в реальном времени                      |
| `/foxac monitor add\|remove\|clear` | Отслеживает нескольких игроков сразу                                |
| `/foxac monitor output <type>` | Рисует монитор в action bar, боссбаре, сайдбаре, чате или таб-листе |
| `/foxac monitor settings` | Показывает и меняет настройки монитора                              |
| `/foxac view` | Переключает режим наблюдения за игроками                            |
| `/foxac logs [page]` | Показывает недавние нарушения                                       |
| `/foxac history <player> [page]` | Показывает историю нарушений игрока                                 |
| `/foxac stats` | Показывает статистику античита по серверу                           |
| `/foxac dc <start\|stop\|cancel\|status>` | Управляет сессиями сбора данных                                     |
| `/foxac reload` | Перезагружает конфигурацию FoxAC                                     |

Полный список команд доступен через `/foxac help`.

## Сборка из исходников

```bash
git clone https://github.com/korpys667/FoxAC.git
cd FoxAC
./gradlew shadowJar
```

Готовый jar появится в `build/libs/FoxAC-<version>.jar`.

## Помощь, баг-репорты и обсуждение

- Баг-репорты: [GitHub Issues](https://github.com/korpys667/FoxAC/issues)

При создании issue рекомендуется приложить:

- версию сервера
- версию Java
- версию плагина
- важные фрагменты конфига
- логи, stack trace и шаги воспроизведения

## Благодарности

У FoxAC собственная, независимо разработанная кодовая база. Тем не менее часть его кода адаптирована из open-source проекта [GrimAC](https://github.com/GrimAnticheat/Grim), и FoxAC опирается на идеи, разработанные GrimAC, DefineOutside и другими участниками проекта GrimAC - им полная признательность и благодарность за работу.

## Лицензия

FoxAC распространяется на условиях лицензии [GNU General Public License v3.0](LICENSE).

<img src="https://api.visitorbadge.io/api/visitors?path=foxac&label=&countColor=%23555555&style=flat&labelStyle=none" alt="" width="1" height="1">

