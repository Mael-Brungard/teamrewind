# FAQ and troubleshooting

**Contents**: [Connection](#connection-and-versions) · [World reset](#world-reset) · [Quest and grades](#quest-and-grades) · [Replay](#replay) · [Atmosphere and comfort](#atmosphere-and-comfort) · [Compatibility](#compatibility) · [Build fails](#build-fails)

---

## Connection and versions

### "Mod rejected" / can't connect
The server and **all** players must have **exactly the same version** of Team Rewind (the network protocol is checked). 0.6 can't connect with 0.5 or older. Replace the `.jar` everywhere.

### Is the mod required on players' side?
Yes: the server records and sends the replay, but each client displays it, with the interface, sounds and the Director.

---

## World reset

### After the vote, the server stops and doesn't come back
- **Loop script**: start the server with `scripts/start-loop.sh` / `.bat` (see the [server guide](server.md#installing)).
- **Panel host**: **crash detection** must be on for the panel to restart the server. Otherwise click *Start* (the world is already wiped) or create a scheduled "Start" task every minute. Clients retry the connection for 4 minutes.

### The world wasn't wiped
Check `enableWorldReset = true`, that the `world` folder (name = `level-name`) contains `level.dat` and is inside the server folder (safeguard), and that the server is **dedicated** (in singleplayer/LAN the reset is deliberately refused). The logs contain a `[Team Rewind]` message explaining the refusal.

### I want to keep a copy of the old world
`archiveOldWorld = true`: it is moved to `rewind-archive/`.

### New worlds always have the same seed
Leave `level-seed=` **empty** in `server.properties`.

### What is kept after a reset?
Statistics and history (`teamrewind/`), the Director's progress, your mods, configs, ops and whitelist, plus the world's `datapacks/` and `serverconfig/`. Everything else in the world (blocks, inventories, advancements…) is erased.

---

## Quest and grades

### A quest act isn't validated
The quest reads **vanilla advancements**. Possible causes:
1. A modpack or datapack **removes or alters** those advancements (for example "kill the Ender Dragon"). An operator can validate the act by hand: `/rewind quest complete <1-9>`.
2. The act was **already done before the run** by that player (world not wiped, player joined with old progress): it doesn't count, on purpose.
3. A gamerule or mod disabling advancements: see point 1.
4. Act VI (Eye of Ender) is detected **in a player's inventory** at the time of the check (once per second).

`/rewind quest` shows the exact state in the chat.

### I don't want a quest / Dragon-based grading
`[quest] enabled = false`: back to the old grading (conduct only), no objective panel. To keep the quest **without** ending the run when the Dragon dies: `endRunOnVictory = false`.

### Why does the live grade show "?"?
During the first 4 minutes, while no act is cleared, it is too early to judge.

### Why is my run an F when nobody died stupidly?
A large part of the grade (60 % for the team, 50 % for a player) comes from **progress toward the Dragon**. A very short run, or one that doesn't advance, stays low whatever the conduct. See [how the grade works](player.md#grades-and-awards).

### My old runs have odd grades?
Runs from before 0.6 keep their old formula (conduct only). They are flagged "no quest" in the Quest tab. `/rewind resetstats` starts from zero.

---

## Replay

### The replay shows only a head (or nothing)
Fixed in 0.6: players are replayed **in full**. If it happens again, report it with the exact mod version and any player-rendering mods (skins, animations).

### The replay is short / jumps
`replaySeconds` (5–60) sets the length; `maxReplayKilobytes` caps the size sent (if the replay exceeds it, its start is shortened). Raise `maxReplayKilobytes` if you play with many entities around each player.

### I don't see placed/broken blocks in the replay
Expected: blocks are not replayed, the scenery is in its final state.

### The "Threats" filter doesn't make monsters glow
They glow if they were **recorded** (within `recordRadius` blocks of a player) and hostile. A rendering mod that changes entity outlines can hide it.

### How do I change filter?
`V` key (`Shift`+`V`: previous) or click the bar above the timeline (it pulses at the start of the replay). See [the filters](player.md#replay-filters).

---

## Atmosphere and comfort

### The heartbeat and red screen last too long
They fade by themselves about 4 seconds after a hit. Set `lowHealthEffectSeconds` (0 = never turn on) or disable `lowHealthEffects`. `heartbeatVolume = 0` mutes the sound.

### The Director talks too much / I don't want the pop-up
`/rewind director skip` (ends the tutorial for you). Server side: `[director] frequency = 1`, `roasts = false`, `tutorial = false` or `enableDirector = false`. Client side: `popup = false` (chat only), `voiceVolume = 0`.

### The scares bother me
`[horror] enableScares = false`, or `scareIntensity = 1`. Client side, `reduceFlashing = true` removes flashes, shake and jumpscares. No scare deals damage.

### The difficulty always goes back to Hard
That's intended (`[world] difficulty = "hard"` with `lockDifficulty = true`). Set `lockDifficulty = false`, or `difficulty = ""` to enforce nothing.

### I want natural regeneration
Remove `"naturalRegeneration=false"` from `[world] rules`.

---

## Compatibility

### Another health-sync mod
Remove it, or set `[health] enableSharedHealth = false` (stats work but healing isn't counted, and damage may be counted several times).

### A mod that changes player death / totems / revive
Death is intercepted at the highest priority. A mod that sets health to 0 without a death event is caught by a safety net in the server tick. Workaround: call `RewindServer.trigger(player, source)`.

### A modpack that changes the Dragon or the End
If the Dragon is replaced by another entity, act IX isn't triggered by its death: use the vanilla advancement `end/kill_dragon` if the pack keeps it, or `/rewind quest complete 9`.

### Languages
French and English. Any other language shows English.

---

## Build fails

The project is built by the provided GitHub workflow. It was written without access to Forge's and Mojang's servers: the Java syntax is checked, but some calls depend on the exact 1.20.1 signatures. If an error appears, copy it: these places are the most likely to need a one-line adjustment.

- `client/ReplayPlayer.java`, `client/GhostPlayer.java`: `ClientLevel#putNonPlayerEntity`, `RemotePlayer#getPlayerInfo`, `LivingEntity#lerpTo` / `lerpHeadTo`, overriding `isSpectator()` / `isCreative()` (full body), `MobEffectInstance.INFINITE_DURATION` (Night filter), `SynchedEntityData.DataValue` (monster outline of the Threats filter).
- `client/OrbitCamera.java`: `Marker` as camera entity, `Options#setCameraType`.
- `client/Ui.java`, `client/Icons.java`, `client/Fx.java`: `PlayerInfo#getSkinLocation`, `GuiGraphics#blit` (11 parameters), `GuiGraphics#setColor`, scaled `GuiGraphics#renderItem`, `Axis.ZP`.
- `client/ReplayScreen.java`: `GuiGraphics#renderTooltip(Font, List<FormattedCharSequence>, int, int)`.
- `client/UiSound.java`: `AbstractTickableSoundInstance`, `SimpleSoundInstance#forUI`.
- `client/HorrorFx.java`: `ViewportEvent.ComputeCameraAngles`.
- `client/DirectorPopup.java`: `GuiGraphics#enableScissor`, `StringSplitter#splitLines`, `ChatComponent#addMessage`, `I18n#exists`, `Component#keybind`.
- `server/QuestTracker.java`: `ServerAdvancementManager#getAdvancement(ResourceLocation)`, `PlayerAdvancements#getOrStartProgress`, `LivingDeathEvent` on `EnderDragon`.
- `server/WorldRules.java`: running `/difficulty` and `/gamerule` through the dispatcher, `Level#getDifficulty`.
- `server/DirectorBrain.java`: `Level#getEntitiesOfClass`, `GameRules.RULE_NATURAL_REGENERATION`.
- `server/FearDirector.java`: `ClientboundSoundPacket` (8-parameter constructor).
- `server/RunTracker.java`: `DamageTypeTags.IS_FALL / IS_FIRE / IS_EXPLOSION / IS_PROJECTILE / IS_DROWNING`.
- `replay/ReplayData.java`: `SynchedEntityData.DataValue#write` / `#read`.

To build locally: JDK 17 is required (`JAVA_HOME`), then `./gradlew build`.
