# Player guide

*Everything you need to play with Team Rewind. About ten minutes of reading, or type `/rewind story` in-game: the Director explains it in two minutes, with contempt on top.*

**Contents**: [The idea](#the-idea) · [Shared health](#shared-health) · [The Dragon quest](#the-dragon-quest) · [Handouts](#the-directors-handouts) · [Experiments](#the-directors-experiments) · [The phone](#the-phone) · [Grades and awards](#grades-and-awards) · [Death and the replay](#death-and-the-replay) · [Filters](#replay-filters) · [The vote and the new world](#the-vote-and-the-new-world) · [Statistics](#statistics-h-key) · [The Director](#the-director) · [The title screen](#the-title-screen) · [Scares](#scares) · [Accessibility](#accessibility) · [Known limits](#known-limits)

---

## The idea

You play Minecraft as a team with **one goal: kill the Ender Dragon**. But:

- you share **a single health bar**;
- the world is on **Hard** (the maximum of monsters, hitting harder);
- your body **no longer heals by itself**;
- when the bar hits zero, **the whole team dies** and the game is judged.

Then you watch together how you died, you vote, the world is **wiped**, and you start again in a new world, trying to get further. Your grade depends on **how far you got toward the Dragon**, not just on how long you stayed alive.

---

## Shared health

- The health bar at the top of the screen is **the same for everyone**: a hit taken by one is taken by all, a heal benefits all.
- **Healing**: only **golden apples**, **potions** (Instant Health, Regeneration) and the like. Natural regeneration is off by default (see `[world] rules`).
- **Absorption** hearts (golden apple) stay personal.
- Friendly fire counts: hitting a teammate is held against you in the grade and the awards ("The Traitor").
- **When health is low** (below 45 %): the screen pulses red, a heart beats, breathing quickens. These effects are meant to pile on the pressure, not to get in your way: **they stay at full strength for about 4 seconds** after a hit or when health crosses the threshold, then **fade out over a few seconds** (only a faint, silent red edge remains). A new hit brings them back. Duration is configurable: `lowHealthEffectSeconds`.

---

## The Dragon quest

This is the **thread of the run**. Nine acts, in this suggested order, but the team may complete them in any order:

| Act | Goal | Detection | Points | Suggested time |
|---|---|---|---:|---:|
| **I** · Iron Age | Smelt iron ore | vanilla advancement `story/smelt_iron` | 6 | 10 min |
| **II** · Diamonds | Obtain a diamond | vanilla advancement `story/mine_diamond` | 9 | 22 min |
| **III** · The Nether | Enter the Nether | vanilla advancement `story/enter_the_nether` | 11 | 30 min |
| **IV** · Nether Fortress | Find a Nether Fortress | vanilla advancement `nether/find_fortress` | 9 | 40 min |
| **V** · Blaze Rod | Obtain a Blaze rod | vanilla advancement `nether/obtain_blaze_rod` | 11 | 50 min |
| **VI** · Eye of Ender | Hold an Eye of Ender | an Eye of Ender in a player's inventory | 9 | 60 min |
| **VII** · The Stronghold | Enter the stronghold | vanilla advancement `story/follow_ender_eye` | 10 | 70 min |
| **VIII** · The End | Enter the End | vanilla advancement `story/enter_the_end` | 12 | 80 min |
| **IX** · The Ender Dragon | **Kill the Dragon** | death of the Ender Dragon | 23 | 95 min |

*These are the base game's advancements (the "Story", "Nether" and "The End" tabs of the advancements screen): if you see them pop up in-game, the act is cleared.*

**How it works**

- **The team clears an act as soon as ONE of its players does.** That player is credited ("Pioneer").
- The server checks advancements **once per second**. No data file to install: it works with any modpack that keeps the vanilla advancements.
- An act **already done before the run** (for example if the world wasn't wiped, or a player joins with old progress) **doesn't count**. At every new run without a world wipe, the mod also revokes the quest advancements so they can be earned again.
- At each act: a **banner** crosses the screen (number, name, who, when), a message goes to the chat, and **the Director moves his story forward** (insults included) then announces the next one.
- On screen, the run tracker shows **the current act and how many acts are cleared** (can be hidden: `showQuest`); with `hudStyle = "full"`, a panel also details how to do it and the nine acts as pips. The **Quests** tab of the statistics (`H`) details everything: points, times, who did what, whether the team was on pace, and the Director's lore on each act.
- If the team stalls for a long time, the Director pushes it toward the next act (mockingly).
- **Victory**: when the Dragon dies, after a few seconds (to watch it fall and collect the experience), the run ends as a **victory**: golden cinematic, replay of the final moments, final grade, then the vote for a new world. You can also let the team keep playing (`endRunOnVictory = false`).

> **The Director is not a kind guide.** He tells you what to do, not that he's pleased.

---

## The Director's handouts

At each **quest act**, the Director throws a little something at **the player who cleared it** ("charity"): a single stack, not enough to equip the whole gang. It is up to them to share it, or not. It helps you hold on, it doesn't play for you: there is no natural regeneration, and nothing to replace it either.

| Act | Reward |
|---|---|
| **I** · Iron Age | 2 apples |
| **II** · Diamonds | 3 gold ingots |
| **III** · The Nether | fire resistance potion |
| **IV** · Nether Fortress | 2 apples |
| **V** · Blaze Rod | healing potion |
| **VI** · Eye of Ender | 1 golden apple |
| **VII** · The Stronghold | healing II potion |
| **VIII** · The End | 1 golden apple |
| **IX** · The Ender Dragon | nothing: the run is over |

*If your inventory is full the item drops at your feet. Quantities are set with `amountPercent` (`[rewards]` section).*

## The Director's experiments

The Director doesn't pester you for nothing: he only hands you an **experiment** (a small side mission) when you **really need one**. He watches three things:

| Need | When it triggers | What the experiment pays |
|---|---|---|
| **Hunger** | Someone's stomach is nearly empty (4 drumsticks or fewer) **and** the team has almost nothing to eat (5 food items or fewer in total) | food |
| **Wounds** | The health bar is half empty **and** nobody has a golden apple or a healing potion | a golden apple or a potion |
| **Darkness** | Someone is in complete darkness **and** nobody has a torch or a lantern | torches |

The need must last **15 seconds** in a row: a passing dip triggers nothing. The Director says it in one line ("you're hungry, I have an experiment"), then announces the experiment in the chat and on screen. If you are coping, he keeps quiet.

- **Rare**: the first one can only come after 8 minutes of play, there are at least 10 minutes between two, at most 5 per run, and **only one at a time**. An experiment nobody completes within 25 minutes is dropped by the Director (no reward) to move on to the next.
- **The loot goes to a single player**: whoever accomplishes the experiment (the author of the last act: the last monster, the item that completes the list, the costume wearer). For "The tasting menu", whoever swallows the last dish; for "The dark room", which the whole team does together, the Director draws lots. It is up to them to share.
- **Drawn at random**: each run picks from the fifteen, a bit of each need. Some only come after a quest act (no point asking for a potion before the Nether).
- Progress you **already had** before the run does not count. A discreet reminder shows up above the hotbar from time to time.

| Need | Experiment | To do | Reward | After act |
|---|---|---|---|---|
| Hunger | **Dreamless Sleep** | Sleep in a bed (at night, or in a thunderstorm) | 2 apples | |
| Hunger | **Reproduction** | Make a baby animal | 3 cooked porkchops | |
| Hunger | **Trade with the Livestock** | Trade with a villager | 4 bread | |
| Hunger | **The autopsy** | Gather, between you: rotten flesh, bone, string, gunpowder, spider eye | 4 cooked beef | |
| Hunger | **The tasting menu** | Eat 8 different foods, between you | 3 golden carrots | |
| Wounds | **Hostile Specimens** | Kill 10 monsters | 1 golden apple | |
| Wounds | **Damp squibs** | Kill 3 Creepers | healing potion | |
| Wounds | **Reflex Test** | Deflect an arrow with a shield | healing potion | I |
| Wounds | **Conditioning** | Enchant an item | 1 golden apple | II |
| Wounds | **The masked ball** | One player wears: carved pumpkin (head), leather tunic, golden leggings | regeneration potion | III |
| Wounds | **The tall ones** | Kill 2 Endermen | 1 golden apple | III |
| Wounds | **Amateur Chemistry** | Brew a potion | healing potion | V |
| Wounds | **The Zombie Doctor** | Cure a zombie villager | healing II potion | V |
| Wounds | **The laboratory** | Gather, between you: fermented spider eye, magma cream, glistering melon slice, golden carrot, Ghast tear | healing II potion | V |
| Darkness | **The dark room** | The whole team stays 45 seconds in complete darkness (the counter goes back if any of you touches the light) | 16 torches | |

Checklist experiments (the autopsy, the laboratory, the masked ball) tick **live**: the **Quests** tab (key `H`) shows what has already been gathered. `/rewind experiment` (op) shows where the Director is.

### The Quests tab

In the statistics (`H`, second tab). It is **shared by the whole team**: everyone sees the same thing, live, even those who join mid-run.

- **The route**, at the top: the nine quest acts, each shown by its item (iron ingot, diamond, flint and steel, nether bricks, blaze rod, Eye of Ender, portal frame, end stone, Dragon head) and laid on the points bar. Gold = cleared, pulsing = the current act, veiled = to come. Hover an item for details, click to open its file.
- **On the left**, the Director's **experiments** for this run: an icon, a name and progress (`3 / 10`, `2 / 5` items, who completed it). The ones he has not pulled out yet stay **sealed**. A pulsing dot on the *Quests* tab tells you an experiment is running.
- **Under that list, "Under watch"**: three gauges (**Hunger**, **Wounds**, **Darkness**) that rise while the team suffers from it. At 15 seconds, the Director may offer an experiment that answers it. Below: the cooldown before his next offer, or what he is doing ("He is watching you…"). So you see **why** an experiment shows up, and never without reason.
- **On the right**, the chosen file: the **Director explains it** letter by letter in front of his portrait (a click cuts him off), then the **objective**, the **checklist with the items** to gather (the next line to find blinks) or the progress bar, and the **reward in slots** (hover for the name, the number is the quantity). A **stamp** "COMPLETE", "DROPPED" or "CLEARED" marks closed files.
- **Keyboard**: `↑` `↓` browse the files, `Home` / `End` jump to the first / last, `Page Up` / `Page Down` scroll the text. `←` `→` or `1`-`5` switch tabs.

During the run, the **current experiment** is also shown under the run tracker (icon, name, checklist items or progress bar), and a **banner** slides down for a few seconds at the top of the screen when an experiment is offered, completed or abandoned. Turn the tracker off with `showQuest = false`.

## The teammate compass

To find each other without losing sight: on the **experience bar**, one **small colored dot per teammate** shows **which way they are** relative to your camera. The center of the bar is straight ahead; the edges are to the side. A paler dot stuck to an edge is **behind you**: turn that way. It works **even from very far away**, even out of sight.

- Each player has **their own color, the same for everyone** ("yellow is Alex"). It also shows up in the *Survival* tab (a dot on their head) and in the full tracker.
- **Nothing else is written on screen**: no names or distances in the middle of the screen, only the dots on the bar.
- The experience bar **keeps its role**: the dots sit on top of it, they do not replace it. Players in another dimension do not appear.
- Settings: `showCompass` (each player, see [configuration](configuration.md)); `[compass] enabled` on the server turns the compass off for everyone.

## The phone

The mod has **its own phone** (the *Phone* item: black, cracked, stained with blood). **Every player has one at all times**: the Director gives it on arrival and **hands it back** (same number) about ten seconds after you throw it, lose it in a chest or in lava. A phone only works for its owner.

**Open it**: `N` key (rebindable in *Options > Controls*) or right-click with the phone in hand. **Hang up**: `M` key.

### Your number
Seven digits, shown in the form `555-0123`. It is **fixed once and for all** to your account: it changes neither when a phone is handed back nor after a world reset. You'll find it on the home screen, in Settings and in *Contacts > Add*.

To add someone: *Contacts > Add*, then their **number or username**. **Contacts are mutual**: when you add someone, you also appear in their contacts (they are told if they're online), and they don't have to do anything. A number that doesn't exist is refused; every player who has logged in to the server since 0.8 (even in a previous run) can be reached.

### The apps

| App | What it does |
|---|---|
| **Messages** | Private and group conversations: text, emoji (☺ ♥ ★ …), **photos** (`+` button), **voice messages** (the mic on the right: one click to record, one click to send). Unread badges, a banner at the top of the screen when a message arrives. A small cross on your own messages deletes them. |
| **Contacts** | Your address book (100 contacts): favorites ★, rename, delete, message, call. Online contacts have a green dot. |
| **Phone** | The dial pad: type a number and call. Your favorites are listed below. |
| **Camera** | A full-screen viewfinder: you can still move and look around. **Right click**: photo of what you see. **Left click**: selfie (the camera turns around). **Wheel**: zoom. `Esc`: put the phone away. A white flash and the shutter click confirm the photo. |
| **Gallery** | Your photos (100 kept, the oldest disappear, **except favorites**): open full screen, ★ favorite, send to a conversation, delete. Photos received in messages can be viewed and saved too. |
| **Groups** | A group (up to 12 people): pick a name and your contacts. The creator is the administrator: they can add or remove members. Anyone can leave. The **Add N to contacts** button on the group page adds, in one go, every member who isn't in your contacts yet (and you in theirs). The group thread notes who joins, who leaves, missed calls and their duration. |
| **Settings** | Your number, an optional **4-digit code** to lock the phone, a reminder of the keys, the state of voice. |

### Calls
From a contact, the dial pad or a group: the other phone **rings** (eerie ringtone, banner at the top of the screen, `N` to answer, `M` to decline). With no answer after 30 seconds the call is missed and the conversation notes it.

- **One-to-one call**: it rings, they answer, you talk. `M` hangs up.
- **Group call**: the whole group rings. Anyone can **answer, decline, leave and come back** (*Join* button on the phone's home screen) as long as somebody is on the line.
- **Voice goes through Simple Voice Chat**: when the call starts, each participant is placed in a hidden voice channel. If the mod is missing from the server, the call rings but nobody can hear anybody (a message says so).
- **Three voice types**, switchable during the call (tap the *Voice* card): **closed** (only participants hear each other, you no longer hear the world around you), **discreet** (only participants hear you, you also hear whoever is near you) and **open** (whoever is near you hears the conversation). The default is set by the server.

A player already on a call is "busy". A call ends by itself when only one person is left on the line (and nothing is ringing any more), or when the server stops.

### What is kept
Everything is stored **outside the world**: numbers, contacts, conversations, groups, photos and voice messages **survive resets** (unless the server turns that off: `[phone] keepAcrossResets`).

---

## Grades and awards

Each run gets a **team grade**, and each player an **individual grade**, from **S to F** (S ≥ 90 · A ≥ 80 · B ≥ 70 · C ≥ 60 · D ≥ 50 · E ≥ 35 · F below).

**Quest score Q (out of 100)**: 92 % of the points of the cleared acts + up to 8 points of **pace** (each act cleared within the suggested time gives its full bonus, slower gives less).

**A player's conduct C (out of 100)**: how they played, whatever the progress.

| | Points |
|---|---|
| base | 55 |
| run length | + 1 per minute (max 15) |
| their share of the health lost | from −35 to +25 (fair share = 0; untouched = +25) |
| damage dealt to teammates | −2 per HP (max −20) |
| taking the fatal blow | −8 |
| monsters killed | +0.4 each (max 10) |
| damage dealt to monsters | +1 per 25 HP (max 8) |
| distance travelled | +1 per 800 blocks (max 5) |

**Final grade**

- **Player** = 50 % Q + 35 % C + up to 15 points for **their share of the acts achieved** (whoever moved the quest forward is rewarded).
- **Team** = 60 % Q + 40 % (average of the Cs + up to 5 points for the longest streak without any damage).

Consequences: dying fast without achieving anything gives an **F/E** whatever the conduct; killing the Dragon cleanly gives an **S**; a run that merely survives without progressing stays low. During the first 4 minutes with no act cleared, the live grade shows **?** (too early to judge).

Runs from before version 0.6 keep their old formula (conduct only) in the history.

**Awards** (one per category, hover the icon in the Autopsy for the description): MVP · The Dud · The Punching Bag (most damage taken) · The Ghost (least) · The Traitor (friendly fire) · The Hunter · The Miner · The Explorer · Finishing Blow · The Stuntman (falls) · The Toast (fire) · The Kamikaze (explosions) · **The Pioneer** (most act points) · **Dragon Slayer** (final blow on the Dragon). Comparison awards require at least 2 players.

---

## Death and the replay

When shared health reaches 0:

1. **The death is cancelled**: no death screen. Everyone becomes a **spectator**, monsters are **frozen**.
2. **Cinematic** (≈ 5 s, a click skips it): black screen, a flatlining ECG, a "TIME OF DEATH" stamp, the victim's name, an epitaph. (On victory: the heart keeps beating, a golden "DRAGON SLAIN" stamp.)
3. **Shared replay** of the **last 15 seconds** (configurable), recorded by the server: **all players watch the same video on the same second**. Anyone can pause, change speed or click the timeline: **everyone follows** (a notification says who did what).
4. Each player chooses **whom to follow**: a third-person camera orbiting the player (drag to rotate, scroll to zoom, no free camera). The player is shown **in full** (body, armor, held items).

### Replay controls

| | |
|---|---|
| Timeline at the bottom | click or drag: **everyone** jumps to that moment (the last mark is the death) |
| `Space` | play / pause |
| `←` / `→` | −1 s / +1 s (`Shift`: 5 s) |
| `B` | speed ×0.25 / ×0.5 / ×1 / ×2 |
| `R` | restart from the beginning |
| `C` / `Shift`+`C` | next / previous followed player (or click in the list at the top right) |
| `V` / `Shift`+`V` | next / previous filter (or click in the filter bar) |
| `K` | vote to restart |

---

## Replay filters

A bar is shown **right above the timeline**: on the left the key that changes filter (`V` by default), then the four filters. The active filter is red, and **the bar pulses at the start of every replay** to remind you it exists. Hover a filter to read what it does. Your choice is kept from one replay to the next during the game session.

| Filter | What it is for |
|---|---|
| **Clear** | A plain picture, no effect. The clearest for understanding. |
| **Night** | Light is amplified: you see what was hiding in the cave or the dead of night (a light green tint reminds you the filter is on). Drawn by the mod over the picture, so it **also works with shaders**. |
| **Threats** | **Hostile monsters glow through walls, with their name**, and a counter at the top tells **how many surrounded the followed player**: you see what killed you. |
| **Wounds** | **Every hit taken** by a player is marked by a tick on the timeline and listed on the left (time, who). **Click** a tick or a line: everyone jumps **one second before** the hit, to see where it came from. The last (fatal) hit has a skull. |

---

## The vote and the new world

1. During (and after) the replay, **everyone votes** to restart: button at the bottom, `K`, or `/rewind vote`. One **candle** per player lights up at each vote.
2. When **everyone** has voted: countdown (the screen reddens), then the server **stops, wipes the world and restarts** with a new one. The run history and your statistics are kept (outside the world folder).
3. Clients **reconnect by themselves** (for 4 minutes). The new world stays **frozen** until all players are back: while waiting you are a spectator and cannot stray from the starting point (24 blocks). Then a **3-second countdown** comes before the start, and everyone starts **at the same time** ("AWAKEN"), placed on a **safe spot**: no fall, no suffocating in a block (and both kinds of damage are ignored for the first 6 seconds).
4. You keep your **grades and your regrets**, not your huts.

The reset only works on a **dedicated server** (see the [server guide](server.md)). In singleplayer/LAN the vote simply returns to the game.

---

## Statistics (`H` key)

Available **everywhere**, including mid-game.

| Tab | Content |
|---|---|
| **Survival** | The live run: provisional grade, health lost per player and cause, healing, monsters killed, blocks mined, distance, hit-free streak. |
| **Quests** | The route of the nine acts, the Director's experiments, his watch (hunger, wounds, darkness) and one file per quest, explained by him, with item checklists, progress bars and rewards. |
| **Autopsy** | Recap of the last run: the grade scrolls then freezes (stamp), podium, awards. |
| **Graveyard** | The history: one tombstone per run, grade curve. |
| **Pantheon** | The overall ranking and records, as a tombstone podium. |

The on-screen tracker (`G` to show/hide) is **minimal and discreet**: one small line at the top left (time, HP lost, current grade) and, under it, the **current objective**; "−3.5 HP Alex" bubbles appear at each hit. The per-player detail is in the statistics (`H`). The old full panels come back with `hudStyle = "full"` (see [configuration](configuration.md)).

Hidden surprises exist in the stats screen: five quick clicks on the title skull, and the Konami code (`↑ ↑ ↓ ↓ ← → ← → B A`). See for yourself.

---

## The Director

**The Director** is a character: a **pixel-art mad doctor** who appears in a **small bubble** at the top right of the screen (translucent: it captures neither the mouse nor the keys, you keep playing). Each sentence is typed letter by letter with a babbling voice (rolling eyes, a mouth that opens, laughter), and is **copied to the chat** so you can reread it.

He is **trashy, foul-mouthed and rare**: when he speaks he insults, swears and mocks, no filter (**coarse language, not suitable for younger players**; `enableDirector = false` turns him off, a resource pack can rewrite his lines). He only speaks in three cases.

**1. The guided tour, on demand.** `/rewind story` makes him tell the concept and the basics of the mod in about a dozen sentences (around 2 minutes): the team and the Dragon, shared health, healing, the quest, grades, the run tracker, the scares, death and the replay, the filters, the vote, rebirth. Nothing interrupts the tour; `/rewind story stop` shuts him up. An operator can start it for the whole team with `/rewind story all`.

**2. Something new.** Each tip is said **only once per player** (progress is kept from world to world):

| When | What he says |
|---|---|
| 15 s after you arrive | the welcome, and the existence of `/rewind story` |
| the first time the team bleeds | the healing rule (golden apples, potions) |
| at your first death | the replay, cameras, **the filters** |
| during the vote | how to vote, the world about to be wiped |
| at the start of the next run | what you keep after a reset |

On top of that, at each **quest act cleared**, a step of his story followed by the announcement of the next act: the iron (the experiment begins), the diamonds, the Nether ("my backyard"), the fortress (the graveyard of his old test subjects), the Blaze, the Eye of Ender, the stronghold (the Dragon's basement), the End ("no way back"), and finally the Dragon's death, his masterpiece. One line per act, nine at most per run. If the team took more than 1.7 times the recommended time, the line is **even fouler**. His tips **never come mid-fight** (monster within 14 blocks or a hit taken in the last 8 s) and never within 45 s of each other. The keys he mentions are **the ones you configured**.

**3. A mistake.** To mock it: low or critical health, big hit (lines specific to falls, explosions, fire, arrows, drowning, monsters), **friendly fire**, a team that **stalls**, a laggard holding up the vote, and the **end-of-run** critique (grade, length, record, how far you got in the quest). By default: at least 4 minutes between two roasts for the whole team, at most 5 roasts per run, and an adjustable probability.

Annoyed? `/rewind director skip` turns off his tips for you; `/rewind director again` brings them back. On the client, `popup = false` keeps only the chat; `voiceVolume = 0` mutes his voice. His lines exist in French and English and can be changed with a resource pack (see [configuration](configuration.md#customizing-the-director)).

---

## The title screen

Minecraft's main menu is replaced by **the Director's observation room**: a black background that breathes, the mad doctor emerging from the shadows on the right, the **TEAM REWIND** logo that bleeds and now and then "rewinds" (◀◀), and a tape-style timestamp ticking at the top left.

- **The buttons** (Singleplayer, Multiplayer, Mods, Options, Quit) are lined up on the left. They do exactly what Minecraft's do; buttons added by other mods join the same column. The Realms button is hidden (`hideRealms` option).
- **The Director watches you**: his eyes follow the mouse, and when you leave it alone they wander. He greets you the first time it opens (differently in the middle of the night), drops a remark now and then, and comments on a button if you linger on it.
- **The light flickers**, and about every minute or two it cuts out for a second: when it comes back, he is closer. Turned off by `reduceFlashing` or by `jumpscares = false`.
- **Sound**: the dread drone replaces the soft menu music (`[title] ambience`, volume `ambienceVolume`).
- **Server button**: if `serverAddress` is set in the modpack's config, a **"Join …"** line appears at the very top of the menu and connects directly.

Everything is set in the `[title]` section of the client file ([configuration](configuration.md)), and `enabled = false` brings the original screen back. If another mod (or your modpack) already replaces the title screen, theirs is shown: Team Rewind only replaces Minecraft's original screen.

---

## Scares

To keep the fear alive, a "Fear Director" triggers **small random scares**, more frequent as health drops: footsteps and knocks behind you, a music box, scratching, flickering light, screen snow, **two red eyes** in the dark, whispers, fake `<???>` chat messages, the Warden's darkness.

**None deal damage** and none spawn monsters: they are sounds and screen effects. They never trigger in the first minute of a run, nor (for the darkness) when a hostile monster is nearby. Intensity from 1 (discreet) to 3 (nightmare), or disable entirely: see `[horror]`.

An operator can also trigger one **on demand**, on one player or the whole team: `/rewind scare Steve` (a real scare: shock image, scream behind you), `/rewind scare @a eyes`, etc. With no target the scare is for you (as a test). The list of types is in the [commands](configuration.md#commands).

---

## Accessibility

- **`reduceFlashing = true`** (client) turns off flashes, blinking, camera shake and jumpscares at once; each effect also has its own switch.
- Separate **volumes**: UI sounds, ambience, heartbeat, the Director's voice.
- **Low-health effects** adjustable in duration or disabled.
- **Text** in **French by default**, or English (client option `language`: `fr`, `en` or `auto` to follow the game language).
- The Director's lines are also in the **chat** (rereadable, copyable).
- Everything is **configurable without touching code**, on the server (`config/teamrewind-common.toml`) and for each player (`config/teamrewind-client.toml`).

---

## Known limits

- **Blocks are not replayed**: during the replay the scenery is in its final state. No in-game particles or sounds in the replay.
- A player on a horse or in a boat is replayed standing next to their mount.
- The server records entities within `recordRadius` blocks of a player (at most 600 per frame). Players are always recorded.
- On death, distant spectators (over 48 blocks away or in another dimension) are teleported to the place of death so the replay plays on the real scenery; `/rewind abort` puts them back.
- Non-living entities (arrows, items, TNT) keep moving server-side during the vote.
- The shared clock has a network offset of about one frame; position is resynchronized every 2 seconds.
- The Director only speaks to players who have the mod, and the tips advance **per player** (a newcomer gets the welcome).
- Stats only count online players: a player joining mid-run is added at that moment.
- The quest relies on **vanilla advancements**: a modpack that removes or alters them can prevent detection (see the [FAQ](faq.md#a-quest-act-isnt-validated)).
