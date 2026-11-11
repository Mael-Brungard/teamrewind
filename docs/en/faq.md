# FAQ and troubleshooting

**Contents**: [Connection](#connection-and-versions) · [World reset](#world-reset) · [Quest and grades](#quest-and-grades) · [Replay](#replay) · [Atmosphere and comfort](#atmosphere-and-comfort) · [Phone, rewards, experiments](#phone-rewards-and-experiments) · [Compatibility](#compatibility) · [Build fails](#build-fails)

---

## Connection and versions

### "Mod rejected" / can't connect
The server and **all** players must have **exactly the same version** of Team Rewind (the network protocol is checked). 0.7 can't connect with 0.6 or older. Replace the `.jar` everywhere.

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

### How do I start over from zero, with all default settings?
Stop the server (Pterodactyl: **Stop**), then in the file manager, at the server root, delete:

| Delete | Effect |
|---|---|
| `config/teamrewind-common.toml` | all **server** settings: the file is recreated with default values at the next start |
| the `teamrewind/` folder | run history (`history.json`), the current run (`current.json`), the Director's progress (`director.json`) and the phones (`phone/`: numbers, contacts, conversations, photos) |
| the world folder (`world` by default, the value of `level-name` in `server.properties`) | the world itself: a fresh one is generated |
| `restart.flag`, `rewind-expected.txt`, `rewind-archive/` | possible leftovers of a reset (they may not exist) |

Each player also deletes **`config/teamrewind-client.toml`** in their Minecraft instance folder (display, language, volumes, effects); for keys, *Options > Controls > Reset*.

**Do not delete**: `mods/`, `ops.json`, `whitelist.json`, `server.properties` (keep `level-seed=` empty).

**Without deleting anything**: `/rewind resetall confirm` erases every run and the Director's progress and restarts at number 1, but keeps your config files (and the world).

### What is kept after a reset?
Statistics and history (`teamrewind/`), the Director's progress, **the phones** (numbers, contacts, groups, conversations, photos: the `teamrewind/phone/` folder), your mods, configs, ops and whitelist, plus the world's `datapacks/` and `serverconfig/`. Everything else in the world (blocks, inventories, advancements…) is erased.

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
Runs from before 0.6 keep their old formula (conduct only). They are flagged "no quest" in the Quests tab. `/rewind resetstats` erases the history; `/rewind resetall confirm` really starts from zero (history, current run, Director progress) and restarts the guided tour.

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

### The Director talks too much / I don't want the bubble
Since 0.6.1 he is already discreet: something new or a mistake, never more than one roast every 4 minutes (5 per run). To silence him: `/rewind director skip` (ends his tips for you), or server side `[director] frequency = 1`, `roasts = false`, `tutorial = false`, `enableDirector = false`. Client side: `popup = false` (chat only), `voiceVolume = 0`. A `teamrewind-common.toml` created before 0.6.1 keeps the old settings (150 s, 8 roasts): edit `roastGapSeconds` and `maxRoastsPerRun`.

### How do I hear the explanation of the mod again?
`/rewind story`: the Director tells the concept and basics in two minutes. `/rewind story stop` interrupts him. An operator can start it for everyone with `/rewind story all`.

### The Night filter doesn't work with my shaders
Since 0.6.1 it no longer uses the potion effect (which shader packs ignore): the mod brightens the replay picture itself, with or without shaders.

### The scares bother me
`[horror] enableScares = false`, or `scareIntensity = 1`. Client side, `reduceFlashing = true` removes flashes, shake and jumpscares. No scare deals damage.

### I want Minecraft's normal title screen
In `teamrewind-client.toml`: `[title] enabled = false`. If another mod or the modpack already replaces the title screen, theirs is shown: Team Rewind only replaces Minecraft's original screen.

### How do I put the modpack's name and a "Join" button?
In the client config shipped with the modpack: `[title] packName = "My Modpack"`, `packVersion = "1.0"`, `serverAddress = "play.example.com"` and `serverName = "My Server"`. The button connects directly, without going through the Multiplayer list.

### The menu music is gone
That is intended: the dread drone replaces it. `[title] ambience = false` brings the original music back; with `[audio] ambienceVolume = 0`, nothing is replaced.

### The difficulty always goes back to Hard
That's intended (`[world] difficulty = "hard"` with `lockDifficulty = true`). Set `lockDifficulty = false`, or `difficulty = ""` to enforce nothing.

### I want natural regeneration
Remove `"naturalRegeneration=false"` from `[world] rules`.

---

## Phone, rewards and experiments

### Calls ring but nobody can hear anybody
Voice goes through **Simple Voice Chat**. Check:
1. The mod is installed **on the server and on every player's side**, and everyone is actually connected to voice chat (the microphone icon is not crossed out).
2. In the server's `voicechat-server.properties`: `enable_groups=true`.
3. In the console at startup: `Telephone : N comptes, voix Simple Voice Chat.` If it says `voix indisponible`, the mod wasn't detected.
4. During the call the phone shows the voice type: in **closed** mode only participants hear each other. Tap the *Voice* card to change it.
5. The "Voice not connected" message means the player's voice chat isn't connected: *Reconnect voice* in the call, or the voice chat key.

### I can't add a contact
The number (7 digits) or the username must exist **on this server**: the player must have logged in at least once since 0.8 (that's where their number is created). `/rewind phone list` shows every number. Old CrazyPhone numbers no longer exist.

### After the reset, the phones are brand new
Check `[phone] keepAcrossResets = true` (default). The data is in `teamrewind/phone/`: if that folder was deleted, or `/rewind phone wipe confirm` was run, everything started from scratch. **Back up** that folder along with `teamrewind/` if you change machines.

### A player has two phones, or none
The phone is handed back 10 seconds after it's lost; if it is found afterwards, the player has two (harmless). A phone that belongs to another player doesn't work. `/rewind phone give <player>` hands one back on demand, `[phone] required = false` stops handing them back.

### The phone camera doesn't work, or the photo is black
It takes the **game view** at the moment of the click. If a shader or rendering mod alters the final image, try without it. Photos over 300 KB are refused (`photoMaxKb`): the size is reduced automatically, but a very large screen may exceed the limit; raise it.

### The microphone (voice messages) doesn't work
The game records from the **system default microphone**. Check that it is allowed for Java/the launcher and that no other program is using it exclusively. Otherwise "Microphone unavailable" is shown.

### I want to keep CrazyPhone
`[phone] useCrazyPhone = true` on the server: Team Rewind stops giving its own phone and only hands back CrazyPhone ones (the old 0.7 behaviour). Not recommended.

### I don't want the mandatory phone
`[phone] required = false` (the phone is no longer handed back), or `enabled = false` to remove the phone. To turn off one feature only: `calls`, `groups`, `photos` or `voiceMessages`.

### The rewards are too generous (or not enough)
`[rewards] amountPercent`: `50` gives half, `150` gives half again, `0` turns every reward off. `[rewards] enabled = false` does too, `[experiments] enabled = false` removes only the experiments (act rewards stay). For fewer experiments: lower `[experiments] perRun` or lengthen `gapMinutes`.

### Why does the Director offer no experiment?
He only offers one when the team has been **in need** for 15 seconds in a row: someone is nearly starving **and** the team has 5 food items or fewer, or health is half empty **and** nobody has a golden apple or a healing potion, or someone is in complete darkness **and** nobody has a torch. He also waits 8 minutes of play after the run starts, 10 minutes after the last experiment, and never exceeds `perRun` per run. Some experiments wait for a quest act (see the table in the [player guide](player.md#the-directors-experiments)). Files not yet pulled out stay sealed in the Quests tab.

### An experiment is stuck or impossible
The Director drops it on his own (no reward) after `[experiments] giveUpMinutes` (25 by default; `0` = never). An operator can also skip it with `/rewind experiment skip` or validate it with `/rewind experiment complete`. An experiment whose vanilla advancement does not exist in the modpack is removed on its own. They do not survive a server restart mid-run: they start over.

### Who gets the reward of an act or an experiment?
A **single** player: whoever cleared the act, or accomplished the experiment (the last act; drawn by lot for the dark room). They share it if they want. `/rewind quest complete <n>` and `/rewind experiment complete` give it to whoever types the command, like a normal success: don't use them to "test" on a real server.

### Sending someone a scare
`/rewind scare` (op level 2): with no argument you get the "screamer" scare yourself (as a test). `/rewind scare Steve` sends it to Steve, `/rewind scare @a` to everyone, `/rewind scare @a eyes` for another type. The list of types is in the [commands](configuration.md#commands). With `reduceFlashing` or `jumpscares = false` (client), the player doesn't see the shock image but still hears the sound.

---

### What are the colored dots on the experience bar?
That is the **teammate compass**: one dot per player showing which way they are relative to your camera (center = ahead, edges = to the side or behind, pale dot = behind you). Each player has the same color for everyone. Details in the [player guide](player.md#the-teammate-compass).

### I don't want the compass
On your side: `showCompass = false` in `teamrewind-client.toml`. For everyone: `[compass] enabled = false` in the server's `teamrewind-common.toml` (no position is sent any more). The experience bar itself is never modified.

### I can't see a teammate on the compass
They are dead, spectating, alone in a different dimension than yours (Overworld / Nether / End), or you are alone: the compass only shows **living players in your dimension**.

## Compatibility

### Another health-sync mod
Remove it, or set `[health] enableSharedHealth = false` (stats work but healing isn't counted, and damage may be counted several times).

### A mod that changes player death / totems / revive
Death is intercepted at the highest priority. A mod that sets health to 0 without a death event is caught by a safety net in the server tick. Workaround: call `RewindServer.trigger(player, source)`.

### A modpack that changes the Dragon or the End
If the Dragon is replaced by another entity, act IX isn't triggered by its death: use the vanilla advancement `end/kill_dragon` if the pack keeps it, or `/rewind quest complete 9`.

### Languages
French (default) and English. The client option `language` chooses: `fr`, `en`, or `auto` to follow the game language (any language other than French then shows English). Texts the server sends to the chat follow this choice too, but not Minecraft's own sentences (item names, death messages, key names).

---

## Build fails

The project is built by the provided GitHub workflow. It was written without access to Forge's and Mojang's servers: the Java syntax is checked, but some calls depend on the exact 1.20.1 signatures. If an error appears, copy it: these places are the most likely to need a one-line adjustment.

- `client/ReplayPlayer.java`, `client/GhostPlayer.java`: `ClientLevel#putNonPlayerEntity`, `RemotePlayer#getPlayerInfo`, `LivingEntity#lerpTo` / `lerpHeadTo`, overriding `isSpectator()` / `isCreative()` (full body), `SynchedEntityData.DataValue` (monster outline of the Threats filter).
- `client/OrbitCamera.java`: `Marker` as camera entity, `Options#setCameraType`.
- `client/Ui.java`, `client/Icons.java`, `client/Fx.java`: `PlayerInfo#getSkinLocation`, `GuiGraphics#blit` (11 parameters), `GuiGraphics#setColor`, scaled `GuiGraphics#renderItem`, `Axis.ZP`, and the Night filter veil (`Fx#lift`: `RenderSystem#blendFunc(ONE_MINUS_DST_COLOR, ONE)`, `Tesselator`, `BufferUploader#drawWithShader`).
- `client/ReplayScreen.java`: `GuiGraphics#renderTooltip(Font, List<FormattedCharSequence>, int, int)`.
- `client/UiSound.java`: `AbstractTickableSoundInstance`, `SimpleSoundInstance#forUI`.
- `client/HorrorFx.java`: `ViewportEvent.ComputeCameraAngles`.
- `client/DirectorPopup.java`: `GuiGraphics#enableScissor`, `StringSplitter#splitLines`, `ChatComponent#addMessage`, `Component#keybind`.
- `client/Tr.java`, `client/ClientSetup.java`, `client/ClientEvents.java`: `ResourceManager#getResourceStack(ResourceLocation)`, `MutableComponent.create`, `TranslatableContents#getKey / #getArgs`, `RegisterClientReloadListenersEvent`, `ClientChatReceivedEvent#setMessage`.
- `client/HorrorTitleScreen.java`, `client/ClientEvents.java`: `ScreenEvent.Opening#setNewScreen`, subclassing `TitleScreen` (constructor `TitleScreen(boolean)`), `Button`'s protected constructor and `Button.DEFAULT_NARRATION`, `AbstractWidget#setX / #setY / #playDownSound`, the widgets' `width` / `height` fields, `ConnectScreen.startConnecting(Screen, Minecraft, ServerAddress, ServerData, boolean)`, `ServerData(String, String, boolean)`, `MusicManager#stopPlaying`.
- `server/QuestTracker.java`: `ServerAdvancementManager#getAdvancement(ResourceLocation)`, `PlayerAdvancements#getOrStartProgress`, `LivingDeathEvent` on `EnderDragon`.
- `server/WorldRules.java`: running `/difficulty` and `/gamerule` through the dispatcher, `Level#getDifficulty`.
- `server/DirectorBrain.java`: `Level#getEntitiesOfClass`, `GameRules.RULE_NATURAL_REGENERATION`.
- `server/FearDirector.java`: `ClientboundSoundPacket` (8-parameter constructor).
- `server/RunTracker.java`: `DamageTypeTags.IS_FALL / IS_FIRE / IS_EXPLOSION / IS_PROJECTILE / IS_DROWNING`.
- `replay/ReplayData.java`: `SynchedEntityData.DataValue#write` / `#read`.

- `server/SafeSpawn.java`, `server/RewindServer.java`: `ServerPlayer#teleportTo(ServerLevel, double, double, double, float, float)`, `ServerGamePacketListenerImpl#teleport(double, double, double, float, float)`, `Level#getHeight(Heightmap.Types, int, int)`, `BlockState#isFaceSturdy` / `#getCollisionShape`, `DamageSource#is(ResourceKey)` with `DamageTypes.FALL / IN_WALL / FLY_INTO_WALL`, `ClientboundSetSubtitleTextPacket`, `Component#empty`, `ServerAboutToStartEvent`.
- `server/PhoneKeeper.java`: `NbtIo#readCompressed(File)`, `CommandSourceStack#withPermission / #withSuppressedOutput`, `ServerPlayer#createCommandSourceStack`, `ForgeRegistries.ITEMS#containsKey`, `Commands#getDispatcher`, `MinecraftServer#overworld`, `SavedData#setDirty`, `CompoundTag#contains(String)`, `TagParser#parseTag`. CrazyPhone's registry is read by reflection: `PhoneRegistrySavedData#get(LevelAccessor)` / `#syncToAll(LevelAccessor)` and the public `phones` field.
- `client/Phone*.java`, `client/VoiceRec.java`, `client/PhoneAudio.java`, `phone/SvcPlugin.java`: **the whole phone, added in 0.8, has not yet been compiled against Minecraft**. The riskiest calls: OpenAL/LWJGL (`ALC11#alcCaptureOpenDevice` / `#alcCaptureSamples`, `AL10#alGenSources` / `#alBufferData` / `#alSourcePlay`), `NativeImage#read` / `#asByteArray` / `#getPixelRGBA` / `#setPixelRGBA`, `DynamicTexture`, `TextureManager#register(String, AbstractTexture)`, `Screenshot#takeScreenshot(RenderTarget)`, `RenderGuiEvent.Pre`, `InputEvent.InteractionKeyMappingTriggered`, `ViewportEvent`, `Item#appendHoverText`, `DeferredRegister<Item>`. Voice bridge: the `de.maxhenkel.voicechat.api` API (`Group.Builder`, `Group.Type`, `VoicechatServerApi#groupBuilder`, `VoicechatConnection#setGroup`).
- `server/Rewards.java`, `server/SideQuests.java`: `PotionUtils#setPotion / #getPotion`, `Potions` constants, `MutableComponent#append(String)`, `Inventory#add / #getItem / #getContainerSize`, `Entity#drop`, `PlayerAdvancements#getOrStartProgress`, `LivingEntityUseItemEvent.Finish#getItem`, `ItemStack#isEdible`, `FoodData#getFoodLevel`, `LevelReader#getMaxLocalRawBrightness(BlockPos)`, `LivingEntity#getItemBySlot`, `ForgeRegistries.ENTITY_TYPES / ITEMS#getKey`, `ServerLifecycleHooks#getCurrentServer`, `PacketDistributor.PLAYER`.
- `client/QuestTab.java`: `StringSplitter#splitLines(String, int, Style)`, `GuiGraphics#enableScissor / #disableScissor`.

To build locally: JDK 17 is required (`JAVA_HOME`), then `./gradlew build`.
