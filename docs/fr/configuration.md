# Configuration et commandes

Deux fichiers sont créés au premier lancement, dans le dossier `config/` :

- **`teamrewind-common.toml`** : réglages **du serveur** (la vie partagée, le reset, la quête, la difficulté, le Directeur, le replay…). Sur un serveur dédié, c'est le fichier du serveur qui compte.
- **`teamrewind-client.toml`** : réglages **de chaque joueur** (affichage, volumes, effets, accessibilité).

Modifiez-les serveur arrêté (ou rechargez en redémarrant). Les options absentes sont ajoutées automatiquement avec leur valeur par défaut ; les valeurs invalides sont ramenées à la valeur par défaut.

**Sommaire** : [Serveur](#serveur-teamrewind-commontoml) · [Joueur](#joueur-teamrewind-clienttoml) · [Commandes](#commandes) · [Touches](#touches) · [Personnaliser le Directeur](#personnaliser-le-directeur) · [Régénérer sons et textures](#régénérer-les-sons-et-les-textures)

---

## Serveur (`teamrewind-common.toml`)

### `[reset]` : effacement du monde

| Option | Défaut | Rôle |
|---|---|---|
| `enableWorldReset` | `true` | Après le vote, le serveur s'arrête et **supprime** le contenu du dossier du monde. `false` = le vote ramène juste au jeu. Nécessite un redémarrage automatique (voir [guide serveur](serveur.md)). |
| `archiveOldWorld` | `false` | Déplace l'ancien monde dans `rewind-archive/` au lieu de le supprimer. |
| `preservedFolders` | `["datapacks", "serverconfig"]` | Dossiers du monde **jamais** supprimés. |
| `restartCountdownSeconds` | `5` (0–60) | Compte à rebours entre le dernier vote et l'arrêt. |
| `voteTimeoutSeconds` | `0` (0–3600) | Redémarre tout seul après ce délai si tout le monde n'a pas voté. `0` = jamais. |

### `[respawn]` : retour dans le nouveau monde

| Option | Défaut | Rôle |
|---|---|---|
| `waitForPlayers` | `true` | Le nouveau monde reste figé tant que tous les joueurs ne sont pas revenus, puis tout le monde démarre en même temps. |
| `waitTimeoutSeconds` | `90` (10–600) | Démarre quand même après ce délai s'il manque quelqu'un. |
| `startCountdownSeconds` | `3` (0–10) | Quand tout le monde est revenu, un **compte à rebours** (titre, barre et son) précède le départ. `0` = départ immédiat. |
| `waitRadius` | `24` (8–128) | Pendant l'attente, les joueurs (spectateurs) ne peuvent pas s'éloigner de plus de ce nombre de blocs du point de départ (6 blocs pendant le compte à rebours). |
| `spawnProtectionSeconds` | `6` (0–60) | Après le départ, les dégâts de **chute et d'étouffement** sont ignorés pendant ce délai (les autres dégâts restent normaux). |

Au départ, chaque joueur est posé sur un **point sûr** près du point d'apparition du monde (sol plein, ni eau, ni lave, ni feu, de la place pour la tête), réparti en cercle pour ne pas empiler tout le monde.

### `[phone]` : le téléphone

Le téléphone de Team Rewind (objet `teamrewind:phone`). Les appels ont de la voix si **Simple Voice Chat** est installé sur le serveur et chez les joueurs.

| Option | Défaut | Rôle |
|---|---|---|
| `enabled` | `true` | Le téléphone existe. `false` = aucun téléphone (ni objet, ni touche). |
| `required` | `true` | Chaque joueur a **toujours** un téléphone : donné à l'arrivée, rendu (même numéro) 10 secondes après qu'il l'ait perdu. |
| `keepAcrossResets` | `true` | Numéros, contacts, groupes, conversations, photos et vocaux sont **gardés** d'une run à l'autre (dossier `teamrewind/phone/`, hors du monde). `false` = tout repart de zéro à chaque reset (les numéros restent attribués à la première connexion). |
| `calls` | `true` | Autorise les appels (sonnerie + voix). |
| `groups` | `true` | Autorise les groupes de discussion (et les appels de groupe). |
| `photos` | `true` | Autorise l'appareil photo, la galerie et l'envoi de photos. |
| `voiceMessages` | `true` | Autorise les messages vocaux. |
| `callVoiceMode` | `1` (0–2) | Voix à la prise d'appel : `0` fermé, `1` discret, `2` ouvert. Chacun peut ensuite changer pendant l'appel. |
| `ringSeconds` | `30` (5–120) | Durée de la sonnerie avant un appel manqué. |
| `groupMaxMembers` | `12` (2–40) | Taille maximale d'un groupe. |
| `maxPhotos` | `100` (5–1000) | Photos gardées par joueur (les plus anciennes, hors favorites, disparaissent). |
| `photoMaxKb` | `300` (50–900) | Poids maximal d'une photo envoyée au serveur. |
| `voiceMessageMaxSeconds` | `20` (3–60) | Durée maximale d'un message vocal. |
| `useCrazyPhone` | `false` | **Ancien mode** : utiliser le mod CrazyPhone à la place (Team Rewind ne fait alors que lui rendre ses téléphones et garder ses données). Déconseillé : retirez CrazyPhone du modpack. |

### `[rewards]` : coups de pouce du Directeur

| Option | Défaut | Rôle |
|---|---|---|
| `enabled` | `true` | À chaque acte de la quête et à chaque expérience réussie, **le joueur qui l'accomplit** (et lui seul) reçoit une petite récompense : une pile de nourriture, d'or, une potion ou une pomme en or. |
| `amountPercent` | `100` (0–300) | Quantités en pourcentage (`50` = moitié moins, `0` = aucune récompense). Au moins 1 de chaque objet tant qu'elle n'est pas à 0. |

### `[experiments]` : expériences du Directeur (quêtes annexes)

| Option | Défaut | Rôle |
|---|---|---|
| `enabled` | `true` | Le Directeur propose des expériences annexes **seulement quand l'équipe en a besoin** (faim, blessures sans soin, noir sans torche), une à la fois, contre un petit dépannage. |
| `firstDelayMinutes` | `8` (0–120) | Minutes de jeu avant que le Directeur commence à surveiller les besoins. |
| `gapMinutes` | `10` (0–120) | Minutes de répit minimum entre la fin d'une expérience et l'annonce possible de la suivante. |
| `perRun` | `5` (1–15) | Nombre maximum d'expériences par run, tirées au sort parmi les quinze (un peu de chaque besoin). Il en propose souvent moins. |
| `giveUpMinutes` | `25` (0–240) | Minutes au bout desquelles le Directeur abandonne une expérience que personne ne réussit (sans récompense). `0` = jamais. |

### `[compass]` : boussole des coéquipiers

| Option | Défaut | Rôle |
|---|---|---|
| `enabled` | `true` | Le serveur envoie la position des joueurs en vie (deux fois par seconde) ; chacun voit sur sa barre d'expérience un point de couleur par coéquipier, qui indique sa direction. `false` = pas de boussole pour personne (aucune position n'est envoyée). |

