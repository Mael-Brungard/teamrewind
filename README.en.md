# Team Rewind · *Forge 1.20.1*

> **One health bar for the whole team. One goal: kill the Ender Dragon. A mad doctor watching you fail.**

[🇫🇷 Français](README.md) · 🇬🇧 English

Team Rewind turns a co-op game into a **horror experience**: your health is shared, nature no longer heals you, the world is on **Hard**, and when the team dies the death is cancelled: everyone **watches the replay of the last seconds together**, then votes to wipe the world and start over. Every run is timed, **graded on its progress toward the Dragon**, and commented on by **the Director**, a pixel-art mad doctor who guides you… and despises you.

Built for horror modpacks and servers of friends (2 to 8 players), but usable anywhere: everything is configurable.

---

## What it does

| | |
|---|---|
| ❤️ **Shared health** | One heart for everyone. When one bleeds, all bleed. No natural regeneration: only **golden apples and potions** heal. |
| 🐉 **The Dragon quest** | Nine acts (iron → diamond → Nether → fortress → Blaze rod → Eye of Ender → stronghold → the End → **the Dragon**) tracked live. The current objective is on screen, and **the run's grade depends on it**. |
| 🏆 **S-to-F grades** | Each player and the team get a grade: progress toward the Dragon, pace, each player's conduct (health lost, friendly fire…). Fun awards: MVP, The Dud, The Traitor, The Pioneer, Dragon Slayer… |
| 🎬 **Shared replay** | On death, the server sends **the same video of the last 15 seconds** to everyone. Same second for all, shared pause/speed/seek, camera orbiting the player of your choice, **with their full body**. |
| 🔦 **Four useful filters** | **Clear**, **Night** (true night vision), **Threats** (monsters glow through walls + a counter), **Wounds** (every hit taken marked on the timeline, click to jump to it). |
| 🕯️ **Candle vote** | Everyone lights their candle: the world is **entirely wiped** (blocks, structures, Nether, End, inventories, advancements) and a new one starts when everybody is back. |
| 🧑‍⚕️ **The Director** | A pixel-art mad doctor in an old monitor: a discreet little bubble at the top right: `/rewind story` makes him tell the mod's concept (2 min), he announces every quest act, points out what's new and mocks your mistakes. Rare, never kind. |
| 🖥️ **Title screen** | The main menu becomes the Director's observation room: he emerges from the shadows, his eyes follow the mouse, the logo bleeds. **Configurable modpack name and "Join" button**, compatible with other mods' buttons. |
| ⏱️ **Safe start** | Once everyone is back: a 3-second countdown, then everyone is placed on a **safe spot** (no fall, no suffocation). While waiting, no exploring: players stay near the starting point. |
| 🎁 **Handouts and experiments** | At each quest act the Director throws a little help (one stack: apple, gold, potion) to **whoever cleared it**. And when the team is **in need** (hunger, wounds with nothing to heal, darkness without a torch), he pulls out a side **experiment** from fifteen: item combinations to gather (the autopsy, the laboratory), a costume to wear, the dark room, the tasting menu, Creepers, Endermen… The loot goes to whoever accomplishes it. The Director explains everything in the **Quests** tab (route of the acts, his need gauges, files, item checklists, rewards in slots). Useful, never enough. |
| 🧭 **Teammate compass** | On the experience bar, **one small colored dot per teammate** shows which way they are (even from far away, even behind you). Nothing else on screen; the bar keeps its role, and each player has the same color for everyone. |
| 📱 **Phone** | A **real phone in every player's inventory**, in the Director's colours (no screamers): fixed number, contacts, messages, groups, **photos**, **voice messages** and **calls with voice** (Simple Voice Chat). Everything is kept from one reset to the next. |
| 😱 **Horror** | VHS/graveyard art direction, blood on screen, a heartbeat when health is low (which **fades after a few seconds** so you can play), random scares **that never deal damage** (and `/rewind scare` to send one on demand), 48 synthesized sounds, death cinematic. |
| ♿ **Accessible** | "Reduce flashing" option (no flashes, shake or jumpscares), adjustable volumes, French and English text, everything configurable without touching code. |

> 📖 **New here?** Read the [player guide](docs/en/player.md) (10 minutes): it explains everything step by step.

---

## Install in 3 steps

> The mod must be installed **on the server AND on every player's game, in the same version.**

1. **Get the `.jar`** (`teamrewind-0.8.0.jar`): build it (free, nothing to install, through GitHub: see [Building](docs/en/server.md#building-the-jar)) or grab a published one.
2. **Put it in the `mods/` folder** of the server and of every player (Forge 1.20.1, version 47.x; tested with 47.4.8, Java 17).
3. **Launch.** The defaults are ready to play. In `server.properties`, leave `level-seed=` **empty** to get a different world every run.

Dedicated server with world reset: read the [server guide](docs/en/server.md) (restart script, Pterodactyl, safeguards). Singleplayer / LAN: everything works **except** the world wipe (the vote simply returns to the game).

---

## Keys (rebindable in *Options → Controls → Team Rewind*)

| Key | Action |
|---|---|
| `H` | Statistics: **Survival · Quest · Autopsy · Graveyard · Pantheon** |
| `G` | Show / hide the on-screen run tracker |
| `K` | Vote to restart |
| `V` | Replay: next filter (`Shift`+`V`: previous). Or click a filter in the bar |
| `C` | Replay: next followed player (`Shift`+`C`: previous) |
| `B` | Replay: speed (×0.25, ×0.5, ×1, ×2) |
| `R` | Replay: restart from the beginning |
| `Space` · `←` `→` | Replay: play/pause · ±1 s (`Shift`: ±5 s) |

Commands: `/rewind vote`, `/rewind quest`, `/rewind story`, `/rewind director skip|again`, and for operators `test`, `force`, `abort`, `resetstats`, `resetall confirm`… → [full list](docs/en/configuration.md#commands).

---

## Documentation

| For | Document |
|---|---|
| **Players** | [Player guide](docs/en/player.md): shared health, quest, grades, replay, filters, the Director |
| **Server admins** | [Server guide](docs/en/server.md): install, world reset, Pterodactyl, building, created files, **icon and description in the server list** |
| **Tuning everything** | [Configuration & commands](docs/en/configuration.md): every option, default and effect |
| **Troubleshooting** | [FAQ](docs/en/faq.md) |
| **History** | [CHANGELOG](CHANGELOG.en.md) |

---

## Compatibility and limits in brief

- Forge **1.20.1** (47.x), Java 17. Same mod version on the server **and** clients (the network protocol is checked on connect).
- Works with modpacks that keep the **vanilla advancements**: that is how the quest is tracked, with no data file to add. An undetected act can be validated by an operator with `/rewind quest complete <1-9>`.
- **Simple Voice Chat** (optional): gives the phone's calls a voice (server and players). Without it the rest of the phone works, calls ring but stay silent. **CrazyPhone is no longer needed** (remove it): see [Phones](docs/en/server.md#phones).
- If another mod synchronizes health, disable it or set `enableSharedHealth = false` (see the [FAQ](docs/en/faq.md)).
- Blocks are not replayed (the scenery is in its final state), nor are in-game particles/sounds. Details in the [player guide](docs/en/player.md#known-limits).

## License

MIT. All sounds and textures are generated by the scripts in `tools/`: no external assets, nothing to credit.
