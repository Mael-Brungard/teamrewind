# Team Rewind (Forge 1.20.1) · Édition Horreur

Un mod de **vie partagée** avec un esprit de compétition : toute l'équipe partage une seule barre de PV, chaque run est chronométrée et notée, et chaque joueur reçoit sa **note (S à F)**, ses stats et ses récompenses fun (MVP, Boulet, Traître...). Le but : faire la meilleure note, et se chambrer sur le classement.

- **Barre de vie partagée** gérée par le mod (réglable, voir `[health]`) ;
- **suivi de chaque run** : PV perdus (par joueur et par cause), soins, monstres tués, blocs minés, distance, plus longue série sans coup ;
- **interface** (touche `H`) : en direct, récap avec podium, historique avec courbe des notes, classement général et records ;
- **suivi de run à l'écran** (touche `G` pour l'afficher/masquer) avec des bulles « -3.5 PV Alex » à chaque coup.

### Édition Horreur (0.4.0)

Pensée pour un modpack d'horreur : tout le mod est habillé en **cassette VHS retrouvée dans un cimetière**.

- **Direction artistique** : noirs teintés de violet, sang qui coule des cadres, fissures, bougies, pierres tombales, neige de magnétoscope, lignes de balayage, texte qui glitche. Tout est dessiné par le mod (textures générées, aucun asset externe).
- **Sons dans l'interface** : survol, clic, onglets, tampon, cloche de vote, compte à rebours, note qui se fige (bonne ou mauvaise), plus une **nappe angoissante** pendant le replay et les stats. 34 sons synthétisés, voir `tools/gen_sounds.py`.
- **Mort de l'équipe = cinématique** : écran noir, électrocardiogramme qui s'aplatit, tampon « DÉCÈS CONSTATÉ », nom de la victime, épitaphe. Un clic passe la cinématique. Le replay démarre juste après (≈ 5 s).
- **Replay « images retrouvées »** : indicateur REC qui clignote, timecode, **filtres de caméra** sur la touche `V` (Net, Cassette, Vision nocturne, Sang, Cendres).
- **Vote = bougies** : une bougie par joueur, qui s'allume à chaque vote. Au compte à rebours, l'écran rougit et le chiffre tremble.
- **En jeu** : du sang gicle à l'écran à chaque coup, la caméra tremble, et quand la vie de l'équipe est basse l'écran pulse en rouge avec **battements de cœur** et respiration.
- **Le Directeur de la Peur** : de petites frayeurs au hasard, de plus en plus fréquentes quand la vie baisse (voir `[horror]`) : pas et coups dans le dos, boîte à musique, grattements, lumière qui vacille, neige, **deux yeux rouges** dans le noir, chuchotements à l'écran, faux messages « ??? » dans le chat, noirceur du Warden. **Aucune ne fait de dégâts.**
- **Stats** : « Survie », « Autopsie » (la note défile puis se fige, tampon), « Cimetière » (une pierre tombale par run), « Panthéon » (podium en pierres tombales).
- **Surprises** : cinq clics rapides sur le crâne du titre des stats, et le code Konami (`↑ ↑ ↓ ↓ ← → ← → B A`) dans l'écran des stats. À toi de voir ce qui se passe.
- **Accessibilité** : `reduceFlashing = true` supprime d'un coup flashs, clignotements, tremblements et jumpscares ; chaque effet a aussi son interrupteur (section `[fx]`).

Quand la vie partagée de l'équipe tombe à 0 :

