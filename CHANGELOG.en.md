# Changelog

[🇫🇷 Français](CHANGELOG.md) · 🇬🇧 English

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
