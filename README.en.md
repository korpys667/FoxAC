<div align="center">
  <p>An AI-powered, free and open-source anti-cheat for Minecraft servers.</p>

  <p>
    <a href="README.en.md"><b>English</b></a>
    ·
    <a href="README.md">Русский</a>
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

## What FoxAC is

FoxAC is an open-source combat anti-cheat for Minecraft servers. An AI model checks the player's mouse movement and detects killaura and aim assist.

## Important before you install

FoxAC's AI check uses the official FoxAC API. Create an account at [foxac.fun](https://foxac.fun) to get access.

If API access is not available yet, disable the AI check for now.

## Requirements

- Java 17 or newer to run the plugin
- JDK 21 or newer if you want to build from source
- A Paper or Folia-based server

## Installation

1. Download the latest release from [GitHub Releases](https://github.com/korpys667/FoxAC/releases).
2. Place the main `FoxAC-<version>.jar` in the server `plugins/` directory.
3. Start the server once so FoxAC can generate its configuration files.
4. If needed, configure storage:
   - SQLite is the default
   - MySQL and MariaDB are also supported
5. If WorldGuard is installed, specific regions can be excluded from the AI check.
6. Restart the server or reload the FoxAC configuration.

## Configuration files

- [`config.yml`](src/main/resources/config.yml): AI, database, Redis and cross-server alerts, alerts, duplicate packet handling
- [`monitor.yml`](src/main/resources/monitor.yml): outputs, limits, themes and formatting for `/foxac monitor` and `/foxac view`
- [`punishments.yml`](src/main/resources/punishments.yml): punishment rules
- [`messages/messages_en.yml`](src/main/resources/messages/messages_en.yml): English messages
- [`messages/messages_ru.yml`](src/main/resources/messages/messages_ru.yml): Russian messages

## Main commands

| Command                                   | Purpose                                                                 |
|-------------------------------------------|-------------------------------------------------------------------------|                                      |                                    |
| `/foxac alerts`                           | Toggle violation alerts                                                 |
| `/foxac suspicious <list\|top\|flagged>`  | Review suspicious or previously flagged online players                  |
| `/foxac profile <player>`                 | Open a player's live profile                                            |
| `/foxac monitor <player>`                 | Watch AI data for one player in real time                               |
| `/foxac monitor add\|remove\|clear`       | Watch several players at once                                           |
| `/foxac monitor output <type>`            | Draw the monitor on the action bar, boss bar, sidebar, chat or tab list |
| `/foxac monitor settings`                 | Show and edit your monitor settings                                     |
| `/foxac view`                             | Toggle observation mode for nearby players                              |
| `/foxac logs [page]`                      | View recent violations                                                  |
| `/foxac history <player> [page]`          | View a player's stored violation history                                |
| `/foxac stats`                            | View server-side anti-cheat stats                                       |
| `/foxac dc <start\|stop\|cancel\|status>` | Manage labeled data collection sessions                                 |
| `/foxac reload`                           | Reload FoxAC configuration                                               |

For the full command list, use `/foxac help` in game.

## Building from source

```bash
git clone https://github.com/korpys667/FoxAC.git
cd FoxAC
./gradlew shadowJar
```

The main plugin jar lands in `build/libs/FoxAC-<version>.jar`.

## Help, bugs, and discussion

- Bug reports: [GitHub Issues](https://github.com/korpys667/FoxAC/issues)

Issue reports should include:

- server version
- Java version
- plugin version
- relevant config values
- logs, stack traces, and steps to reproduce

## Credits

FoxAC has its own, independently developed codebase. That said, some parts of its code are adapted from the open-source [GrimAC](https://github.com/GrimAnticheat/Grim) project, and FoxAC builds on ideas developed by GrimAC, DefineOutside, and other GrimAC contributors - full credit and thanks to them for their work.

## License

FoxAC is distributed under the terms of the [GNU General Public License v3.0](LICENSE).

<img src="https://api.visitorbadge.io/api/visitors?path=foxac&label=&countColor=%23555555&style=flat&labelStyle=none" alt="" width="1" height="1">