1. la mort est annulée (pas d'écran de mort), tout le monde passe en spectateur et les mobs sont figés ;
2. le **serveur** enregistre en permanence les 15 dernières secondes et, à la mort, envoie **la même vidéo à tout le monde** : tous les joueurs regardent le replay **en même temps, à la même seconde**, comme une vidéo regardée ensemble. N'importe qui peut mettre en pause, changer la vitesse ou cliquer sur un instant précis de la timeline : tout le monde suit. Chacun choisit librement son joueur à suivre, avec une caméra à la 3e personne qui tourne autour de lui (pas de caméra libre) ;
3. tout le monde vote pour recommencer (bouton, touche `K`, ou `/rewind vote`) ;
4. quand tout le monde a voté : compte à rebours, le serveur s'arrête, **vide le dossier du monde** (blocs, structures, Nether, End, inventaires, advancements...) et redémarre avec un monde neuf ;
5. les clients se reconnectent tout seuls ; le nouveau monde reste figé jusqu'à ce que **tous les joueurs soient revenus**, puis tout le monde démarre **en même temps** (titre « ÉVEILLEZ-VOUS »).

> Le mod doit être installé sur le **serveur ET chez chaque joueur** (le serveur enregistre et envoie le replay, chaque client l'affiche), **dans la même version** : la 0.4 ne se connecte pas avec la 0.3 ni avec une version plus ancienne. Mets à jour le serveur **et** les clients.

## Obtenir le .jar

Ce dossier contient le **code source** : le `.jar` s'obtient en compilant. Deux façons, dans les deux cas commence par mettre dans `gradle.properties` la `forge_version` de **ton serveur** (ex. `47.3.0`, `47.4.0`...).

### Option A : sans rien installer (GitHub)

1. Crée un dépôt GitHub (gratuit, privé si tu veux) et envoie-y **tout le contenu de ce dossier**, y compris le dossier caché `.github`.
2. Ouvre l'onglet **Actions** du dépôt. Le workflow « Build du mod » se lance tout seul (sinon : *Run workflow*).
3. Quand il est vert, ouvre l'exécution et télécharge l'artefact **teamrewind-jar** : c'est un zip qui contient `teamrewind-0.4.1.jar`. Si le workflow est rouge, ouvre le journal et envoie-moi l'erreur.

### Option B : sur ton PC

Prérequis : **JDK 17** pour lancer Gradle (ForgeGradle 6 n'est garanti qu'avec Java 17 ; si tu as plusieurs Java, mets `JAVA_HOME` sur le 17).

1. Lance :
   ```
   ./gradlew build          (Windows : gradlew.bat build)
   ```
2. Le mod est dans `build/libs/teamrewind-0.4.1.jar`.

Pour développer : `./gradlew genEclipseRuns` ou `genIntellijRuns`, puis ouvre le dossier dans ton IDE.

## Installer sur le serveur

1. Copie le `.jar` dans `mods/` du serveur **et** dans `mods/` de chaque joueur.
2. Copie `scripts/start-loop.sh` (Linux) ou `scripts/start-loop.bat` (Windows) à la racine du serveur, ouvre-le et mets ta version de Forge dans `FORGE=`. **Lance le serveur avec ce script** : il relance le serveur quand le mod a demandé un reset.
3. Dans `server.properties`, laisse `level-seed=` **vide** pour avoir un nouveau monde à chaque fois (une seed fixée donnerait le même monde à chaque reset). `level-name` doit rester le nom du dossier du monde (`world` par défaut).

### Hébergeur avec panel (Pterodactyl, Oragon Cloud...)

Tu n'utilises **pas** le script de boucle : c'est le panel qui lance le serveur.

1. Onglet **Files** : envoie le `.jar` dans `mods/`, et mets `level-seed=` vide dans `server.properties`.
2. Quand le mod arrête le serveur pour le reset, le panel le considère comme un arrêt inattendu et le relance tout seul si la **détection de crash** est active (c'est le réglage par défaut de Pterodactyl, mais ton hébergeur peut l'avoir coupée). Teste avec `/rewind test` puis un vote : le serveur doit se relancer seul au bout de quelques secondes.
3. Si le serveur reste éteint, le monde a quand même été vidé : clique sur **Start** dans le panel. Les clients retentent la connexion pendant 4 minutes. Pour automatiser, crée dans **Schedules** une tâche toutes les minutes (`* * * * *`) avec l'action « Send power action : Start » : elle ne fait rien quand le serveur tourne, mais empêche aussi un arrêt volontaire de durer plus d'une minute.
4. Le fichier `restart.flag` créé à la racine reste là, sans effet : il ne sert qu'au script de boucle.

### Ce que le reset supprime (et ce qu'il garde)

Il vide le contenu du dossier du monde **sauf** `datapacks/` et `serverconfig/` (tes datapacks et les configs serveur des mods). Le reste du serveur (`mods/`, `config/`, `ops.json`, `whitelist`...) n'est jamais touché. Des garde-fous refusent de supprimer quoi que ce soit si le dossier n'est pas un monde Minecraft (présence de `level.dat`) situé dans le dossier du serveur.

### Configuration

`config/teamrewind-common.toml` (serveur) :

| Option | Défaut | Rôle |
|---|---|---|
| `enableWorldReset` | `true` | `false` = le vote ramène juste au jeu, sans supprimer le monde |
| `archiveOldWorld` | `false` | déplace l'ancien monde dans `rewind-archive/` au lieu de le supprimer |
| `preservedFolders` | `datapacks`, `serverconfig` | dossiers du monde jamais supprimés |
| `restartCountdownSeconds` | `5` | compte à rebours après le dernier vote |
| `voteTimeoutSeconds` | `0` | redémarre tout seul après ce délai si tout le monde n'a pas voté (`0` = jamais) |
| `waitForPlayers` | `true` | attend tous les joueurs dans le nouveau monde avant de démarrer |
| `waitTimeoutSeconds` | `90` | démarre quand même après ce délai s'il manque quelqu'un |

Toujours dans `config/teamrewind-common.toml` :

| Option | Défaut | Rôle |
|---|---|---|
| `[health]` `enableSharedHealth` | `true` | le mod gère la barre de vie partagée. **Mets `false` si tu gardes ton autre mod de synchro des PV** (sinon les deux se battent) |
| `[health]` `sharedMaxHealth` | `20` | PV de la barre partagée (20 = 10 cœurs) |
| `[health]` `scaleRegenByPlayers` | `true` | la régénération **naturelle** est divisée par le nombre de joueurs (sinon 4 joueurs régénèrent 4 fois plus vite). Sans effet quand la régénération naturelle est coupée (voir `[world] rules`) : pommes dorées et potions soignent alors leur valeur entière |
| `[world]` `rules` | `["naturalRegeneration=false"]` | règles de jeu (gamerules) **réappliquées à chaque démarrage du serveur et à chaque nouvelle run** (voir ci-dessous) |
| `[stats]` `minRunSeconds` | `30` | une run plus courte (test avec `/rewind test`...) est marquée « essai » : visible dans l'historique, exclue des classements |

#### Règles de jeu qui survivent au reset (`[world] rules`)

Le reset supprime `level.dat`, donc un monde neuf repart avec les règles par défaut de Minecraft (la régénération naturelle revient). Le mod remet donc **à chaque démarrage du serveur et au début de chaque run** les règles de cette liste, au format `"nom=valeur"` :

```toml
[world]
rules = ["naturalRegeneration=false"]
```

Par défaut la **régénération naturelle est coupée** : on ne récupère de la vie qu'avec des **pommes dorées, des potions** (Soin instantané, Régénération), etc. Tu peux en ajouter d'autres, par exemple `rules = ["naturalRegeneration=false", "doInsomnia=false", "playersSleepingPercentage=0"]`. Une liste vide `[]` n'impose rien (et tu retrouves la régénération naturelle). Une règle inconnue ou mal écrite est signalée dans les logs du serveur (`[Team Rewind] Règle ... refusée`) et ignorée. Les règles sont posées par la commande vanilla `/gamerule` : si tu changes une règle à la main en jeu, elle sera remise comme dans la config au prochain démarrage de serveur ou au prochain reset.

Section `[horror]` (le Directeur de la Peur) :

| Option | Défaut | Rôle |
|---|---|---|
| `enableScares` | `true` | `false` = aucune frayeur |
| `scareMinSeconds` | `150` | délai minimum entre deux frayeurs pour un joueur |
| `scareMaxSeconds` | `420` | délai maximum (plus la vie de l'équipe est basse, plus on se rapproche du minimum) |
| `scareIntensity` | `2` | `1` discret (sons lointains), `2` normal, `3` cauchemar (flashs, cris, noirceur plus longue, jumpscare) |
| `scareDarkness` | `true` | autorise l'effet Noirceur ; jamais déclenché quand un monstre hostile est à moins de 24 blocs |
| `scareFakeChat` | `true` | autorise les faux messages `<???>` dans le chat |
| `scareSounds` | `true` | autorise les sons dans le dos du joueur |

La première frayeur n'arrive jamais dans la minute qui suit le départ de la run, et jamais deux fois la même de suite.

Section `[replay]` :

| Option | Défaut | Rôle |
|---|---|---|
| `replaySeconds` | `15` | durée du replay (secondes gardées en mémoire avant la mort) |
| `recordRadius` | `64` | rayon (blocs) autour de **chaque joueur** dans lequel les entités sont enregistrées |
| `endHoldSeconds` | `3` | pause sur la dernière image avant que le replay reboucle tout seul |
| `maxReplayKilobytes` | `3072` | taille maximale (Ko, compressé) envoyée à chaque joueur ; au-delà, le début du replay est raccourci |

`config/teamrewind-client.toml` (chaque joueur) : `showHud` (`true`) affiche le suivi de run en haut à gauche ; la touche `G` le bascule.

| Section | Option | Défaut | Rôle |
|---|---|---|---|
| `[audio]` | `uiVolume` | `1.0` | volume des sons d'interface (`0` = muet) |
| `[audio]` | `ambienceVolume` | `0.45` | volume de la nappe angoissante du replay et des stats (`0` = aucune) |
| `[audio]` | `heartbeatVolume` | `0.8` | volume du battement de cœur quand la vie est basse (`0` = aucun) |
| `[fx]` | `lowHealthEffects` | `true` | vignette rouge qui pulse quand la vie est basse |
| `[fx]` | `bloodOverlay` | `true` | éclaboussures de sang à chaque coup |
| `[fx]` | `screenShake` | `true` | tremblements de caméra |
| `[fx]` | `vhsNoise` | `true` | neige, lignes de balayage et « tracking » sur le replay |
| `[fx]` | `jumpscares` | `true` | rares images-chocs dans les menus (au plus une par quart d'heure) |
| `[fx]` | `reduceFlashing` | `false` | **accessibilité** : coupe flashs, clignotements, tremblements et jumpscares |

## Commandes et touches

| | |
|---|---|
| `/rewind vote` | voter pour recommencer |
| `/rewind test` (op) | simule la mort de l'équipe, pour tester sans mourir |
| `/rewind force` (op) | force le redémarrage (joueur AFK qui bloque le vote) ou le départ (attente d'un joueur) |
| `/rewind abort` (op) | annule le replay/vote/attente en cours et rend le jeu aux joueurs |
| `/rewind resetstats` (op niveau 3) | efface tout l'historique des runs (utile après tes tests) |
| `H` | ouvre les statistiques (partout, aussi pendant la partie) |
| `G` | affiche / masque le suivi de run à l'écran |
| `K` | voter |
| `V` | change le filtre de caméra du replay |
| `R` / `B` / `C` | revoir depuis le début / changer de vitesse (×0.25, ×0.5, ×1, ×2) / joueur suivant (`Maj`+`C` : précédent) |
| `Espace` | lecture / pause (pour tout le monde) |
| `←` / `→` | reculer / avancer d'1 seconde (`Maj` : 5 secondes) |

Pendant le replay, une interface s'ouvre :

- **timeline** en bas : clique ou glisse sur un instant précis pour y envoyer **tout le monde** (le dernier trait rouge, c'est la mort) ; une bulle montre le temps sous la souris ;
- **boutons** : retour au début, lecture/pause, vitesses ×0.25 ×0.5 ×1 ×2 (partagées elles aussi) ; une petite notification indique qui a touché à quoi (« Alex a mis en pause ») ;
- **liste de joueurs** en haut à droite : clique sur un joueur pour le suivre (la victime au départ). La caméra est à la 3e personne : **glisse** dans le décor pour tourner autour de lui, **molette** pour zoomer. Elle se déplace en douceur et ne traverse pas les murs ;
- **bouton de vote** tout en bas, avec le nombre de votes ; `Échap` ouvre le menu pause, `T` ou `/` le chat.

Les touches se changent dans Options > Contrôles > Team Rewind. Pendant le replay, le vote et l'attente, les clics sur le monde sont bloqués.

## Notes, stats et récompenses

**Note d'un joueur (sur 100)** :

| | Points |
|---|---|
| base | 55 |
| durée de la run | + 1 par minute (max 15) pour toute l'équipe |
| sa part de PV perdus | de -35 à +25 : *part* = ses PV perdus / PV perdus par l'équipe × nombre de joueurs (1 = part équitable, 0 = intouché, 2 = le double) |
| dégâts infligés à ses coéquipiers | -2 par PV (max -20) |
| coup fatal encaissé | -8 |
| monstres tués | + 0,4 chacun (max 10) |
| dégâts infligés aux monstres | + 1 par 25 PV (max 8) |
| distance parcourue | + 1 par 800 blocs (max 5) |

Lettres : **S** ≥ 90 · **A** ≥ 80 · **B** ≥ 70 · **C** ≥ 60 · **D** ≥ 50 · **E** ≥ 35 · **F** en dessous. La note d'équipe est la moyenne des joueurs + jusqu'à 5 points pour la plus longue série sans aucun dégât. Les chiffres se règlent dans `stats/Scoring.java`.

**Récompenses** (une par catégorie, visibles dans le récap, survole l'icône pour la description) : MVP, Le Boulet, Le Punching-ball (plus de dégâts encaissés), Le Fantôme (moins de dégâts), Le Traître (tirs amis), Le Chasseur, Le Mineur, L'Explorateur, Coup de grâce, Le Cascadeur (chutes), Le Grillé (feu), Le Kamikaze (explosions). Les récompenses de comparaison ne sont données qu'à partir de 2 joueurs.

**Historique** : `teamrewind/history.json` à la racine du serveur (les 500 dernières runs). Il est **hors du dossier du monde**, donc le reset ne l'efface pas. `teamrewind/current.json` garde la run en cours (reprise automatique si le serveur redémarre en pleine run).

## Ton ancien mod de synchro des PV

Ce mod remplace ton mod de synchro : **retire l'ancien** du serveur, ou mets `enableSharedHealth = false` ici si tu préfères le garder (les stats et les notes marchent aussi, mais les soins ne sont alors pas comptés, et si l'autre mod synchronise les PV en infligeant de vrais dégâts à chaque joueur, ces dégâts seraient comptés plusieurs fois : à tester).

Le mod intercepte `LivingDeathEvent` avec la priorité la plus haute, donc la mort est annulée avant que les autres mods la voient. Si un autre mod fait mourir les joueurs autrement (par exemple en mettant leurs PV à 0 directement), un filet de sécurité dans le tick serveur le détecte aussi. En dernier recours, appelle `RewindServer.trigger(joueur, sourceDeDegats)` depuis ton mod.

## Fichiers posés à la racine du serveur

- `restart.flag` : demande de relance, lu et supprimé par le script de boucle ;
- `rewind-expected.txt` : joueurs à attendre dans le nouveau monde, lu puis supprimé au démarrage (ignoré s'il a plus de 15 minutes) ;
- `teamrewind/` : l'historique des runs (voir plus haut), à sauvegarder si tu y tiens.

## Nouveautés de la 0.4.1

- **Dégâts « infinis » corrigés** : `/kill` (et le vide) infligent `Float.MAX_VALUE` de dégâts ; le mod les comptait tels quels, d'où des « -340282346638528860000… PV » qui écrasaient les tableaux. Il ne compte maintenant que les **PV réellement perdus**.
- **Anciennes runs réparées automatiquement** : au chargement de l'historique, les valeurs aberrantes sont ramenées à la vie max de la run (les tirs amis, soins et dégâts infligés aberrants passent à 0) et la note est recalculée. Rien à supprimer à la main ; `/rewind resetstats` reste possible si tu préfères repartir de zéro.
- Les nombres affichés sont plafonnés à 9999.9 : plus jamais de nombre à 40 chiffres dans l'interface.

## Nouveautés de la 0.4.0

- **Édition Horreur** : refonte graphique complète, sons d'interface, cinématique de mort, filtres de caméra, bougies de vote, sang à l'écran, battements de cœur, Directeur de la Peur, surprises (voir plus haut).
- **Nouvelle version du protocole** : mets à jour le serveur **et** tous les clients en même temps.
- **Nouvelles options** : `[horror]` côté serveur, `[audio]` et `[fx]` côté client ; nouvelle touche `V`.
- **Assets générés** : les sons (`tools/gen_sounds.py`, numpy/scipy + ffmpeg) et les textures (`tools/gen_textures.py`, Pillow/numpy) sont fabriqués par des scripts fournis ; tu peux les relancer pour les régénérer ou les modifier. Les fichiers générés sont déjà dans le jar.
- Le replay démarre environ **5 s** après la mort (au lieu de 1,5 s) pour laisser place à la cinématique.
- (0.3.1 : ATH corrigé, régénération naturelle coupée sur chaque nouveau monde via `[world] rules`, workflow GitHub indépendant de `gradle-wrapper.jar`.)

## Limites de cette version (0.4.0)

- Les **blocs** ne sont pas rejoués : pendant le replay, le monde est dans son état final (un bloc posé juste avant la mort est déjà là).
- Pas de particules ni de sons du jeu dans le replay (les sons ajoutés par le mod, eux, jouent dans l'interface).
- Les frayeurs sont de simples sons, effets d'écran et un effet de Noirceur : elles ne font pas apparaître de monstre. Les « yeux » et le jumpscare sont dessinés à l'écran du joueur concerné, pas dans le monde.
- Un joueur à cheval ou en bateau est rejoué debout à côté de sa monture.
- Le serveur n'enregistre que les entités à moins de `recordRadius` blocs d'**un** des joueurs (au plus 600 par image). Les joueurs sont toujours enregistrés.
- À la mort, les spectateurs qui sont à plus de 48 blocs (ou dans une autre dimension) du lieu de la mort sont téléportés dessus, pour que le replay se joue sur le vrai décor ; `/rewind abort` les remet où ils étaient. Seules les entités de la dimension de la victime sont rejouées.
- Le replay est encodé une fois à la mort (quelques dizaines de ms sur le thread du serveur) puis envoyé en morceaux à chaque joueur ; la lecture démarre environ 5 s plus tard (cinématique de mort, et pour que tout le monde soit prêt). Un joueur qui se connecte pendant le vote reçoit le replay aussi.
- L'horloge partagée tient compte du décalage réseau seulement à ~1 image près : deux joueurs peuvent être décalés de quelques dizaines de ms (la position est resynchronisée toutes les 2 s).
- Les entités qui ne sont pas des êtres vivants (flèches, objets au sol, TNT...) continuent de bouger côté serveur pendant le vote ; seuls les mobs sont figés. Leurs copies « réelles » restent visibles à leur position finale pendant le replay.
- Les **soins** sont comptés pour le joueur dont la régénération (ou la potion) a agi ; la régénération naturelle (désactivée par défaut, voir `[world] rules`) est partagée entre tous (voir `scaleRegenByPlayers`). Les PV d'absorption (pomme dorée) restent personnels et ne comptent pas comme « PV perdus ».
- Les stats ne comptent que les joueurs en ligne : un joueur qui arrive en cours de run est ajouté à ce moment-là (sa note tient compte du temps de la run entière).
- Les messages de mort de l'historique sont traduits chez chaque joueur ; les noms sont ceux au moment de la run.
- `enableWorldReset` ne fonctionne que sur un serveur dédié lancé par le script de boucle. En solo / LAN, le reset est refusé et on retourne au jeu.
- Si le client perd la connexion plus de 4 minutes (serveur trop long à démarrer), il abandonne la reconnexion automatique.

## Si le build échoue

Le projet n'a **jamais été compilé** (le workspace où il a été écrit n'a pas accès aux serveurs de Forge et de Mojang ; seule la syntaxe Java a été vérifiée). Les endroits les plus susceptibles de demander un ajustement sur la 1.20.1 :

- `client/ReplayPlayer.java` et `client/GhostPlayer.java` : `ClientLevel#putNonPlayerEntity` (ajout des fantômes), `RemotePlayer#getPlayerInfo` (skin des fantômes), `LivingEntity#lerpTo` / `lerpHeadTo` (déplacement) ;
- `client/OrbitCamera.java` : `Marker` utilisé comme entité-caméra (`Minecraft#setCameraEntity`), `Options#setCameraType` ;
- `client/Ui.java` : `PlayerInfo#getSkinLocation` et `GuiGraphics#blit` à 11 paramètres (têtes des joueurs) ;
- `client/Ui.java` / `client/Icons.java` : textures de cœurs `textures/gui/icons.png`, `GuiGraphics#renderItem` à l'échelle (icônes des récompenses) ;
- `client/Fx.java` : `GuiGraphics#setColor` et `GuiGraphics#blit` à 11 paramètres avec répétition de texture (neige, lignes de balayage, éclaboussures), `Axis.ZP` (rotations) ;
- `client/UiSound.java` : `AbstractTickableSoundInstance` (nappe en boucle), `SimpleSoundInstance#forUI` ;
- `client/HorrorFx.java` : `ViewportEvent.ComputeCameraAngles` (secousses) ;
- `server/FearDirector.java` : `ClientboundSoundPacket` (constructeur à 8 paramètres, `Holder.direct`) ;
- `server/RunTracker.java` : les tags de dégâts `DamageTypeTags.IS_FALL / IS_FIRE / IS_EXPLOSION / IS_PROJECTILE / IS_DROWNING` ;
- `replay/ReplayData.java` : `SynchedEntityData.DataValue#write` / `#read` (copie du format des paquets vanilla).

Copie-colle l'erreur de compilation et elle se corrige en une ligne.
