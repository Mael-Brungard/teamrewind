# FAQ et dépannage

**Sommaire** : [Connexion](#connexion-et-versions) · [Reset du monde](#reset-du-monde) · [Quête et notes](#quête-et-notes) · [Replay](#replay) · [Ambiance et confort](#ambiance-et-confort) · [Téléphone, récompenses, expériences](#téléphone-récompenses-et-expériences) · [Compatibilité](#compatibilité) · [Le build échoue](#le-build-échoue)

---

## Connexion et versions

### « Mod rejected » / impossible de se connecter
Le serveur et **tous** les joueurs doivent avoir **exactement la même version** de Team Rewind (le protocole réseau est vérifié). La 0.7 ne se connecte pas avec la 0.6 ou une version antérieure. Remplacez le `.jar` partout.

### Le mod est-il obligatoire chez les joueurs ?
Oui : le serveur enregistre et envoie le replay, mais chaque client l'affiche, avec l'interface, les sons et le Directeur.

---

## Reset du monde

### Après le vote, le serveur s'arrête et ne revient pas
- **Script de boucle** : lancez le serveur avec `scripts/start-loop.sh` / `.bat` (voir [guide serveur](serveur.md#installer)).
- **Hébergeur avec panel** : la **détection de crash** doit être active pour que le panel relance le serveur. Sinon, cliquez sur *Start* (le monde a déjà été vidé) ou créez une tâche planifiée « Start » chaque minute. Les clients retentent la connexion pendant 4 minutes.

### Le monde n'a pas été effacé
Vérifiez `enableWorldReset = true`, que le dossier `world` (nom = `level-name`) contient `level.dat` et se trouve dans le dossier du serveur (garde-fou), et que le serveur est **dédié** (en solo/LAN le reset est refusé volontairement). Les logs contiennent un message `[Team Rewind]` expliquant le refus.

### Je veux garder une copie de l'ancien monde
`archiveOldWorld = true` : il est déplacé dans `rewind-archive/`.

### Les nouveaux mondes ont toujours la même seed
Laissez `level-seed=` **vide** dans `server.properties`.

### Comment repartir de zéro, avec tous les réglages par défaut ?
Arrêtez le serveur (Pterodactyl : **Stop**), puis dans le gestionnaire de fichiers, à la racine du serveur, supprimez :

| À supprimer | Effet |
|---|---|
| `config/teamrewind-common.toml` | tous les réglages **serveur** : le fichier est recréé avec les valeurs par défaut au prochain démarrage |
| le dossier `teamrewind/` | l'historique des runs (`history.json`), la run en cours (`current.json`), la progression du Directeur (`director.json`) et les téléphones (`phone/` : numéros, contacts, conversations, photos) |
| le dossier du monde (`world` par défaut, c'est la valeur de `level-name` dans `server.properties`) | le monde lui-même : un monde neuf est généré |
| `restart.flag`, `rewind-expected.txt`, `rewind-archive/` | restes éventuels d'un reset (ils peuvent ne pas exister) |

Chaque joueur supprime aussi **`config/teamrewind-client.toml`** dans le dossier de son instance Minecraft (affichage, langue, volumes, effets) ; pour les touches, *Options > Contrôles > Réinitialiser*.

**À ne pas supprimer** : `mods/`, `ops.json`, `whitelist.json`, `server.properties` (gardez `level-seed=` vide).

**Sans rien supprimer** : `/rewind resetall confirm` efface toutes les runs, la progression du Directeur et repart au numéro 1, mais garde vos fichiers de configuration (et le monde).

### Que garde-t-on après un reset ?
Les statistiques et l'historique (`teamrewind/`), la progression du Directeur, **les téléphones** (numéros, contacts, groupes, conversations, photos : dossier `teamrewind/phone/`), vos mods, configs, ops et whitelist, ainsi que `datapacks/` et `serverconfig/` du monde. Tout le reste du monde (blocs, inventaires, progrès…) est effacé.

---

## Quête et notes

### Un acte de la quête n'est pas validé
La quête lit les **progrès (advancements) vanilla**. Causes possibles :
1. Un modpack ou datapack **supprime ou modifie** ces progrès (par exemple pour « tuer l'Ender Dragon »). Un opérateur peut valider l'acte à la main : `/rewind quest complete <1-9>`.
2. L'acte était **déjà accompli avant la run** par ce joueur (monde non effacé, joueur arrivé avec d'anciens progrès) : il ne compte pas, volontairement.
3. `gamerule` ou mod désactivant les progrès : voir le point 1.
4. L'acte VI (Œil d'Ender) est détecté **dans l'inventaire** d'un joueur au moment du contrôle (une fois par seconde).

`/rewind quest` affiche l'état exact dans le chat.

### Je ne veux pas de quête / de notation liée au Dragon
`[quest] enabled = false` : retour à l'ancienne notation (conduite seule), plus de panneau d'objectif. Pour garder la quête **sans** terminer la run à la mort du Dragon : `endRunOnVictory = false`.

### Pourquoi la note en direct affiche « ? » ?
Pendant les 4 premières minutes, tant qu'aucun acte n'est franchi, c'est trop tôt pour juger.

### Pourquoi ma run est un F alors que personne n'est mort bêtement ?
Une grande part de la note (60 % pour l'équipe, 50 % pour un joueur) vient de **la progression vers le Dragon**. Une run très courte, ou qui n'avance pas, plafonne bas quelle que soit la conduite. Voir [le détail de la note](joueur.md#notes-et-récompenses).

### Mes anciennes runs ont des notes bizarres ?
Les runs d'avant la 0.6 gardent leur ancienne formule (conduite seule). Elles sont signalées « pas de quête » dans l'onglet Quêtes. `/rewind resetstats` efface l'historique ; `/rewind resetall confirm` repart vraiment de zéro (historique, run en cours, progression du Directeur) et relance la visite guidée.

---

## Replay

### Le replay montre seulement une tête (ou rien)
Corrigé en 0.6 : les joueurs sont rejoués **en entier**. Si cela se reproduit, signalez-le avec la version exacte du mod et d'éventuels mods de rendu du joueur (skins, animations).

### Le replay est court / saute
`replaySeconds` (5–60) règle la durée ; `maxReplayKilobytes` plafonne la taille envoyée (si le replay dépasse, son début est raccourci). Augmentez `maxReplayKilobytes` si vous jouez avec beaucoup d'entités autour de chaque joueur.

### Je ne vois pas de blocs posés/cassés dans le replay
Normal : les blocs ne sont pas rejoués, le décor est dans son état final.

### Je ne vois pas le filtre « Menaces » faire briller les monstres
Ils brillent s'ils étaient **enregistrés** (à moins de `recordRadius` blocs d'un joueur) et hostiles. Un mod de rendu qui modifie le halo des entités peut le masquer.

### Comment changer de filtre ?
Touche `V` (`Maj`+`V` : précédent) ou clic sur la barre au-dessus de la timeline (elle clignote au début du replay). Voir [les filtres](joueur.md#les-filtres-du-replay).

---

## Ambiance et confort

### Les battements de cœur et l'écran rouge sont trop longs
Ils s'estompent d'eux-mêmes environ 4 secondes après un coup. Réglez `lowHealthEffectSeconds` (0 = ne jamais s'allumer) ou coupez `lowHealthEffects`. `heartbeatVolume = 0` coupe le son.

### Le Directeur parle trop / je ne veux pas de la bulle
Il est déjà discret depuis la 0.6.1 : une nouveauté ou une erreur, jamais plus d'une pique toutes les 4 minutes (5 par run). Pour le faire taire : `/rewind director skip` (fin de ses astuces pour vous), ou côté serveur `[director] frequency = 1`, `roasts = false`, `tutorial = false`, `enableDirector = false`. Côté client : `popup = false` (chat seul), `voiceVolume = 0`. Un `teamrewind-common.toml` créé avant la 0.6.1 garde les anciens réglages (150 s, 8 piques) : modifiez `roastGapSeconds` et `maxRoastsPerRun`.

### Comment revoir l'explication du mod ?
`/rewind story` : le Directeur raconte le concept et les bases en deux minutes. `/rewind story stop` l'interrompt. Un opérateur peut la lancer pour tous avec `/rewind story all`.

### Le filtre Nuit ne marche pas avec mes shaders
Depuis la 0.6.1, il n'utilise plus l'effet de potion (que les packs de shaders ignorent) : le mod éclaircit lui-même l'image du replay, avec ou sans shaders.

### Les frayeurs me gênent
`[horror] enableScares = false`, ou `scareIntensity = 1`. Côté client, `reduceFlashing = true` supprime flashs, tremblements et jumpscares. Aucune frayeur ne fait de dégâts.

### Je veux l'écran d'accueil normal de Minecraft
Dans `teamrewind-client.toml` : `[title] enabled = false`. Si un autre mod ou le modpack remplace déjà l'écran d'accueil, c'est le sien qui s'affiche : Team Rewind ne remplace que l'écran de Minecraft d'origine.

### Comment mettre le nom du modpack et un bouton « Rejoindre » ?
Dans la config client livrée avec le modpack : `[title] packName = "Mon Modpack"`, `packVersion = "1.0"`, `serverAddress = "jeu.exemple.fr"` et `serverName = "Mon Serveur"`. Le bouton se connecte directement, sans passer par la liste Multijoueur.

### La musique du menu a disparu
C'est voulu : la nappe angoissante la remplace. `[title] ambience = false` rend la musique d'origine ; avec `[audio] ambienceVolume = 0`, rien n'est remplacé.

### La difficulté revient toujours à Difficile
C'est voulu (`[world] difficulty = "hard"` avec `lockDifficulty = true`). Mettez `lockDifficulty = false`, ou `difficulty = ""` pour ne rien imposer.

### Je veux la régénération naturelle
Retirez `"naturalRegeneration=false"` de `[world] rules`.

---

## Téléphone, récompenses et expériences

### Les appels sonnent mais on ne s'entend pas
La voix passe par **Simple Voice Chat**. Vérifiez :
1. Le mod est installé **sur le serveur et chez chaque joueur**, et chacun est bien connecté au chat vocal (l'icône du micro n'est pas barrée).
2. Dans `voicechat-server.properties` du serveur : `enable_groups=true`.
3. Dans la console au démarrage : `Telephone : N comptes, voix Simple Voice Chat.` S'il est écrit `voix indisponible`, le mod n'a pas été détecté.
4. Pendant l'appel, le téléphone affiche le type de voix : en mode **fermé**, seuls les participants s'entendent. Touchez la carte *Voix* pour en changer.
5. Le message « Voix non connectée » veut dire que le chat vocal du joueur n'est pas connecté : *Reconnecter la voix* dans l'appel, ou touche du chat vocal.

### Impossible d'ajouter un contact
Le numéro (7 chiffres) ou le pseudo doit exister **sur ce serveur** : le joueur doit s'être connecté au moins une fois depuis la 0.8 (c'est là que son numéro est créé). `/rewind phone list` affiche tous les numéros. Les anciens numéros de CrazyPhone n'existent plus.

### Après le reset, les téléphones sont tout neufs
Vérifiez `[phone] keepAcrossResets = true` (défaut). Les données sont dans `teamrewind/phone/` : si ce dossier a été supprimé, ou si `/rewind phone wipe confirm` a été lancé, tout est reparti de zéro. Le dossier doit être **sauvegardé** avec `teamrewind/` si vous changez de machine.

### Un joueur a deux téléphones, ou n'en a plus
Le téléphone est rendu 10 secondes après qu'on l'a perdu ; s'il est retrouvé ensuite, le joueur en a deux (sans conséquence). Un téléphone appartenant à un autre joueur ne marche pas. `/rewind phone give <joueur>` en redonne un à la demande, `[phone] required = false` arrête de les rendre.

### La caméra du téléphone ne marche pas, ou la photo est noire
Elle prend la **vue du jeu** au moment du clic. Si un mod de shaders ou de rendu modifie l'image finale, essayez sans. Les photos de plus de 300 Ko sont refusées (`photoMaxKb`) : la taille est réduite automatiquement, mais un très grand écran peut dépasser la limite ; relevez-la.

### Le micro (messages vocaux) ne marche pas
Le jeu enregistre avec le micro **par défaut du système**. Vérifiez qu'il est autorisé pour Java/le launcher et qu'un autre programme ne l'utilise pas en exclusivité. Le message « Micro indisponible » s'affiche sinon.

### Je veux garder CrazyPhone
`[phone] useCrazyPhone = true` sur le serveur : Team Rewind ne donne plus son téléphone et se contente de rendre ceux de CrazyPhone (ancien comportement 0.7). Déconseillé.

### Je ne veux pas du téléphone obligatoire
`[phone] required = false` (le téléphone n'est plus rendu), ou `enabled = false` pour supprimer le téléphone. Pour couper une fonction seulement : `calls`, `groups`, `photos` ou `voiceMessages`.

### Les récompenses sont trop généreuses (ou pas assez)
`[rewards] amountPercent` : `50` donne moitié moins, `150` moitié plus, `0` coupe toutes les récompenses. `[rewards] enabled = false` les coupe aussi, `[experiments] enabled = false` supprime seulement les expériences (les récompenses d'acte restent). Pour moins d'expériences : baissez `[experiments] perRun` ou allongez `gapMinutes`.

### Pourquoi le Directeur ne propose aucune expérience ?
Il n'en propose que quand l'équipe est **dans le besoin** pendant 15 secondes d'affilée : quelqu'un a presque faim **et** l'équipe a 5 aliments ou moins, ou la vie est à moitié vide **et** personne n'a de pomme en or ni de potion de soin, ou quelqu'un est dans le noir complet **et** personne n'a de torche. Il attend aussi 8 minutes de jeu après le début de la run, 10 minutes après la dernière expérience, et ne dépasse pas `perRun` par run. Certaines expériences attendent un acte de la quête (voir le tableau du [guide du joueur](joueur.md#les-expériences-du-directeur)). Les dossiers non encore sortis restent scellés dans l'onglet Quêtes.

### Une expérience est bloquée ou impossible
Le Directeur l'abandonne tout seul (sans récompense) au bout de `[experiments] giveUpMinutes` (25 par défaut ; `0` = jamais). Un opérateur peut aussi la sauter avec `/rewind experiment skip` ou la valider avec `/rewind experiment complete`. Une expérience dont le progrès vanilla n'existe pas dans le modpack est retirée toute seule. Elles ne survivent pas à un redémarrage du serveur en pleine run : elles repartent du début.

### Qui reçoit la récompense d'un acte ou d'une expérience ?
Un **seul** joueur : celui qui a franchi l'acte, ou qui a accompli l'expérience (le dernier geste ; tiré au sort pour la chambre noire). Il la partage s'il veut. `/rewind quest complete <n>` et `/rewind experiment complete` la donnent à celui qui tape la commande, comme une réussite normale : à ne pas utiliser pour « tester » sur un vrai serveur.

### Envoyer une frayeur à quelqu'un
`/rewind scare` (op niveau 2) : sans argument, vous recevez vous-même la frayeur « screamer » (pour tester). `/rewind scare Steve` l'envoie à Steve, `/rewind scare @a` à tout le monde, `/rewind scare @a eyes` pour un autre type. La liste des types est dans les [commandes](configuration.md#commandes). Avec `reduceFlashing` ou `jumpscares = false` (client), le joueur ne voit pas l'image-choc, mais entend toujours le son.

---

### À quoi servent les points de couleur sur la barre d'expérience ?
C'est la **boussole des coéquipiers** : un point par joueur, qui indique dans quelle direction il se trouve par rapport à votre caméra (centre = devant, bords = côté ou derrière, point pâle = derrière vous). Chaque joueur a la même couleur pour tout le monde. Détails dans le [guide du joueur](joueur.md#la-boussole-des-coéquipiers).

### Je ne veux pas de la boussole
Chez vous : `showCompass = false` dans `teamrewind-client.toml`. Pour tout le monde : `[compass] enabled = false` dans `teamrewind-common.toml` du serveur (plus aucune position n'est envoyée). La barre d'expérience n'est jamais modifiée.

### Je ne vois pas un coéquipier sur la boussole
Il est mort, en spectateur, seul dans une autre dimension que la vôtre (Overworld / Nether / End), ou vous êtes seul(e) : la boussole n'affiche que les joueurs **vivants, de votre dimension**.

## Compatibilité

### Autre mod de synchro des PV
Retirez-le, ou mettez `[health] enableSharedHealth = false` (les stats marchent mais les soins ne sont pas comptés, et les dégâts peuvent l'être plusieurs fois).

### Mod qui change la mort du joueur / totem / revive
La mort est interceptée avec la priorité la plus haute. Un mod qui met les PV à 0 sans événement de mort est détecté par un filet de sécurité dans le tick serveur. Contournement : appeler `RewindServer.trigger(joueur, source)`.

### Modpack qui modifie le Dragon ou l'End
Si le Dragon est remplacé par une autre entité, l'acte IX ne se déclenche pas par sa mort : utilisez le progrès vanilla `end/kill_dragon` si le pack le conserve, ou `/rewind quest complete 9`.

### Langues
Français (par défaut) et anglais. L'option client `language` choisit : `fr`, `en`, ou `auto` pour suivre la langue du jeu (toute langue autre que le français affiche alors l'anglais). Les textes envoyés par le serveur dans le chat suivent aussi ce choix, mais pas les phrases de Minecraft lui-même (noms d'objets, messages de mort, noms des touches).

---

## Le build échoue

Le projet est compilé par le workflow GitHub fourni. Il a été écrit sans accès aux serveurs de Forge et de Mojang : la syntaxe Java est vérifiée, mais certains appels dépendent des signatures exactes de la 1.20.1. Si une erreur apparaît, copiez-la : ces endroits sont les plus susceptibles de demander un ajustement d'une ligne.

- `client/ReplayPlayer.java`, `client/GhostPlayer.java` : `ClientLevel#putNonPlayerEntity`, `RemotePlayer#getPlayerInfo`, `LivingEntity#lerpTo` / `lerpHeadTo`, surcharge de `isSpectator()` / `isCreative()` (corps complet), `SynchedEntityData.DataValue` (contour des monstres du filtre Menaces).
- `client/OrbitCamera.java` : `Marker` comme entité-caméra, `Options#setCameraType`.
- `client/Ui.java`, `client/Icons.java`, `client/Fx.java` : `PlayerInfo#getSkinLocation`, `GuiGraphics#blit` (11 paramètres), `GuiGraphics#setColor`, `GuiGraphics#renderItem` à l'échelle, `Axis.ZP`, et le voile du filtre Nuit (`Fx#lift` : `RenderSystem#blendFunc(ONE_MINUS_DST_COLOR, ONE)`, `Tesselator`, `BufferUploader#drawWithShader`).
- `client/ReplayScreen.java` : `GuiGraphics#renderTooltip(Font, List<FormattedCharSequence>, int, int)`.
- `client/UiSound.java` : `AbstractTickableSoundInstance`, `SimpleSoundInstance#forUI`.
- `client/HorrorFx.java` : `ViewportEvent.ComputeCameraAngles`.
- `client/DirectorPopup.java` : `GuiGraphics#enableScissor`, `StringSplitter#splitLines`, `ChatComponent#addMessage`, `Component#keybind`.
- `client/Tr.java`, `client/ClientSetup.java`, `client/ClientEvents.java` : `ResourceManager#getResourceStack(ResourceLocation)`, `MutableComponent.create`, `TranslatableContents#getKey / #getArgs`, `RegisterClientReloadListenersEvent`, `ClientChatReceivedEvent#setMessage`.
- `client/HorrorTitleScreen.java`, `client/ClientEvents.java` : `ScreenEvent.Opening#setNewScreen`, sous-classe de `TitleScreen` (constructeur `TitleScreen(boolean)`), constructeur protégé de `Button` et `Button.DEFAULT_NARRATION`, `AbstractWidget#setX / #setY / #playDownSound`, champs `width` / `height` des composants, `ConnectScreen.startConnecting(Screen, Minecraft, ServerAddress, ServerData, boolean)`, `ServerData(String, String, boolean)`, `MusicManager#stopPlaying`.
- `server/QuestTracker.java` : `ServerAdvancementManager#getAdvancement(ResourceLocation)`, `PlayerAdvancements#getOrStartProgress`, `LivingDeathEvent` sur `EnderDragon`.
- `server/WorldRules.java` : exécution de `/difficulty` et `/gamerule` par le dispatcher, `Level#getDifficulty`.
- `server/DirectorBrain.java` : `Level#getEntitiesOfClass`, `GameRules.RULE_NATURAL_REGENERATION`.
- `server/FearDirector.java` : `ClientboundSoundPacket` (constructeur à 8 paramètres).
- `server/RunTracker.java` : `DamageTypeTags.IS_FALL / IS_FIRE / IS_EXPLOSION / IS_PROJECTILE / IS_DROWNING`.
- `replay/ReplayData.java` : `SynchedEntityData.DataValue#write` / `#read`.

- `server/SafeSpawn.java`, `server/RewindServer.java` : `ServerPlayer#teleportTo(ServerLevel, double, double, double, float, float)`, `ServerGamePacketListenerImpl#teleport(double, double, double, float, float)`, `Level#getHeight(Heightmap.Types, int, int)`, `BlockState#isFaceSturdy` / `#getCollisionShape`, `DamageSource#is(ResourceKey)` avec `DamageTypes.FALL / IN_WALL / FLY_INTO_WALL`, `ClientboundSetSubtitleTextPacket`, `Component#empty`, `ServerAboutToStartEvent`.
- `server/PhoneKeeper.java` : `NbtIo#readCompressed(File)`, `CommandSourceStack#withPermission / #withSuppressedOutput`, `ServerPlayer#createCommandSourceStack`, `ForgeRegistries.ITEMS#containsKey`, `Commands#getDispatcher`, `MinecraftServer#overworld`, `SavedData#setDirty`, `CompoundTag#contains(String)`, `TagParser#parseTag`. Registre de CrazyPhone (ancien mode) lu par réflexion : `PhoneRegistrySavedData#get(LevelAccessor)` / `#syncToAll(LevelAccessor)` et le champ public `phones`.
- `client/Phone*.java`, `client/VoiceRec.java`, `client/PhoneAudio.java`, `phone/SvcPlugin.java` : **le téléphone entier, ajouté en 0.8, n'a pas encore été compilé contre Minecraft**. Les plus risqués : OpenAL/LWJGL (`ALC11#alcCaptureOpenDevice` / `#alcCaptureSamples`, `AL10#alGenSources` / `#alBufferData` / `#alSourcePlay`), `NativeImage#read` / `#asByteArray` / `#getPixelRGBA` / `#setPixelRGBA`, `DynamicTexture`, `TextureManager#register(String, AbstractTexture)`, `Screenshot#takeScreenshot(RenderTarget)`, `RenderGuiEvent.Pre`, `InputEvent.InteractionKeyMappingTriggered`, `ViewportEvent`, `Item#appendHoverText`, `DeferredRegister<Item>`. Pont vocal : l'API `de.maxhenkel.voicechat.api` (`Group.Builder`, `Group.Type`, `VoicechatServerApi#groupBuilder`, `VoicechatConnection#setGroup`).
- `server/Rewards.java`, `server/SideQuests.java` : `PotionUtils#setPotion / #getPotion`, constantes de `Potions`, `MutableComponent#append(String)`, `Inventory#add / #getItem / #getContainerSize`, `Entity#drop`, `PlayerAdvancements#getOrStartProgress`, `LivingEntityUseItemEvent.Finish#getItem`, `ItemStack#isEdible`, `FoodData#getFoodLevel`, `LevelReader#getMaxLocalRawBrightness(BlockPos)`, `LivingEntity#getItemBySlot`, `ForgeRegistries.ENTITY_TYPES / ITEMS#getKey`, `ServerLifecycleHooks#getCurrentServer`, `PacketDistributor.PLAYER`.
- `client/QuestTab.java` : `StringSplitter#splitLines(String, int, Style)`, `GuiGraphics#enableScissor / #disableScissor`.

Pour compiler en local : JDK 17 obligatoire (`JAVA_HOME`), puis `./gradlew build`.