### `[health]` : vie partagée

| Option | Défaut | Rôle |
|---|---|---|
| `enableSharedHealth` | `true` | Ce mod gère la barre de vie partagée. **Mettez `false` si vous gardez un autre mod de synchro des PV** (sinon les deux se battent). |
| `sharedMaxHealth` | `20.0` (2–200) | PV de la barre partagée (20 = 10 cœurs). |
| `scaleRegenByPlayers` | `true` | La régénération **naturelle** est divisée par le nombre de joueurs. Sans effet quand elle est coupée : pommes dorées et potions soignent alors leur valeur entière. |

### `[world]` : règles imposées au monde

| Option | Défaut | Rôle |
|---|---|---|
| `rules` | `["naturalRegeneration=false"]` | Règles de jeu (`/gamerule`) **réappliquées à chaque démarrage du serveur et à chaque nouvelle run**. Format `"nom=valeur"`. Liste vide `[]` = rien d'imposé. Une règle inconnue est ignorée (signalée dans les logs). |
| `difficulty` | `"hard"` | **Difficulté imposée** à chaque démarrage et à chaque run : `"peaceful"`, `"easy"`, `"normal"`, `"hard"`, ou `""` pour ne rien imposer. Difficile = le maximum de monstres, qui frappent plus fort. |
| `lockDifficulty` | `true` | Si quelqu'un change la difficulté en jeu, elle est **remise dans les 10 secondes**. `false` = imposée seulement au démarrage et à chaque run. |

