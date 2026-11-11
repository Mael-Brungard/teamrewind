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
| `startCountdownSeconds` | `3` (0–10) | Once everyone is back, a **countdown** (title, bar and sound) comes before the start. `0` = immediate start. |
| `waitRadius` | `24` (8–128) | While waiting, players (spectators) cannot get farther than this many blocks from the starting point (6 blocks during the countdown). |
| `spawnProtectionSeconds` | `6` (0–60) | After the start, **fall and suffocation** damage is ignored for this long (other damage is normal). |

At the start, every player is placed on a **safe spot** near the world spawn (solid floor, no water, lava or fire, room for the head), spread around a circle so nobody is stacked.

### `[phone]`: the phone

Team Rewind's own phone (the `teamrewind:phone` item). Calls have voice if **Simple Voice Chat** is installed on the server and on the players' side.

| Option | Default | Role |
|---|---|---|
| `enabled` | `true` | The phone exists. `false` = no phone at all (no item, no key). |
| `required` | `true` | Every player **always** has a phone: given on arrival, handed back (same number) 10 seconds after it is lost. |
| `keepAcrossResets` | `true` | Numbers, contacts, groups, conversations, photos and voice messages are **kept** from one run to the next (`teamrewind/phone/`, outside the world). `false` = everything starts from scratch on every reset (numbers stay assigned at first login). |
| `calls` | `true` | Allows calls (ring + voice). |
| `groups` | `true` | Allows group chats (and group calls). |
| `photos` | `true` | Allows the camera, the gallery and sending photos. |
| `voiceMessages` | `true` | Allows voice messages. |
| `callVoiceMode` | `1` (0–2) | Voice when a call is answered: `0` closed, `1` discreet, `2` open. Anyone can change it during the call. |
| `ringSeconds` | `30` (5–120) | How long it rings before the call is missed. |
| `groupMaxMembers` | `12` (2–40) | Maximum group size. |
| `maxPhotos` | `100` (5–1000) | Photos kept per player (the oldest, except favorites, disappear). |
| `photoMaxKb` | `300` (50–900) | Maximum size of a photo sent to the server. |
| `voiceMessageMaxSeconds` | `20` (3–60) | Maximum length of a voice message. |
| `useCrazyPhone` | `false` | **Old mode**: use the CrazyPhone mod instead (Team Rewind then only hands its phones back and keeps its data). Not recommended: remove CrazyPhone from the modpack. |

### `[rewards]`: the Director's handouts

| Option | Default | Effect |
|---|---|---|
| `enabled` | `true` | At each quest act and each completed experiment, **the player who accomplishes it** (and only them) gets a small reward: a stack of food or gold, a potion or a golden apple. |
| `amountPercent` | `100` (0–300) | Quantities as a percentage (`50` = half, `0` = no rewards). At least 1 of each item as long as it is not 0. |

### `[experiments]`: the Director's experiments (side quests)

| Option | Default | Effect |
|---|---|---|
| `enabled` | `true` | The Director offers side experiments **only when the team needs them** (hunger, wounds with nothing to heal, darkness without a torch), one at a time, for a small handout. |
| `firstDelayMinutes` | `8` (0–120) | Minutes of play before the Director starts watching the team's needs. |
| `gapMinutes` | `10` (0–120) | Minimum minutes of rest between the end of an experiment and the possible announcement of the next. |
| `perRun` | `5` (1–15) | Maximum number of experiments per run, drawn from the fifteen (a bit of each need). He often offers fewer. |
| `giveUpMinutes` | `25` (0–240) | Minutes after which the Director drops an experiment nobody completes (no reward). `0` = never. |

### `[compass]`: teammate compass

| Option | Default | Purpose |
|---|---|---|
| `enabled` | `true` | The server sends the position of living players (twice a second); everyone sees on their experience bar one colored dot per teammate showing their direction. `false` = no compass for anyone (no position is sent). |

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
| `enableDirector` | `true` | `false` = he says nothing at all (not even the guided tour). |
| `tutorial` | `true` | The discovery tips (welcome, healing rule, first replay, vote, rebirth), once per player. The `/rewind story` guided tour works even when this is off. |
| `roasts` | `true` | Roasts (low health, big hit, friendly fire, stalling), quest commentary and the end-of-run critique. |
| `frequency` | `2` (1–3) | `1` rare, `2` normal, `3` chatty: chance for an event to trigger a roast. |
| `roastGapSeconds` | `240` (30–3600) | Minimum delay between two roasts for the whole team. |
| `maxRoastsPerRun` | `5` (0–100) | Cap of roasts per run (excluding tips, act comments and the end-of-run critique). |

