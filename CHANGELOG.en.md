# Changelog

[🇫🇷 Français](CHANGELOG.md) · 🇬🇧 English

## 0.7.0 · "The Director's experiments"

**A clean start, phones that survive resets, scares on demand, and a Director who pays (a little) for his test subjects.**

- **A gentle start**: once everyone is back in the new world, a **3-second countdown** (big number, bar, sound) comes before the start. Everyone is then placed on a **safe spot** (solid floor, no water, lava or fire, room for the head) around the world spawn: no more multi-block falls or suffocating in rock. Fall and suffocation damage is also ignored for 6 seconds after the start. Settings: `startCountdownSeconds`, `spawnProtectionSeconds`.
- **No exploring while waiting**: spectators can no longer stray more than 24 blocks from the starting point (`waitRadius`), nor go up or down too far; the Director holds them back with a message. `/rewind force` while waiting starts the countdown.
- **CrazyPhone, mandatory and kept**: with the CrazyPhone mod installed, every player always has a phone in their inventory. If they lose it, the Director **hands it back with the same number** (at most 4 times per run). On a world reset, CrazyPhone's data (**numbers, contacts, groups, conversations, photos**) is copied before the wipe and put back into the new world. `[phone]` section, all of it can be turned off.
- **`/rewind scare [players] [type]`** (op): triggers a scare on demand on one player or the whole team. A real **screamer** by default (shock image, scream behind you, shake); twelve other types (steps, knocks, music box, eyes, darkness…) or `random`. No damage.
- **The Director's handouts**: at each quest act, every living player gets a little help (apples, gold ingots, fire resistance, healing or slow falling potions, golden apples). A few apples, a handful of gold, two golden apples over the whole quest: it helps you hold on, it doesn't replace natural regeneration. `[rewards]` section (`amountPercent` to tune it).
- **The Director's experiments** (side quests): eight missions offered one by one (sleep, breed a baby animal, trade, brew a potion, kill ten monsters, deflect an arrow with a shield, enchant, cure a zombie villager), each with its line of the story and a reward for the whole team. No time limit, in an order that changes every run (the simplest first). Progress already made before the run doesn't count. `[experiments]` section; `/rewind experiment` (op) to see, validate or skip them.
- Network protocol **7**: update the server and all players at the same time.
- Good to know: experiments in progress do not survive a server restart mid-run; `/rewind quest complete` and `/rewind experiment complete` also give the rewards; `/rewind resetall` does not touch phones ([how to start them over](docs/en/server.md#phones-crazyphone)).

## 0.6.3 · "The observation room"

**A horror title screen, and a place to put the modpack's name.**

- **New title screen**: Minecraft's main menu becomes the Director's observation room. A black background that breathes, the Director's portrait emerging from the shadows (his eyes follow the mouse), a "TEAM REWIND" logo that bleeds and rewinds, a tape timestamp, the buttons lined up as menu rows on the left, a light that flickers and now and then cuts out, and the dread drone in place of the menu music. Drawn without any extra texture.
- **The Director talks on the title screen**: a greeting (different in the middle of the night), occasional remarks, and a comment when you linger on a button. Same tone as the rest.
- **Made for modpacks**: a `[title]` section in the client file with the modpack's name and version under the logo, a tagline, and a **Join** button to the pack's server (`serverAddress`). Buttons added by other mods stay usable; if another mod already replaces the title screen, theirs stays. `enabled = false` brings the original screen back.
- Accessibility: `reduceFlashing` turns off the title screen's flicker, glitches and scares; `jumpscares = false` turns off the scare.
- Network unchanged (protocol 6): the server is not concerned.

## 0.6.2 · "The Director's a bastard"

- **The Director went trash**: all his lines (French and English) are rewritten with no filter: insults, swearing and horror-movie violence. **Coarse language**: `enableDirector = false` turns him off, a resource pack can rewrite his lines.
- **A story that follows the quest**: at each act cleared, a step of the tale (the iron and the experiment beginning, the Nether "my backyard", the fortress and his old test subjects, the Dragon's basement, the End with no way back, the death of his masterpiece), then the announcement of the next act. One line per act. If the team was too slow (more than 1.7 times the recommended time), an even fouler variant.
- The `/rewind story` guided tour, the tips, the roasts and the `/rewind director …` commands switch to the same tone.
- Documentation: how to **start over from zero with default settings** (which files to delete) in the FAQ.
- **Server list**: `server-config/` folder (64 × 64 `server-icon.png` with the Director's portrait, `server.properties` lines for the description, the slots and the online players), a `tools/motd.py` helper to write your description without fighting the `\u00A7`, and a section in the [server guide](docs/en/server.md#look-in-the-server-list). No change in the `.jar`.
- Protocol unchanged (6).

## 0.6.1 · "Lower profile"

**The mod gets more discreet, speaks French by default, and the Director tells his story on command.**

- **Night filter works with shaders**: it no longer uses the potion effect (ignored by shader packs); the mod brightens the replay picture itself.
- **Minimal run tracker**: one small discreet line at the top left (time, HP lost, current grade) plus the current quest act. The old full panel is back with `hudStyle = "full"`.
- **Smaller Director bubble**: small, translucent, top right (below effect icons), without the bloody frame or heart monitor, shorter texts displayed for less time. It captures nothing: you keep playing while he talks.
- **French by default**: new client option `language` (`fr`, `en` or `auto`). All the mod's text, including the server's chat messages, follows it.
- **A much rarer Director**: he now only speaks for something new (welcome, first injury, first replay, vote, rebirth, each quest act) or to mock a mistake (low health, big hit, friendly fire, stalling, end of run). Removed: survival milestones, the "shield / ghost" roast, welcome-back roast, lecture chapters (shared heart, register, shadows, pact, goal). New defaults: 240 s between roasts, 5 per run (existing configs keep their values).
- **`/rewind story`**: the Director's guided tour (concept and basics of the mod, ≈ 2 min, nothing interrupts it). `/rewind story stop` stops it, `/rewind story all` (op) starts it for everyone.
- **`/rewind resetall confirm`** (op, level 3): complete reset. Every past run is erased, the current run restarts at number 1, the Director's progress is erased and the guided tour starts over. Without `confirm`, only a warning.
- Compatible with protocol 6 (0.6.0 and 0.6.1 can connect), but update everyone to see the new features.

## 0.6.0 · "The only goal"

**Every run finally has a goal: kill the Ender Dragon.**

- **Dragon quest**: nine acts tracked for the whole team (iron, diamond, Nether, Nether Fortress, Blaze rod, Eye of Ender, stronghold, the End, the Dragon), detected through vanilla advancements (no data files to install). On-screen objective panel, a banner at each act, a chat message, a new **Quest** tab in the stats (`H`), and the `/rewind quest` command.
- **Grading relative to the Dragon**: a run's grade depends on its progress (60 % for the team, 50 % for a player), pace and conduct. The live grade shows "?" for the first 4 minutes. New awards: **The Pioneer** and **Dragon Slayer**. Older runs keep their formula.
- **Victory**: killing the Dragon ends the run as a victory (golden cinematic, replay, final grade, vote). Configurable (`endRunOnVictory`).
- **The Director guides the quest**: new chapter "III · The only goal" (the tutorial is now 10 chapters), a comment at each act followed by the next objective, nudges when the team stalls, and an end-of-run critique that says how far you got.
- **Hard difficulty enforced** when the world is created and at every run (`[world] difficulty`, `lockDifficulty`).
- **Low-health effects fade out**: heartbeat, breathing and vignette stay at full strength for ≈ 4 s then fade (a faint red edge remains); a new hit brings them back. Option `lowHealthEffectSeconds`.
- **Replay filters rebuilt, each with a real purpose**: *Clear*, *Night* (true night vision), *Threats* (monsters glow through walls with their name + a counter), *Wounds* (every hit marked on the timeline and listed, click to jump to it). A filter bar above the timeline that pulses at the start of the replay, tooltips, `Shift`+`V` to go back. The old decorative filters (VHS, Blood, Ash) are gone.
- **Replay: players are shown with their full body** (only the head was visible before).
- **Menu-close sound** replaced (the old one sounded like a fart); new sounds for quest acts and filter changes (40 sounds in total).
- **Complete documentation** (FR + EN): player guide, server guide, configuration, FAQ.
- **Network protocol 6**: update the server **and** every client at the same time.
- New options: server `[quest]` (`enabled`, `endRunOnVictory`, `victoryDelaySeconds`), `[world]` (`difficulty`, `lockDifficulty`); client `showQuest`, `lowHealthEffectSeconds`. New command `/rewind quest [complete N]`; `/rewind director test` accepts 0–9.

## 0.5.0 · "The Director"

- The Director becomes a **character**: a pixel-art mad doctor in a surveillance monitor, babbling voice, a 9-chapter horror tutorial, roasts and a critique of the scoreboard.
- New `[director]` options (server and client), `/rewind director …` commands, 4 new sounds (38 in total), `teamrewind/director.json` file.
- New protocol version.

## 0.4.1

- "Infinite" damage (`/kill`, the void) fixed: only health actually lost is counted. Older runs repaired automatically. Numbers capped at 9999.9 in the UI.

## 0.4.0 · "Horror Edition"

- Complete visual overhaul (VHS/graveyard), UI sounds, death cinematic, camera filters, voting candles, blood on screen, heartbeat, scares, hidden surprises, "reduce flashing" option. The replay starts ≈ 5 s after the death.

## 0.3.1

- HUD fixed; natural regeneration disabled on every new world (`[world] rules`); GitHub workflow independent of `gradle-wrapper.jar`.