Exemple : `rules = ["naturalRegeneration=false", "doInsomnia=false", "playersSleepingPercentage=0"]`.

### `[quest]` : la quête du Dragon

| Option | Défaut | Rôle |
|---|---|---|
| `enabled` | `true` | Suivi des neuf actes et notation relative au Dragon. `false` = retour à l'ancienne notation (conduite seule), plus d'objectif ni de panneau. |
| `endRunOnVictory` | `true` | Quand le Dragon meurt, la run se termine en **victoire** (cinématique, replay, note finale, vote). `false` = l'équipe continue de jouer ; la run se terminera à sa mort, la victoire comptant dans la note. |
| `victoryDelaySeconds` | `12` (0–120) | Délai entre la mort du Dragon et l'écran de victoire (le temps de le voir tomber et de ramasser l'expérience). |

### `[horror]` : frayeurs (le « Directeur de la Peur »)

| Option | Défaut | Rôle |
|---|---|---|
| `enableScares` | `true` | `false` = aucune frayeur. **Aucune ne fait de dégâts.** |
| `scareMinSeconds` | `150` (20–3600) | Délai minimum entre deux frayeurs pour un joueur. |
| `scareMaxSeconds` | `420` (30–7200) | Délai maximum (plus la vie est basse, plus on se rapproche du minimum). |
| `scareIntensity` | `2` (1–3) | `1` discret (sons lointains), `2` normal, `3` cauchemar (flashs, cris, noirceur plus longue, jumpscare). |
| `scareDarkness` | `true` | Autorise l'effet Noirceur (jamais déclenché avec un monstre hostile à moins de 24 blocs). |
| `scareFakeChat` | `true` | Autorise les faux messages `<???>` dans le chat. |
| `scareSounds` | `true` | Autorise les sons dans le dos du joueur. |

La première frayeur n'arrive jamais dans la minute qui suit le départ de la run, et jamais deux fois la même de suite.

### `[director]` : le personnage du Directeur

