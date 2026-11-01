# Configuration and commands

Two files are created on first launch, in the `config/` folder:

- **`teamrewind-common.toml`**: **server** settings (shared health, reset, quest, difficulty, the Director, the replay…). On a dedicated server, the server's file is the one that counts.
- **`teamrewind-client.toml`**: **each player's** settings (display, volumes, effects, accessibility).

Edit them with the server stopped (or restart to reload). Missing options are added automatically with their default; invalid values fall back to the default.

**Contents**: [Server](#server-teamrewind-commontoml) · [Player](#player-teamrewind-clienttoml) · [Commands](#commands) · [Keys](#keys) · [Customizing the Director](#customizing-the-director) · [Regenerating sounds and textures](#regenerating-sounds-and-textures)

---

## Server (`teamrewind-common.toml`)

### `[reset]`: world wipe

| Option | Default | Effect |
|---|---|---|
| `enableWorldReset` | `true` | After the vote, the server stops and **deletes** the contents of the world folder. `false` = the vote just returns to the game. Needs an automatic restart (see the [server guide](server.md)). |
| `archiveOldWorld` | `false` | Moves the old world to `rewind-archive/` instead of deleting it. |
| `preservedFolders` | `["datapacks", "serverconfig"]` | World folders that are **never** deleted. |
| `restartCountdownSeconds` | `5` (0–60) | Countdown between the last vote and the stop. |
| `voteTimeoutSeconds` | `0` (0–3600) | Restarts by itself after this delay if not everyone voted. `0` = never. |

### `[respawn]`: coming back into the new world

| Option | Default | Effect |
|---|---|---|
| `waitForPlayers` | `true` | The new world stays frozen until all players are back, then everyone starts at the same time. |
| `waitTimeoutSeconds` | `90` (10–600) | Starts anyway after this delay if someone is missing. |

### `[health]`: shared health

| Option | Default | Effect |
|---|---|---|
| `enableSharedHealth` | `true` | This mod manages the shared health bar. **Set `false` if you keep another health-sync mod** (otherwise they fight). |
| `sharedMaxHealth` | `20.0` (2–200) | Shared bar HP (20 = 10 hearts). |
| `scaleRegenByPlayers` | `true` | **Natural** regeneration is divided by the number of players. No effect when it is off: golden apples and potions then heal their full value. |

### `[world]`: rules enforced on the world

| Option | Default | Effect |
|---|---|---|
| `rules` | `["naturalRegeneration=false"]` | Game rules (`/gamerule`) **reapplied at every server start and every new run**. Format `"name=value"`. Empty list `[]` = nothing enforced. An unknown rule is ignored (reported in the logs). |
| `difficulty` | `"hard"` | **Difficulty enforced** at every start and every run: `"peaceful"`, `"easy"`, `"normal"`, `"hard"`, or `""` to enforce nothing. Hard = the maximum of monsters, hitting harder. |
| `lockDifficulty` | `true` | If someone changes the difficulty in-game, it is **put back within 10 seconds**. `false` = enforced only at start and at each run. |

Example: `rules = ["naturalRegeneration=false", "doInsomnia=false", "playersSleepingPercentage=0"]`.

### `[quest]`: the Dragon quest

| Option | Default | Effect |
|---|---|---|
| `enabled` | `true` | Track the nine acts and grade relative to the Dragon. `false` = back to the old grading (conduct only), no objective or panel. |
| `endRunOnVictory` | `true` | When the Dragon dies, the run ends as a **victory** (cinematic, replay, final grade, vote). `false` = the team keeps playing; the run ends at its death, the victory counting in the grade. |
| `victoryDelaySeconds` | `12` (0–120) | Delay between the Dragon's death and the victory screen (time to watch it fall and collect the experience). |

### `[horror]`: scares (the "Fear Director")

| Option | Default | Effect |
|---|---|---|
| `enableScares` | `true` | `false` = no scares. **None deal damage.** |
| `scareMinSeconds` | `150` (20–3600) | Minimum delay between two scares for a player. |
| `scareMaxSeconds` | `420` (30–7200) | Maximum delay (the lower the health, the closer to the minimum). |
| `scareIntensity` | `2` (1–3) | `1` discreet (distant sounds), `2` normal, `3` nightmare (flashes, screams, longer darkness, jumpscare). |
| `scareDarkness` | `true` | Allows the Darkness effect (never triggered with a hostile monster within 24 blocks). |
| `scareFakeChat` | `true` | Allows fake `<???>` chat messages. |
| `scareSounds` | `true` | Allows sounds behind the player. |

The first scare never comes in the first minute of a run, and never the same one twice in a row.

### `[director]`: the Director character

| Option | Default | Effect |
|---|---|---|
| `enableDirector` | `true` | `false` = he says nothing at all. |
| `tutorial` | `true` | The 10-chapter tutorial. |
| `roasts` | `true` | Roasts, quest commentary and the end-of-run critique. |
| `frequency` | `2` (1–3) | `1` rare, `2` normal, `3` chatty: chance for an event to trigger a roast. |
| `roastGapSeconds` | `150` (30–3600) | Minimum delay between two roasts for the whole team. |
| `maxRoastsPerRun` | `8` (0–100) | Cap of roasts per run (excluding the tutorial, act comments and end-of-run critique). |

### `[stats]`

| Option | Default | Effect |
|---|---|---|
| `minRunSeconds` | `30` (0–600) | A shorter run (testing with `/rewind test`) is flagged "trial": visible in the history, excluded from rankings. |

### `[replay]`

| Option | Default | Effect |
|---|---|---|
| `replaySeconds` | `15` (5–60) | Replay length (seconds kept in memory before the death). |
| `recordRadius` | `64` (16–128) | Radius (blocks) around **each player** in which entities are recorded. |
| `endHoldSeconds` | `3` (0–20) | Pause on the last frame before the replay loops. |
| `maxReplayKilobytes` | `3072` (256–16384) | Maximum size (KB, compressed) sent to each player; beyond that, the start of the replay is shortened. |

---

## Player (`teamrewind-client.toml`)

| Section | Option | Default | Effect |
|---|---|---|---|
| *(root)* | `showHud` | `true` | Run tracker at the top left (the `G` key toggles it). |
| *(root)* | `showQuest` | `true` | Current-objective panel (the Dragon quest) under the run tracker. |
| `[audio]` | `uiVolume` | `1.0` (0–2) | UI sounds (`0` = mute). |
| `[audio]` | `ambienceVolume` | `0.45` (0–1) | Dread drone of the replay and stats (`0` = none). |
| `[audio]` | `heartbeatVolume` | `0.8` (0–1) | Heartbeat when health is low (`0` = none). |
| `[fx]` | `lowHealthEffects` | `true` | Red vignette, heartbeat and breathing when health is low. |
| `[fx]` | `lowHealthEffectSeconds` | `4.0` (0–60) | Time at full strength after a hit, then the effects **fade out** (only a faint, silent red edge remains). `0` = never turn on, `60` = almost never fade. |
| `[fx]` | `bloodOverlay` | `true` | Blood splashes on every hit. |
| `[fx]` | `screenShake` | `true` | Camera shake. |
| `[fx]` | `vhsNoise` | `true` | Snow, scanlines and "tracking" on the replay. |
| `[fx]` | `jumpscares` | `true` | Rare shock images in menus (at most one per quarter hour). |
| `[fx]` | `reduceFlashing` | `false` | **Accessibility**: turns off flashes, blinking, shake and jumpscares. |
| `[director]` | `popup` | `true` | The Director's pixel-art window (`false` = his lines only appear in the chat). |
| `[director]` | `chatCopy` | `true` | Keeps a copy of what he says in the chat. |
| `[director]` | `voiceVolume` | `0.9` (0–1.5) | Volume of his voice (`0` = mute). |

---

## Commands

| Command | Who | Effect |
|---|---|---|
| `/rewind vote` | everyone | Vote to restart. |
| `/rewind quest` | everyone | Shows quest progress in the chat (cleared acts, times, who; remaining acts and hints). |
| `/rewind director skip` | everyone | Ends the Director's tutorial for yourself. |
| `/rewind director again` | everyone | The Director restarts his story from the beginning, for yourself. |
| `/rewind test` | op (level 2) | Simulates the team's death, to test without dying. |
| `/rewind force` | op (level 2) | Forces the restart (an AFK player blocking the vote) or the start (waiting for a player). |
| `/rewind abort` | op (level 2) | Cancels replay / vote / wait and gives the game back to the players. |
| `/rewind quest complete <1-9>` | op (level 2) | Manually validates a quest act (test, or an undetected act), credited to the operator who types the command. Validating act IX ends the run as a victory. |
| `/rewind director test [0-9]` | op (level 2) | Plays a Director chapter right now (without touching progress) or, with no number, a random roast. |
| `/rewind resetstats` | op (level 3) | Erases the whole run history (useful after your tests). |
| `/rewind director reset` | op (level 3) | Everyone restarts the Director's story. |

## Keys

Rebindable in *Options → Controls → Team Rewind*.

| Key | Action |
|---|---|
| `H` | Statistics (anywhere) |
| `G` | Show / hide the run tracker |
| `K` | Vote |
| `V` (+`Shift`) | Replay: next (previous) filter |
| `C` (+`Shift`) | Replay: next (previous) player |
| `B` | Replay: speed |
| `R` | Replay: restart from the beginning |
| `Space`, `←`, `→` | Replay: play/pause, ±1 s (`Shift`: ±5 s) — fixed |

---

## Customizing the Director

All his lines are in the language files (`assets/teamrewind/lang/fr_fr.json`, `en_us.json`), keys `teamrewind.director.*`. A **resource pack** can replace or add to them, without recompiling.

- Each line is a **list of variants**: `key.0`, `key.1`, `key.2`… The mod picks one at random without repeating the last. Just add `key.N` with the next number. Numbers must follow without gaps.
- The text starts with a **mood tag** that sets the face and voice: `[c]` cold, `[m]` mocking, `[r]` furious, `[g]` delighted.
- `%1$s`, `%2$s`… are replaced by values (player name, time, grade…). To write a literal `%`, double it: `%%`.
- Key families: `ch0.1.0` to `ch9.3.0` (tutorial), `quest.<act>.N` (one comment per cleared act: `iron`, `diamond`, `nether`, `fortress`, `blaze`, `eye`, `stronghold`, `end`, `dragon`), `quest.next.N` and `quest.stall.N`, `roast.*` (roasts), `roast.end.*` (end-of-run critique, including `victory`, `q0`–`q3`).
- Quest names and hints are in `teamrewind.quest.<act>` and `teamrewind.quest.<act>.hint`.
- The portrait comes from `tools/gen_director_art.py` (24 × 30 pixels, 3 mouths).

## Regenerating sounds and textures

All assets are **generated by scripts** (no external files): `tools/gen_sounds.py` (numpy, scipy and ffmpeg), `tools/gen_textures.py` and `tools/gen_director_art.py` (Pillow, numpy). The generated files are already included; rerun a script only if you want to change them. `gen_sounds.py --only name1,name2` regenerates only the requested sounds.
