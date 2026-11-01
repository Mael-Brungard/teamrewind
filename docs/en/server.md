# Server guide

*For people who install and run a Team Rewind server.*

**Contents**: [Requirements](#requirements) · [Building the .jar](#building-the-jar) · [Installing](#installing) · [Panel hosts](#panel-hosts-pterodactyl-oragon-cloud) · [What the reset deletes](#what-the-reset-deletes-and-what-it-keeps) · [World rules](#world-rules) · [Created files](#created-files) · [Other shared-health mods](#other-shared-health-mods) · [Updating](#updating)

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
3. When it is green, open the run and download the **teamrewind-jar** artifact: a zip containing `teamrewind-0.6.2.jar`.
4. Red workflow? Open the log and copy the compile error.

### Option B: on your PC

Requirement: **JDK 17** (ForgeGradle 6 is only guaranteed with Java 17; if you have several Javas, point `JAVA_HOME` to 17).

```
./gradlew build            (Windows: gradlew.bat build)
```

The mod is in `build/libs/teamrewind-0.6.2.jar`. To develop: `./gradlew genEclipseRuns` or `genIntellijRuns`, then open the folder in your IDE.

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

## What the reset deletes (and what it keeps)

It empties the world folder **except** `datapacks/` and `serverconfig/`. The rest of the server (`mods/`, `config/`, `ops.json`, whitelist…) is **never** touched. Safeguards refuse to delete anything if the folder is not a Minecraft world (a `level.dat` must exist) located inside the server folder.

Safety option: `archiveOldWorld = true` moves the old world to `rewind-archive/` instead of deleting it.

---

## World rules

A reset deletes `level.dat`: a new world would start with Minecraft's default rules. So the mod reapplies **at every server start and at the start of every run**:

- **The difficulty** (`[world]` section, `difficulty`): **`hard` by default** (the maximum of monsters, more damage). Values: `peaceful`, `easy`, `normal`, `hard`, or empty to enforce nothing. With `lockDifficulty = true` (default), if someone changes it in-game with `/difficulty`, it is **put back within 10 seconds**; set `false` to enforce it only at start and at each run.
- **Game rules** (`rules`): by default `["naturalRegeneration=false"]` (no natural regeneration: only golden apples and potions heal). Format `"name=value"`; you can add more (`"doInsomnia=false"`, `"playersSleepingPercentage=0"`…). An empty list `[]` enforces nothing. An unknown rule is reported in the logs (`[Team Rewind] Rule … refused`) and ignored.

These rules are set through the vanilla `/gamerule` and `/difficulty` commands.

---

## Created files

At the server root:

| File | Purpose |
|---|---|
| `teamrewind/history.json` | the run history (last 500), **outside the world folder**: a reset doesn't erase it |
| `teamrewind/current.json` | the current run (resumed automatically if the server restarts mid-run) |
| `teamrewind/director.json` | each player's progress in the Director's story |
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
3. The history stays readable: older runs keep their old grade (no quest); they are flagged as such in the Quest tab.

**0.5 → 0.6**: new protocol version (6). Update everyone at the same time. New config sections: `[quest]` and `difficulty`/`lockDifficulty` in `[world]` (server), `lowHealthEffectSeconds` and `showQuest` (client).

---

## Quick troubleshooting

See the [FAQ](faq.md). For a failing build, the spots most likely to need adjusting on 1.20.1 are listed at the bottom of the FAQ.
