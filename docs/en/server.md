# Server guide

*For people who install and run a Team Rewind server.*

**Contents**: [Requirements](#requirements) · [Building the .jar](#building-the-jar) · [Installing](#installing) · [Panel hosts](#panel-hosts-pterodactyl-oragon-cloud) · [Server list look](#look-in-the-server-list) · [What the reset deletes](#what-the-reset-deletes-and-what-it-keeps) · [World rules](#world-rules) · [Game start](#game-start) · [Phones](#phones) · [Created files](#created-files) · [Other shared-health mods](#other-shared-health-mods) · [Updating](#updating)

---

## Requirements

- **Minecraft 1.20.1**, **Forge 47.x** (tested with 47.4.8), **Java 17**.
- The mod must be installed **on the server AND on every player's game, in the same version**: the network protocol is checked on connect (version 6 for 0.6.x; 0.5 or older cannot connect).
- A **dedicated server** if you want the automatic world wipe. In singleplayer / LAN everything works except the wipe: the vote simply returns to the game.

---

## Building the .jar

This repository contains the **source code**; the `.jar` is obtained by building. In both cases, first check `forge_version` in `gradle.properties` (it must match your server's Forge, for example `47.4.8`).

### Option A: with nothing to install (GitHub)

1. Create a GitHub repository (free, private if you want) and upload **the whole folder**, including the hidden `.github` folder.
2. Open the **Actions** tab: the "Build du mod" workflow starts by itself (otherwise *Run workflow*).
3. When it is green, open the run and download the **teamrewind-jar** artifact: a zip containing `teamrewind-0.8.0.jar`.
4. Red workflow? Open the log and copy the compile error.

### Option B: on your PC

Requirement: **JDK 17** (ForgeGradle 6 is only guaranteed with Java 17; if you have several Javas, point `JAVA_HOME` to 17).

```
./gradlew build            (Windows: gradlew.bat build)
```

The mod is in `build/libs/teamrewind-0.8.0.jar`. To develop: `./gradlew genEclipseRuns` or `genIntellijRuns`, then open the folder in your IDE.

---

## Installing

1. Copy the `.jar` into the server's `mods/` **and** every player's `mods/`.
2. In `server.properties`, leave `level-seed=` **empty** (a fixed seed would give the same world at every reset). `level-name` must remain the world folder's name (`world` by default).
3. **Server on your own machine**: copy `scripts/start-loop.sh` (Linux) or `scripts/start-loop.bat` (Windows) to the server root, open it, set your Forge version in `FORGE=`, and **start the server with this script**: it restarts the server when the mod asked for a reset.
4. First start: the mod creates `config/teamrewind-common.toml`; the defaults are fine for playing. See [Configuration](configuration.md).
5. Test: `/rewind test` (operator) simulates the team's death; vote; check that the server restarts into a new world. Then run `/rewind resetall confirm` (or `/rewind resetstats` for the history only) to erase that fake run and start clean.

### Panel hosts (Pterodactyl, Oragon Cloud…)

You do **not** use the loop script: the panel starts the server.

1. **Files** tab: upload the `.jar` into `mods/`, and set `level-seed=` empty in `server.properties`.
2. When the mod stops the server for the reset, the panel sees an unexpected stop and **restarts it by itself if crash detection is on** (Pterodactyl's default, but your host may have disabled it). Test with `/rewind test` then a vote: the server should restart by itself after a few seconds.
3. If it stays off, the world was wiped anyway: click **Start**. Clients retry the connection for 4 minutes. To automate, create in **Schedules** a task every minute (`* * * * *`) with the action "Send power action: Start": it does nothing while the server is running.
4. The `restart.flag` file created at the root stays there, harmless: it is only used by the loop script.

---

## Look in the server list

What your players see in **Multiplayer** before even connecting: an icon, a two-line description, the player slots and who is online. The [`server-config/`](../../server-config/) folder has everything ready to use: the icon, the `server.properties` lines and a mini guide.

| Element | Where it comes from |
|---|---|
| **Icon** | the `server-icon.png` file at the server root, **exactly 64 × 64 pixels** |
| **Description** | the `motd=` line of `server.properties`: two lines, colours allowed |
| **Slots** (`0/8`) and online players | `max-players` and `hide-online-players` |
| **Name** of the entry | the one **each player types** when adding the server: the server does not send it |
| Ping, version | automatic |

### In 4 steps

1. **Stop the server.** It keeps its settings in memory and may write them back over yours.
2. Upload `server-icon.png` next to `server.properties`, at the root (panel: **Files** tab, **Upload** button). The name must be exactly `server-icon.png`, lowercase: Linux is case-sensitive, and Windows may hide a `.png.png`.
3. Open `server.properties` and **replace only these lines** (the `#` comments are optional). Do not paste a whole file: you would lose your port, your whitelist, etc.

   ```
   motd=\u00A74\u00A7lTEAM REWIND \u00A7r\u00A78| \u00A7cOne life for all\n\u00A77One death, and everybody \u00A74starts over\u00A77.
   max-players=8
   hide-online-players=false
   enable-status=true
   ```

4. Start, then in Minecraft open **Multiplayer** and refresh the list. Your players see:

   > **TEAM REWIND** | One life for all  
   > One death, and everybody starts over.

The icon and the description are read **at startup**: any change needs a restart. The mod's reset does not touch these files (it only empties the world folder): the look survives every run.

### Changing the description

Easiest: on a PC with Python 3, `python3 tools/motd.py` builds the `motd=` line to paste.

```
python3 tools/motd.py horror                                     # the English default
python3 tools/motd.py director                                   # horror, director, plain (horreur, directeur, sobre in French)
python3 tools/motd.py "&4&lMy server" "&7My second line"         # your own text
```

Write colours with `&` (`&4` dark red, `&c` red, `&7` grey, `&8` dark grey, `&f` white, `&l` bold, `&r` reset; the other colours are listed in the script header). It converts everything that trips people up and measures each line: it must fit in **271 pixels**, about 45 characters, or it gets cut.

By hand, `server.properties` is read as ISO-8859-1: write special characters as escape sequences, or an accent shows up as "Ã©":

| You want | Write |
|---|---|
| a colour code (`§4`) | `\u00A74` |
| go to the 2nd line | `\n` |
| é è à ç ù ê | `\u00E9` `\u00E8` `\u00E0` `\u00E7` `\u00F9` `\u00EA` |

### A different icon

A PNG of **64 × 64 pixels**, not 63 and not 128: otherwise the console prints `Couldn't load server icon` and the list shows the default grey icon. `tools/gen_server_icon.py` (Pillow) redraws the supplied one, which reuses the Director's portrait.

### On the players' side

Each player picks the entry's name when adding the server: give them the name and address to type. If you ship a modpack, add the server once in the game and include the resulting `servers.dat` (game folder) in the pack; depending on the launcher it may replace the list of a player who already has one.

---

## What the reset deletes (and what it keeps)

It empties the world folder **except** `datapacks/` and `serverconfig/`. The rest of the server (`mods/`, `config/`, `ops.json`, whitelist…) is **never** touched. Safeguards refuse to delete anything if the folder is not a Minecraft world (a `level.dat` must exist) located inside the server folder.

Safety option: `archiveOldWorld = true` moves the old world to `rewind-archive/` instead of deleting it.

The **phone's** data lives in `teamrewind/phone/`, outside the world: a reset doesn't touch it (see [Phones](#phones)).

---

## World rules

A reset deletes `level.dat`: a new world would start with Minecraft's default rules. So the mod reapplies **at every server start and at the start of every run**:

- **The difficulty** (`[world]` section, `difficulty`): **`hard` by default** (the maximum of monsters, more damage). Values: `peaceful`, `easy`, `normal`, `hard`, or empty to enforce nothing. With `lockDifficulty = true` (default), if someone changes it in-game with `/difficulty`, it is **put back within 10 seconds**; set `false` to enforce it only at start and at each run.
- **Game rules** (`rules`): by default `["naturalRegeneration=false"]` (no natural regeneration: only golden apples and potions heal). Format `"name=value"`; you can add more (`"doInsomnia=false"`, `"playersSleepingPercentage=0"`…). An empty list `[]` enforces nothing. An unknown rule is reported in the logs (`[Team Rewind] Rule … refused`) and ignored.

These rules are set through the vanilla `/gamerule` and `/difficulty` commands.

---

## Game start

When all expected players are back in the new world (or after `waitTimeoutSeconds`, or `/rewind force`), the game does not start all at once:

1. **Waiting**: the world is frozen, players are spectators and **cannot stray** more than `waitRadius` blocks from the starting point (nor go up or down too far). If they try, they are brought back with a message above the hotbar.
2. **Countdown** of `startCountdownSeconds` seconds (3 by default): a big number on screen, a bar and a sound for everyone. Players are pulled in to 6 blocks from the starting point. `/rewind force` while waiting starts this countdown; a second time, it interrupts it and starts right away.
3. **Start**: everyone is placed on a **safe spot** (solid floor, no water, lava, fire or cactus, three free blocks above), spread around a circle around the world spawn. For `spawnProtectionSeconds` seconds, **fall and suffocation** damage is ignored.

If the world spawn is in an ocean or a cave, the mod spirals outwards for the nearest safe spot (up to 32 blocks); failing that it uses the spawn itself.

---

## Phones

Since 0.8, Team Rewind has **its own phone**: it no longer needs CrazyPhone (remove it from the modpack, or you'll have two phones).

**Where the data lives.** Everything is in `teamrewind/phone/` at the server root, **outside the world folder**: a reset does not erase it.

- `phone.json`: the accounts (one per player: number, code, contacts), the conversations and the groups.
- `photos/`: the photos (PNG).
- `voices/`: the voice messages.

Each player's **number** is drawn at first login and never changes again. A contact is only accepted if that number exists in this list: that is what lets you add, with no manipulation at all, a player who played in a previous run.

**Call voice** goes through **Simple Voice Chat** (optional, on the server **and** on the players' side). Each call creates a **non-persistent, hidden** voice group: it vanishes by itself when the last participant leaves. Without the mod, the phone works (messages, photos, contacts, ringing) but calls are silent. In the server's `voicechat-server.properties`, keep `enable_groups=true`.

**Commands** (`/rewind phone …`):

| Command | Role |
|---|---|
| `give <players>` (op 2) | Gives (or hands back, same number) a phone. |
| `list` (op 2) | Lists the registered numbers, with name and online state. |
| `delete <number>` (op 3) | Deletes an account (the player gets a new one, with a new number, at their next login). |
| `wipe` then `wipe confirm` (op 3) | Erases **all** phones: accounts, contacts, messages, photos and voice messages. |

**To reset phones on every reset**: `[phone] keepAcrossResets = false`. To do it once: `/rewind phone wipe confirm`, or stop the server and delete `teamrewind/phone/`.

**Migrating from CrazyPhone.** CrazyPhone's numbers and conversations are **not** carried over: players get a new number and have to add each other as contacts (once). The old version's `teamrewind/crazyphone/` folder can be deleted. To keep CrazyPhone anyway: `[phone] useCrazyPhone = true`, and the old behaviour (phone handed back, data kept) returns, without the new phone.

**Network.** Photos are uploaded in small chunks (300 KB limit by default, `photoMaxKb`) and voice messages are recorded in "telephone" quality (8 kHz, 20 s at most): traffic stays low.

---

## Created files

At the server root:

| File | Purpose |
|---|---|
| `teamrewind/history.json` | the run history (last 500), **outside the world folder**: a reset doesn't erase it |
| `teamrewind/current.json` | the current run (resumed automatically if the server restarts mid-run) |
| `teamrewind/director.json` | each player's progress in the Director's story |
| `teamrewind/phone/phone.json` | the phone accounts (numbers, contacts), the conversations and the groups |
| `teamrewind/phone/photos/`, `voices/` | the photos (PNG) and the voice messages |
| `restart.flag` | restart request, read and deleted by the loop script |
| `rewind-expected.txt` | players to wait for in the new world, read then deleted (ignored if older than 15 min) |
| `rewind-archive/` | (if `archiveOldWorld`) the old worlds |

Back up `teamrewind/` if you care about the history.

---

## Other shared-health mods

Team Rewind **replaces** a health-sync mod: remove the old one, or set `enableSharedHealth = false` here if you prefer to keep it (stats and grades still work, but healing isn't counted, and if the other mod syncs by dealing real damage to each player, it would be counted several times: test it).

The mod intercepts `LivingDeathEvent` at the highest priority: the death is cancelled before other mods see it. If another mod kills players differently (setting health to 0 directly), a safety net in the server tick detects it. As a last resort, call `RewindServer.trigger(player, damageSource)` from your mod.

---

## Updating

1. Stop the server. Replace the `.jar` in the `mods/` of the server **and of all players**.
2. Start: new options are added automatically to your config files (your values are kept).
3. The history stays readable: older runs keep their old grade (no quest); they are flagged as such in the Quests tab.

**0.5 → 0.6**: new protocol version (6). Update everyone at the same time. New config sections: `[quest]` and `difficulty`/`lockDifficulty` in `[world]` (server), `lowHealthEffectSeconds` and `showQuest` (client).

**0.6 → 0.7**: new protocol version (7). Update everyone at the same time. New options: `startCountdownSeconds`, `waitRadius`, `spawnProtectionSeconds` in `[respawn]`, and the `[phone]`, `[rewards]` and `[experiments]` sections (server). Experiments in progress do not survive a server restart mid-run: they start over.

**0.7.3 → 0.8.0**: new protocol version (10). **Update everyone at the same time** (server and players). New phone: remove **CrazyPhone** from the modpack, install **Simple Voice Chat** (server and players) if you want voice, and read [Phones](#phones). CrazyPhone's numbers are not carried over. New options in `[phone]` (`calls`, `groups`, `photos`, `voiceMessages`, `callVoiceMode`, `ringSeconds`, `groupMaxMembers`, `maxPhotos`, `photoMaxKb`, `voiceMessageMaxSeconds`, `useCrazyPhone`) and new keys (`N` phone, `M` hang up).

**0.7.2 → 0.7.3**: the protocol does not change (9); only the server needs the update. No new option: re-registering numbers in CrazyPhone's registry follows `[phone] keepAcrossResets`.

**0.7.1 → 0.7.2**: new protocol version (9). Update everyone at the same time. New `[compass]` section (server, `enabled`) and `showCompass` option (client). The server now sends the position of living players twice a second (turn it off with `[compass] enabled = false`).

**0.7.0 → 0.7.1**: new protocol version (8). Update everyone at the same time. New options in `[experiments]`: `perRun` and `giveUpMinutes`. The defaults of `firstDelayMinutes` (4 → 8) and `gapMinutes` (3 → 10) change, but **an existing config file keeps its old values**: edit them by hand (or delete `teamrewind-common.toml` to regenerate it) if you want the new ones.

---

## Quick troubleshooting

See the [FAQ](faq.md). For a failing build, the spots most likely to need adjusting on 1.20.1 are listed at the bottom of the FAQ.