> These are the values of a fresh configuration: an existing `teamrewind-common.toml` keeps the old ones (150 s and 8 roasts in 0.6.0). Edit them by hand if you want a more discreet Director.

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
| *(root)* | `hudStyle` | `"minimal"` | `"minimal"` = one small discreet line (time, HP lost, grade) plus the current act; `"full"` = the old complete panel with one row per player. |
| *(root)* | `showQuest` | `true` | Shows the current objective (the Dragon quest) and the current experiment under the run tracker. |
| *(root)* | `showCompass` | `true` | Shows on the experience bar one small colored dot per teammate (their direction). Nothing else is displayed. |
| *(root)* | `language` | `"fr"` | Language of the mod's texts: `"fr"` (default), `"en"`, or `"auto"` to follow the game language (English for any language other than French). Minecraft's own text (item names, key names) stays in the game language. |
| `[audio]` | `uiVolume` | `1.0` (0–2) | UI sounds (`0` = mute). |
| `[audio]` | `ambienceVolume` | `0.45` (0–1) | Dread drone of the replay, the stats and the title screen (`0` = none). |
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
| `[title]` | `enabled` | `true` | Replaces Minecraft's title screen with Team Rewind's (`false` = the original screen). If another mod already replaced it, theirs is kept. |
| `[title]` | `packName` | `""` | The modpack's name, written under the logo. Empty = nothing. |
| `[title]` | `packVersion` | `""` | The modpack's version, written after its name. |
| `[title]` | `tagline` | `""` | Line under the logo. Empty = "One life. For all." (follows `language`). |
| `[title]` | `serverAddress` | `""` | The modpack server's address (`play.example.com` or `play.example.com:25566`). When set, it adds a **Join** button at the very top of the menu that connects directly. Empty = no button. |
| `[title]` | `serverName` | `""` | Name shown on that button. Empty = the address. |
| `[title]` | `hideRealms` | `true` | Hides the Minecraft Realms button. |
| `[title]` | `directorLines` | `true` | The Director talks on the title screen (greeting, remarks about the buttons). `false` = he just watches. |
| `[title]` | `ambience` | `true` | Replaces Minecraft's menu music with the mod's dread drone (volume: `ambienceVolume`). With `ambienceVolume = 0`, the original music stays. |

For a modpack: put `packName`, `packVersion` and `serverAddress` in the `config/teamrewind-client.toml` shipped with the pack, so players already have them filled in.

---

## Commands

| Command | Who | Effect |
|---|---|---|
| `/rewind vote` | everyone | Vote to restart. |
| `/rewind quest` | everyone | Shows quest progress in the chat (cleared acts, times, who; remaining acts and hints). |
| `/rewind story` | everyone | Starts the Director's **guided tour**: the concept and basics of the mod (≈ 2 min). |
| `/rewind story stop` | everyone | Shuts the Director up right now. |
| `/rewind director skip` | everyone | Turns off the Director's tips for yourself. |
| `/rewind director again` | everyone | Brings his tips back (welcome, healing, replay, vote, rebirth), for yourself. |
| `/rewind test` | op (level 2) | Simulates the team's death, to test without dying. |
| `/rewind force` | op (level 2) | Forces the restart (an AFK player blocking the vote) or the start (waiting for a player). |
| `/rewind abort` | op (level 2) | Cancels replay / vote / wait and gives the game back to the players. |
| `/rewind quest complete <1-9>` | op (level 2) | Manually validates a quest act (test, or an undetected act), credited to the operator who types the command. Validating act IX ends the run as a victory. |
| `/rewind story all` | op (level 2) | Starts the guided tour for the whole team. |
| `/rewind scare [players] [type]` | op (level 2) | **Sends a scare** to the targeted players (no target: to yourself, as a test). Types: `screamer` (default: shock image, scream behind you and a shake), `steps`, `knock`, `drag`, `musicbox`, `scream`, `whisper`, `chat`, `flicker`, `eyes`, `static`, `darkness`, `shake`, `random` (a small one at random). No damage. Examples: `/rewind scare` (you), `/rewind scare Steve` (a screamer for Steve), `/rewind scare @a eyes` (everyone). |
| `/rewind experiment` | op (level 2) | Shows the Director's current experiment and the ones to come. `/rewind experiment complete` validates it by hand (reward included), `/rewind experiment skip` skips it. |
| `/rewind director test [0-7]` | op (level 2) | Plays a tip right now (0 welcome, 2 healing, 5 replay, 6 vote, 7 rebirth) without touching progress or, with any other number or none, a random roast. |
| `/rewind resetstats` | op (level 3) | Erases the whole run history (useful after your tests). |
| `/rewind resetall confirm` | op (level 3) | **Complete reset**: erases every past run, restarts the current run at number 1 (fresh stats, quest and health bar), erases the Director's progress and restarts the guided tour for everyone. Irreversible; the world and inventories are untouched. Without `confirm` the command only prints a warning. |
| `/rewind director reset` | op (level 3) | Erases only the Director's progress (everyone gets their tips back). |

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
- Key families: `ch0`, `ch2a`, `ch2b`, `ch5`, `ch6`, `ch7` (tips), `story.*` (the guided tour: one sentence per key, in the order `intro`, `concept`, `health`, `heal.a`/`heal.b`, `quest`, `score`, `hud`, `scares`, `death`, `filters`, `vote`, `reborn`, `outro`), `quest.<act>.N` (the story step at each cleared act, and `quest.<act>.slow.N` when the team was too slow: `iron`, `diamond`, `nether`, `fortress`, `blaze`, `eye`, `stronghold`, `end`, `dragon`), `quest.next.N` and `quest.stall.N`, `roast.*` (roasts), `roast.end.*` (end-of-run critique, including `victory`, `q0`–`q3`).
- Quest names and hints are in `teamrewind.quest.<act>` and `teamrewind.quest.<act>.hint`.
- The portrait comes from `tools/gen_director_art.py` (24 × 30 pixels, 3 mouths).

## Regenerating sounds and textures

All assets are **generated by scripts** (no external files): `tools/gen_sounds.py` (numpy, scipy and ffmpeg), `tools/gen_textures.py` and `tools/gen_director_art.py` (Pillow, numpy), plus `tools/gen_server_icon.py` (the server-list icon, Pillow). The generated files are already included; rerun a script only if you want to change them. `gen_sounds.py --only name1,name2` regenerates only the requested sounds.
