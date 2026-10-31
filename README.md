# Team Rewind (Forge 1.20.1)

Quand la vie partagée de l'équipe tombe à 0 :

1. la mort est annulée (pas d'écran de mort), tout le monde passe en spectateur et les mobs sont figés ;
2. chaque client rejoue **les 15 dernières secondes de sa propre vue** (entités fantômes, ralenti, caméras) ;
3. tout le monde vote pour recommencer (touche `K`, ou `/rewind vote`) ;
4. quand tout le monde a voté : compte à rebours, le serveur s'arrête, **vide le dossier du monde** (blocs, structures, Nether, End, inventaires, advancements...) et redémarre avec un monde neuf ;
5. les clients se reconnectent tout seuls ; le nouveau monde reste figé jusqu'à ce que **tous les joueurs soient revenus**, puis tout le monde démarre **en même temps** (titre « C'est parti ! »).

> Le mod doit être installé sur le **serveur ET chez chaque joueur** (le replay est 100 % côté client).

## Obtenir le .jar

Ce dossier contient le **code source** : le `.jar` s'obtient en compilant. Deux façons, dans les deux cas commence par mettre dans `gradle.properties` la `forge_version` de **ton serveur** (ex. `47.3.0`, `47.4.0`...).

### Option A : sans rien installer (GitHub)

1. Crée un dépôt GitHub (gratuit, privé si tu veux) et envoie-y **tout le contenu de ce dossier**, y compris le dossier caché `.github`.
2. Ouvre l'onglet **Actions** du dépôt. Le workflow « Build du mod » se lance tout seul (sinon : *Run workflow*).
3. Quand il est vert, ouvre l'exécution et télécharge l'artefact **teamrewind-jar** : c'est un zip qui contient `teamrewind-0.1.0.jar`. Si le workflow est rouge, ouvre le journal et envoie-moi l'erreur.

### Option B : sur ton PC

Prérequis : **JDK 17** pour lancer Gradle (ForgeGradle 6 n'est garanti qu'avec Java 17 ; si tu as plusieurs Java, mets `JAVA_HOME` sur le 17).

1. Lance :
   ```
   ./gradlew build          (Windows : gradlew.bat build)
   ```
2. Le mod est dans `build/libs/teamrewind-0.1.0.jar`.

Pour développer : `./gradlew genEclipseRuns` ou `genIntellijRuns`, puis ouvre le dossier dans ton IDE.

## Installer sur le serveur

1. Copie le `.jar` dans `mods/` du serveur **et** dans `mods/` de chaque joueur.
2. Copie `scripts/start-loop.sh` (Linux) ou `scripts/start-loop.bat` (Windows) à la racine du serveur, ouvre-le et mets ta version de Forge dans `FORGE=`. **Lance le serveur avec ce script** : il relance le serveur quand le mod a demandé un reset.
3. Dans `server.properties`, laisse `level-seed=` **vide** pour avoir un nouveau monde à chaque fois (une seed fixée donnerait le même monde à chaque reset). `level-name` doit rester le nom du dossier du monde (`world` par défaut).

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

`config/teamrewind-client.toml` (chaque joueur) : `bufferSeconds` (15), `recordRadius` (64), `endHoldTicks` (60).

## Commandes et touches

| | |
|---|---|
| `/rewind vote` | voter pour recommencer |
| `/rewind test` (op) | simule la mort de l'équipe, pour tester sans mourir |
| `/rewind force` (op) | force le redémarrage (joueur AFK qui bloque le vote) ou le départ (attente d'un joueur) |
| `/rewind abort` (op) | annule le replay/vote/attente en cours et rend le jeu aux joueurs |
| `K` | voter |
| `R` / `B` / `C` | revoir depuis le début / vitesse (x1, x0.5, x0.25) / changer de caméra |

Les touches se changent dans Options > Contrôles > Team Rewind. Les caméras : point de vue de la victime en premier, puis des autres joueurs, puis caméra libre. Pendant le replay, le vote et l'attente, les clics sont bloqués.

## Ton mod de synchro des PV

Le mod intercepte `LivingDeathEvent` avec la priorité la plus haute, donc la mort est annulée avant que les autres mods la voient. Si ton mod de synchro fait mourir les joueurs autrement (par exemple en mettant leurs PV à 0 directement), un filet de sécurité dans le tick serveur le détecte aussi. En dernier recours, appelle `RewindServer.trigger(joueur, sourceDeDegats)` depuis ton mod.

## Fichiers posés à la racine du serveur

- `restart.flag` : demande de relance, lu et supprimé par le script de boucle ;
- `rewind-expected.txt` : joueurs à attendre dans le nouveau monde, lu puis supprimé au démarrage (ignoré s'il a plus de 15 minutes).

## Limites de cette version (0.1.0)

- Les **blocs** ne sont pas rejoués : pendant le replay, le monde est dans son état final (un bloc posé juste avant la mort est déjà là).
- Pas de particules ni de sons dans le replay.
- Un joueur à cheval ou en bateau est rejoué debout à côté de sa monture.
- Chaque client n'enregistre que les entités à moins de `recordRadius` blocs de lui : si la victime était plus loin, tu verras ton propre point de vue.
- Les entités qui ne sont pas des êtres vivants (flèches, objets au sol, TNT...) continuent de bouger côté serveur pendant le vote ; seuls les mobs sont figés. Leurs copies « réelles » restent visibles à leur position finale pendant le replay.
- `enableWorldReset` ne fonctionne que sur un serveur dédié lancé par le script de boucle. En solo / LAN, le reset est refusé et on retourne au jeu.
- Si le client perd la connexion plus de 4 minutes (serveur trop long à démarrer), il abandonne la reconnexion automatique.

## Si le build échoue

Le projet n'a **jamais été compilé** (le workspace où il a été écrit n'a pas accès aux serveurs de Forge et de Mojang). Les endroits les plus susceptibles de demander un ajustement sur la 1.20.1, tous dans `client/ReplayPlayer.java` et `client/GhostPlayer.java` :

- `ClientLevel#putNonPlayerEntity` (ajout des fantômes dans le monde client) ;
- `RemotePlayer#getPlayerInfo` (skin des fantômes) ;
- `LivingEntity#lerpTo` / `lerpHeadTo` (déplacement des fantômes).

Copie-colle l'erreur de compilation et elle se corrige en une ligne.