| Option | Défaut | Rôle |
|---|---|---|
| `enableDirector` | `true` | `false` = il ne dit plus rien du tout (même pas la visite guidée). |
| `tutorial` | `true` | Les astuces de découverte (accueil, règle des soins, premier replay, vote, renaissance), une seule fois par joueur. La visite guidée `/rewind story` marche même si c'est désactivé. |
| `roasts` | `true` | Les piques (vie basse, gros coup, tir ami, stagnation), les commentaires de la quête et la critique de fin de run. |
| `frequency` | `2` (1–3) | `1` rare, `2` normal, `3` bavard : chance qu'un événement déclenche une pique. |
| `roastGapSeconds` | `240` (30–3600) | Délai minimum entre deux piques pour toute l'équipe. |
| `maxRoastsPerRun` | `5` (0–100) | Plafond de piques par run (hors astuces, commentaires d'actes et critique de fin de run). |

> Ces valeurs sont celles d'une configuration neuve : un fichier `teamrewind-common.toml` existant garde les anciennes (150 s et 8 piques en 0.6.0). Modifiez-les à la main si vous voulez le Directeur plus discret.

### `[stats]`

| Option | Défaut | Rôle |
|---|---|---|
| `minRunSeconds` | `30` (0–600) | Une run plus courte (test avec `/rewind test`) est marquée « essai » : visible dans l'historique, exclue des classements. |

### `[replay]`

| Option | Défaut | Rôle |
|---|---|---|
| `replaySeconds` | `15` (5–60) | Durée du replay (secondes gardées en mémoire avant la mort). |
| `recordRadius` | `64` (16–128) | Rayon (blocs) autour de **chaque joueur** dans lequel les entités sont enregistrées. |
| `endHoldSeconds` | `3` (0–20) | Pause sur la dernière image avant que le replay reboucle. |
| `maxReplayKilobytes` | `3072` (256–16384) | Taille maximale (Ko, compressée) envoyée à chaque joueur ; au-delà, le début du replay est raccourci. |

---

## Joueur (`teamrewind-client.toml`)

| Section | Option | Défaut | Rôle |
|---|---|---|---|
| *(racine)* | `showHud` | `true` | Suivi de run en haut à gauche (la touche `G` le bascule). |
| *(racine)* | `hudStyle` | `"minimal"` | `"minimal"` = une petite ligne discrète (temps, PV perdus, note) et l'acte en cours ; `"full"` = l'ancien panneau complet avec une ligne par joueur. |
| *(racine)* | `showQuest` | `true` | Affiche l'objectif en cours (la quête du Dragon) et l'expérience en cours sous le suivi de run. |
| *(racine)* | `showCompass` | `true` | Affiche sur la barre d'expérience un petit point de couleur par coéquipier (sa direction). Rien d'autre n'est affiché. |
| *(racine)* | `language` | `"fr"` | Langue des textes du mod : `"fr"` (défaut), `"en"`, ou `"auto"` pour suivre la langue du jeu (anglais pour toute langue autre que le français). Le texte de Minecraft lui-même (noms d'objets, noms des touches) reste dans la langue du jeu. |
| `[audio]` | `uiVolume` | `1.0` (0–2) | Sons d'interface (`0` = muet). |
| `[audio]` | `ambienceVolume` | `0.45` (0–1) | Nappe angoissante du replay, des stats et de l'écran d'accueil (`0` = aucune). |
| `[audio]` | `heartbeatVolume` | `0.8` (0–1) | Battement de cœur quand la vie est basse (`0` = aucun). |
| `[fx]` | `lowHealthEffects` | `true` | Vignette rouge, battements de cœur et respiration quand la vie est basse. |
| `[fx]` | `lowHealthEffectSeconds` | `4.0` (0–60) | Durée à pleine intensité après un coup, puis les effets **s'estompent** (il ne reste qu'un filet rouge discret, sans son). `0` = ne s'allument jamais, `60` = presque jamais estompés. |
| `[fx]` | `bloodOverlay` | `true` | Éclaboussures de sang à chaque coup. |
| `[fx]` | `screenShake` | `true` | Tremblements de caméra. |
| `[fx]` | `vhsNoise` | `true` | Neige, lignes de balayage et « tracking » sur le replay. |
| `[fx]` | `jumpscares` | `true` | Rares images-chocs dans les menus (au plus une par quart d'heure). |
| `[fx]` | `reduceFlashing` | `false` | **Accessibilité** : coupe flashs, clignotements, tremblements et jumpscares. |
| `[director]` | `popup` | `true` | Petite bulle pixel-art du Directeur (`false` = ses phrases n'apparaissent que dans le chat). |
| `[director]` | `chatCopy` | `true` | Garde une copie de ce qu'il dit dans le chat. |
| `[director]` | `voiceVolume` | `0.9` (0–1.5) | Volume de sa voix (`0` = muet). |
| `[title]` | `enabled` | `true` | Remplace l'écran d'accueil de Minecraft par celui de Team Rewind (`false` = l'écran d'origine). Si un autre mod l'a déjà remplacé, le sien est gardé. |
| `[title]` | `packName` | `""` | Nom du modpack, écrit sous le logo. Vide = rien. |
| `[title]` | `packVersion` | `""` | Version du modpack, écrite après son nom. |
| `[title]` | `tagline` | `""` | Phrase sous le logo. Vide = « Une vie. Pour tous. » (suit `language`). |
| `[title]` | `serverAddress` | `""` | Adresse du serveur du modpack (`jeu.exemple.fr` ou `jeu.exemple.fr:25566`). Renseignée, elle ajoute un bouton **Rejoindre** tout en haut du menu qui s'y connecte directement. Vide = pas de bouton. |
| `[title]` | `serverName` | `""` | Nom affiché sur ce bouton. Vide = l'adresse. |
| `[title]` | `hideRealms` | `true` | Cache le bouton Minecraft Realms. |
| `[title]` | `directorLines` | `true` | Le Directeur parle sur l'écran d'accueil (bienvenue, remarques sur les boutons). `false` = il se contente de regarder. |
| `[title]` | `ambience` | `true` | Remplace la musique du menu de Minecraft par la nappe angoissante du mod (volume : `ambienceVolume`). Avec `ambienceVolume = 0`, la musique d'origine reste. |

Pour un modpack : mettez `packName`, `packVersion` et `serverAddress` dans le fichier `config/teamrewind-client.toml` livré avec le pack, les joueurs l'auront déjà rempli.

---

## Commandes

| Commande | Qui | Effet |
|---|---|---|
| `/rewind vote` | tous | Vote pour recommencer. |
| `/rewind quest` | tous | Affiche dans le chat l'avancée de la quête (actes franchis, temps, qui ; actes restants et indices). |
| `/rewind story` | tous | Lance la **visite guidée** du Directeur : le concept et les bases du mod (≈ 2 min). |
| `/rewind story stop` | tous | Fait taire le Directeur tout de suite. |
| `/rewind director skip` | tous | Coupe les astuces du Directeur pour soi. |
| `/rewind director again` | tous | Rétablit ses astuces (accueil, soins, replay, vote, renaissance), pour soi. |
| `/rewind test` | op (niveau 2) | Simule la mort de l'équipe, pour tester sans mourir. |
| `/rewind force` | op (niveau 2) | Force le redémarrage (joueur AFK qui bloque le vote) ou le départ (attente d'un joueur). |
| `/rewind abort` | op (niveau 2) | Annule replay / vote / attente et rend le jeu aux joueurs. |
| `/rewind quest complete <1-9>` | op (niveau 2) | Valide à la main un acte de la quête (test, ou acte non détecté), crédité à l'opérateur qui tape la commande. Valider l'acte IX termine la run en victoire. |
| `/rewind story all` | op (niveau 2) | Lance la visite guidée pour toute l'équipe. |
| `/rewind scare [joueurs] [type]` | op (niveau 2) | **Envoie une frayeur** aux joueurs ciblés (sans cible : à vous-même, pour tester). Types : `screamer` (défaut : image-choc, cri dans le dos et secousse), `steps`, `knock`, `drag`, `musicbox`, `scream`, `whisper`, `chat`, `flicker`, `eyes`, `static`, `darkness`, `shake`, `random` (une petite au hasard). Aucun dégât. Exemples : `/rewind scare` (vous), `/rewind scare Steve` (un screamer à Steve), `/rewind scare @a eyes` (tout le monde). |
| `/rewind experiment` | op (niveau 2) | Affiche l'expérience du Directeur en cours et celles à venir. `/rewind experiment complete` la valide à la main (récompense comprise), `/rewind experiment skip` la saute. |
| `/rewind director test [0-7]` | op (niveau 2) | Joue tout de suite une astuce (0 accueil, 2 soins, 5 replay, 6 vote, 7 renaissance) sans toucher à la progression ou, avec un autre numéro ou sans numéro, une pique au hasard. |
| `/rewind resetstats` | op (niveau 3) | Efface tout l'historique des runs (utile après vos tests). |
| `/rewind resetall confirm` | op (niveau 3) | **Remise à zéro complète** : efface toutes les runs passées, remet la run en cours au numéro 1 (stats, quête et barre de vie neuves), efface la progression du Directeur et relance la visite guidée pour tout le monde. Irréversible ; le monde et les inventaires ne sont pas touchés. Sans `confirm`, la commande n'affiche qu'un avertissement. |
| `/rewind director reset` | op (niveau 3) | Efface seulement la progression du Directeur (tout le monde retrouve ses astuces). |

## Touches

Modifiables dans *Options → Contrôles → Team Rewind*.

| Touche | Action |
|---|---|
| `H` | Statistiques (partout) |
| `G` | Afficher / masquer le suivi de run |
| `K` | Voter |
| `V` (+`Maj`) | Replay : filtre suivant (précédent) |
| `C` (+`Maj`) | Replay : joueur suivant (précédent) |
| `B` | Replay : vitesse |
| `R` | Replay : revoir depuis le début |
| `Espace`, `←`, `→` | Replay : lecture/pause, ±1 s (`Maj` : ±5 s) — fixes |

---

## Personnaliser le Directeur

Toutes ses phrases sont dans les fichiers de langue (`assets/teamrewind/lang/fr_fr.json`, `en_us.json`), clés `teamrewind.director.*`. Un **resource pack** peut les remplacer ou en ajouter, sans recompiler.

- Chaque phrase est une **liste de variantes** : `cle.0`, `cle.1`, `cle.2`… Le mod en choisit une au hasard sans répéter la dernière. Ajoutez simplement `cle.N` avec le numéro suivant. Les numéros doivent se suivre sans trou.
- Le texte commence par une **étiquette d'humeur** qui règle le visage et la voix : `[c]` froid, `[m]` moqueur, `[r]` furieux, `[g]` ravi.
- Les `%1$s`, `%2$s`… sont remplacés par des valeurs (nom du joueur, temps, note…). Pour écrire un `%` littéral, doublez-le : `%%`.
- Familles de clés : `ch0`, `ch2a`, `ch2b`, `ch5`, `ch6`, `ch7` (astuces), `story.*` (la visite guidée : une phrase par clé, dans l'ordre `intro`, `concept`, `health`, `heal.a`/`heal.b`, `quest`, `score`, `hud`, `scares`, `death`, `filters`, `vote`, `reborn`, `outro`), `quest.<acte>.N` (l'étape du récit à chaque acte franchi, et `quest.<acte>.slow.N` quand l'équipe a été trop lente : `iron`, `diamond`, `nether`, `fortress`, `blaze`, `eye`, `stronghold`, `end`, `dragon`), `quest.next.N` et `quest.stall.N`, `roast.*` (piques), `roast.end.*` (critique de fin de run, dont `victory`, `q0`–`q3`).
- Les noms et indices de la quête sont dans `teamrewind.quest.<acte>` et `teamrewind.quest.<acte>.hint`.
- Le portrait vient de `tools/gen_director_art.py` (24 × 30 pixels, 3 bouches).

## Régénérer les sons et les textures

Tous les assets sont **générés par des scripts** (aucun fichier externe) : `tools/gen_sounds.py` (numpy, scipy et ffmpeg), `tools/gen_textures.py` et `tools/gen_director_art.py` (Pillow, numpy), plus `tools/gen_server_icon.py` (l'icône de la liste des serveurs, Pillow). Les fichiers générés sont déjà inclus dans le projet ; relancez un script seulement si vous voulez les modifier. `gen_sounds.py --only nom1,nom2` ne régénère que les sons demandés.
