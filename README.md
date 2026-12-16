# Awakened

A Solo Leveling inspired RPG system for Fabric servers on Minecraft 26.3.

Players awaken as hunters, level up, spend stat and skill points, clear gates and dungeons, survive the blood moon, collect gear sets and enchantments, and bring 3D anime companions along. Everything runs on the server: vanilla clients can join and play. An optional client mod adds keybinds, a set HUD and the companion models.

![Awakening](docs/screenshots/awakening.jpg)

## Features

- **The System**: levels, ranks (F to S and beyond), stat points, titles, jobs, daily quests, a side HUD and a chest-style status menu.
- **Gates and dungeons**: gates spawn around players with a rank, a theme and a layout. Enter alone or as a group, with gear score checks, lives, a timer and a boss at the end. Red gates, timed gates, trial gates, expeditions and puzzle rooms.
- **Skills**: active and passive skills with mana, unlocked with skill points.
- **Blood moon**: every few nights the sky turns red, extra monsters spawn, night bosses roam and loot is doubled.
- **Gear**: rarities from common to primordial, gear score, set bonuses, a forge, an armory and custom enchantments.
- **Shadows**: raise defeated enemies as shadow soldiers.
- **Companions**: four animated 3D companions (Kohaku, Akane, Luna, Hana) that follow and help you.
- **Kagerou**: a sky event where a challenger opens the heavens and fights the final boss.
- **Own dimensions**: a dungeon world, a hell and a hive realm.
- **Languages**: English by default. German is built in as well (see `system.language`).

## Screenshots

| | |
|---|---|
| ![Gate](docs/screenshots/gate.jpg) | ![Gate dialog](docs/screenshots/gate-dialog.jpg) |
| ![Dungeon](docs/screenshots/dungeon.jpg) | ![Status menu](docs/screenshots/status-menu.jpg) |
| ![Skills](docs/screenshots/skills.jpg) | ![Companion](docs/screenshots/companion.jpg) |

## Install

### Server

1. Install the Fabric server for Minecraft 26.3 (loader 0.20 or newer) and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Put `awakened-<version>.jar` from the [Releases](../../releases) page into `mods/`.
3. Start the server once. The config is written to `config/awakened.json`.

### Resource pack (models, textures, companions)

The pack is offered to players by the server, so they get it automatically when they join.

1. Download `awakened-<hash>.zip` from the same release. Keep the file name as it is: the mod checks it.
2. Put it on any web host that serves files directly, or simply use the release itself.
3. Set `pack.base` in `config/awakened.json` to the folder URL, for example the release download folder of this repository: `https://github.com/<owner>/awakened/releases/download/v1.0.0/`
4. Restart. Players who accept the pack see the custom models. Players who decline still play with vanilla look.

### Client mod (optional)

Put `awakened-client-<version>.jar` into the client's `mods/` folder together with Fabric API. It adds:

- keybinds for status, menu and skills (Options > Controls),
- the set HUD and the glide pose,
- the 3D companion models.

## Commands

Player commands (most have an English and a German name):

| Command | What it does |
|---|---|
| `/status`, `/menu` | Status and main menu |
| `/skill` | Skills |
| `/gate` | List open gates |
| `/collect` | Collect stored loot |
| `/equipment`, `/armory`, `/forge`, `/enchanter` | Gear |
| `/shadows`, `/arise` | Shadow soldiers |
| `/buddy` | Companions |
| `/leaderboard`, `/season`, `/weekly`, `/chronicle` | Progress and rankings |
| `/handbook`, `/tutorial` | Help and guided tutorial |

Admin commands (permission level 2): `/gate spawn <rank> [kind] [theme] [layout]`, `/gate close`, `/bloodmoon start|stop|status`, `/fsboss`, `/fa ...`, `/buddy admin alle`.

## Config

`config/awakened.json`, the most useful entries:

| Key | Default | Meaning |
|---|---|---|
| `system.language` | `en` | `en` everyone English, `auto` German for German clients and English for the rest, `de` everyone German |
| `system.xpMultiplier` | `1.0` | XP multiplier |
| `gates.*` | | Spawn rate, ranks, lives, puzzles, captains |
| `pack.enabled` / `pack.base` | `true` / empty | Resource pack offer, see above |
| `bloodMoon.everyNights` | `7` | Blood moon cycle |
| `bosses.kagerouSkin` | empty | Player name whose skin Kagerou wears, empty for the default skin |

## Building

Java 25 or newer.

```
./gradlew build                 # server mod -> build/libs
cd clientmod && ../gradlew build  # client mod -> clientmod/build/libs
python art/paket.py             # resource pack -> art/aus (needs Pillow)
```

## Notes

- Source comments and the original strings in the code are German. All player-facing text is translated on the fly through `src/main/resources/awakened_en.json`.
- This is a fan project inspired by Solo Leveling. It is not affiliated with the authors or publishers of Solo Leveling.

## License

[MIT](LICENSE)
