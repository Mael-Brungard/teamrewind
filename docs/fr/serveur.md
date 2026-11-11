# Guide serveur

*Pour les personnes qui installent et administrent un serveur Team Rewind.*

**Sommaire** : [Prérequis](#prérequis) · [Compiler le .jar](#compiler-le-jar) · [Installer](#installer) · [Hébergeur avec panel](#hébergeur-avec-panel-pterodactyl-oragon-cloud) · [Liste des serveurs](#apparence-dans-la-liste-des-serveurs) · [Ce que le reset supprime](#ce-que-le-reset-supprime-et-ce-quil-garde) · [Règles du monde](#règles-du-monde) · [Départ de la partie](#départ-de-la-partie) · [Téléphones](#téléphones) · [Fichiers créés](#fichiers-créés) · [Autres mods de vie partagée](#autres-mods-de-vie-partagée) · [Mettre à jour](#mettre-à-jour)

---

## Prérequis

- **Minecraft 1.20.1**, **Forge 47.x** (testé avec 47.4.8), **Java 17**.
- Le mod doit être installé **sur le serveur ET chez chaque joueur, dans la même version** : le protocole réseau est vérifié à la connexion (version 6 pour la 0.6.x ; une 0.5 ou plus ancienne ne se connecte pas).
- Un **serveur dédié** si vous voulez l'effacement automatique du monde. En solo / LAN, tout marche sauf l'effacement : le vote ramène simplement au jeu.

---

## Compiler le .jar

Ce dépôt contient le **code source** ; le `.jar` s'obtient en compilant. Dans les deux cas, vérifiez d'abord `forge_version` dans `gradle.properties` (il doit correspondre au Forge de votre serveur, par exemple `47.4.8`).

### Option A : sans rien installer (GitHub)

1. Créez un dépôt GitHub (gratuit, privé si vous voulez) et envoyez-y **tout le contenu du dossier**, y compris le dossier caché `.github`.
2. Ouvrez l'onglet **Actions** : le workflow « Build du mod » se lance tout seul (sinon *Run workflow*).
3. Quand il est vert, ouvrez l'exécution et téléchargez l'artefact **teamrewind-jar** : un zip qui contient `teamrewind-0.8.0.jar`.
4. Workflow rouge ? Ouvrez le journal et copiez l'erreur de compilation.

### Option B : sur votre PC

Prérequis : **JDK 17** (ForgeGradle 6 n'est garanti qu'avec Java 17 ; si vous avez plusieurs Java, mettez `JAVA_HOME` sur le 17).

```
./gradlew build            (Windows : gradlew.bat build)
```

Le mod est dans `build/libs/teamrewind-0.8.0.jar`. Pour développer : `./gradlew genEclipseRuns` ou `genIntellijRuns`, puis ouvrez le dossier dans votre IDE.

---

## Installer

1. Copiez le `.jar` dans `mods/` du serveur **et** dans `mods/` de chaque joueur.
2. Dans `server.properties`, laissez `level-seed=` **vide** (une seed fixée donnerait le même monde à chaque reset). `level-name` doit rester le nom du dossier du monde (`world` par défaut).
3. **Serveur sur votre machine** : copiez `scripts/start-loop.sh` (Linux) ou `scripts/start-loop.bat` (Windows) à la racine du serveur, ouvrez-le, mettez votre version de Forge dans `FORGE=`, et **lancez le serveur avec ce script** : il relance le serveur quand le mod a demandé un reset.
4. Premier démarrage : le mod crée `config/teamrewind-common.toml` ; les valeurs par défaut conviennent pour jouer. Voir [Configuration](configuration.md).
5. Testez : `/rewind test` (opérateur) simule la mort de l'équipe ; votez ; vérifiez que le serveur redémarre sur un monde neuf. Pensez à `/rewind resetall confirm` ensuite (ou `/rewind resetstats` pour seulement l'historique) pour effacer cette fausse run.

### Hébergeur avec panel (Pterodactyl, Oragon Cloud…)

Vous n'utilisez **pas** le script de boucle : c'est le panel qui lance le serveur.

1. Onglet **Files** : envoyez le `.jar` dans `mods/`, et mettez `level-seed=` vide dans `server.properties`.
2. Quand le mod arrête le serveur pour le reset, le panel le voit comme un arrêt inattendu et le **relance tout seul si la détection de crash est active** (réglage par défaut de Pterodactyl, mais votre hébergeur peut l'avoir coupée). Testez avec `/rewind test` puis un vote : le serveur doit se relancer seul au bout de quelques secondes.
3. S'il reste éteint, le monde a quand même été vidé : cliquez sur **Start**. Les clients retentent la connexion pendant 4 minutes. Pour automatiser, créez dans **Schedules** une tâche toutes les minutes (`* * * * *`) avec l'action « Send power action : Start » : elle ne fait rien quand le serveur tourne.
4. Le fichier `restart.flag` créé à la racine reste là, sans effet : il ne sert qu'au script de boucle.

---

## Apparence dans la liste des serveurs

Ce que vos joueurs voient dans **Multijoueur** avant même de se connecter : une icône, une description sur deux lignes, le nombre de places et les joueurs en ligne. Le dossier [`server-config/`](../../server-config/) contient tout, prêt à l'emploi : l'icône, les lignes de `server.properties` et un mini-guide.

| Élément | D'où il vient |
|---|---|
| **Icône** | le fichier `server-icon.png` à la racine du serveur, **64 × 64 pixels exactement** |
| **Description** | la ligne `motd=` de `server.properties` : deux lignes, avec des couleurs |
| **Places** (`0/8`) et joueurs en ligne | `max-players` et `hide-online-players` |
| **Nom** de l'entrée | celui que **chaque joueur tape** en ajoutant le serveur : le serveur ne l'envoie pas |
| Ping, version | automatique |

### En 4 étapes

1. **Arrêtez le serveur.** Il garde ses réglages en mémoire et peut les réécrire par-dessus les vôtres.
2. Envoyez `server-icon.png` à côté de `server.properties`, à la racine (panel : onglet **Files**, bouton **Upload**). Le nom doit être exactement `server-icon.png`, en minuscules : Linux distingue les majuscules, et Windows peut cacher un `.png.png`.
3. Ouvrez `server.properties` et **remplacez seulement ces lignes** (les commentaires `#` sont facultatifs). Ne collez pas un fichier entier : vous perdriez votre port, votre whitelist, etc.

   ```
   motd=\u00A74\u00A7lTEAM REWIND \u00A7r\u00A78| \u00A7cUne vie pour tous\n\u00A77Une mort, et tout le monde \u00A74recommence\u00A77.
   max-players=8
   hide-online-players=false
   enable-status=true
   ```

4. Démarrez, puis dans Minecraft ouvrez **Multijoueur** et actualisez la liste. Vos joueurs voient :

   > **TEAM REWIND** | Une vie pour tous  
   > Une mort, et tout le monde recommence.

L'icône et la description sont lues **au démarrage** : tout changement demande un redémarrage. Le reset du mod ne touche pas à ces fichiers (il ne vide que le dossier du monde) : l'apparence survit à chaque run.

### Changer la description

Le plus simple : sur un PC avec Python 3, `python3 tools/motd.py` fabrique la ligne `motd=` à coller.

```
python3 tools/motd.py                                            # le modèle par défaut
python3 tools/motd.py directeur                                  # horreur, directeur, sobre (horror, director, plain en anglais)
python3 tools/motd.py "&4&lMon serveur" "&7Ma deuxième ligne"    # vos textes
```

Écrivez les couleurs avec `&` (`&4` rouge foncé, `&c` rouge, `&7` gris, `&8` gris foncé, `&f` blanc, `&l` gras, `&r` remise à zéro ; les autres couleurs sont dans l'en-tête du script). Il convertit tout seul ce qui piège et mesure chaque ligne : elle doit tenir en **271 pixels**, soit environ 45 caractères, sinon elle est coupée.

À la main, le fichier `server.properties` est lu en ISO-8859-1 : écrivez les caractères spéciaux en séquences, sinon un accent s'affiche « Ã© » :

| Vous voulez | Écrivez |
|---|---|
| un code de couleur (`§4`) | `\u00A74` |
| passer à la 2<sup>e</sup> ligne | `\n` |
| é è à ç ù ê | `\u00E9` `\u00E8` `\u00E0` `\u00E7` `\u00F9` `\u00EA` |

### Une autre icône

Un PNG de **64 × 64 pixels**, ni 63 ni 128 : sinon la console affiche `Couldn't load server icon` et la liste montre l'icône grise par défaut. `tools/gen_server_icon.py` (Pillow) redessine celle fournie, qui reprend le portrait du Directeur.

### Côté joueurs

Chaque joueur choisit le nom de l'entrée en ajoutant le serveur : donnez-leur le nom et l'adresse à saisir. Si vous distribuez un modpack, ajoutez le serveur une fois dans le jeu et joignez au pack le `servers.dat` obtenu (dossier du jeu) ; selon le launcher, il peut remplacer la liste d'un joueur qui en a déjà une.

---

## Ce que le reset supprime (et ce qu'il garde)

Il vide le contenu du dossier du monde **sauf** `datapacks/` et `serverconfig/`. Le reste du serveur (`mods/`, `config/`, `ops.json`, whitelist…) n'est **jamais** touché. Des garde-fous refusent de supprimer quoi que ce soit si le dossier n'est pas un monde Minecraft (présence de `level.dat`) situé dans le dossier du serveur.

Option de prudence : `archiveOldWorld = true` déplace l'ancien monde dans `rewind-archive/` au lieu de le supprimer.

Les données du **téléphone** vivent dans `teamrewind/phone/`, hors du monde : un reset n'y touche pas (voir [Téléphones](#téléphones)).

---

## Règles du monde

Un reset supprime `level.dat` : un monde neuf repartirait avec les règles par défaut de Minecraft. Le mod remet donc **à chaque démarrage du serveur et au début de chaque run** :

- **La difficulté** (section `[world]`, `difficulty`) : **`hard` par défaut** (le maximum de monstres, plus de dégâts). Valeurs : `peaceful`, `easy`, `normal`, `hard`, ou vide pour ne rien imposer. Avec `lockDifficulty = true` (défaut), si quelqu'un la change en jeu avec `/difficulty`, elle est **remise toute seule dans les 10 secondes** ; mettez `false` pour ne l'imposer qu'au démarrage et à chaque run.
- **Les règles de jeu** (`rules`) : par défaut `["naturalRegeneration=false"]` (pas de régénération naturelle : seuls pommes dorées et potions soignent). Format `"nom=valeur"` ; vous pouvez en ajouter (`"doInsomnia=false"`, `"playersSleepingPercentage=0"`…). Une liste vide `[]` n'impose rien. Une règle inconnue est signalée dans les logs (`[Team Rewind] Règle … refusée`) et ignorée.

Ces règles sont posées par les commandes vanilla `/gamerule` et `/difficulty`.

---

## Départ de la partie

Quand tous les joueurs attendus sont revenus dans le monde neuf (ou après `waitTimeoutSeconds`, ou `/rewind force`), la partie ne démarre pas d'un coup :

1. **Attente** : le monde est figé, les joueurs sont en spectateur et **ne peuvent pas s'éloigner** de plus de `waitRadius` blocs du point de départ (ni monter ou descendre trop). S'ils essaient, ils sont ramenés avec un message au-dessus de la barre d'objets.
2. **Compte à rebours** de `startCountdownSeconds` secondes (3 par défaut) : gros chiffre à l'écran, barre et son pour tout le monde. Les joueurs sont resserrés à 6 blocs du point de départ. `/rewind force` pendant l'attente lance ce compte à rebours ; une deuxième fois, il l'interrompt et démarre tout de suite.
3. **Départ** : chacun est posé sur un **point sûr** (sol plein, ni eau ni lave ni feu ni cactus, trois blocs libres au-dessus), réparti en cercle autour du point d'apparition. Pendant `spawnProtectionSeconds` secondes, les dégâts de **chute et d'étouffement** sont ignorés.

Si le point d'apparition est dans un océan ou une grotte, le mod cherche en spirale le point sûr le plus proche (jusqu'à 32 blocs) ; à défaut il utilise le point d'apparition lui-même.

---

## Téléphones

Depuis la 0.8, Team Rewind a **son propre téléphone** : il n'a plus besoin de CrazyPhone (retirez-le du modpack, sinon vous aurez deux téléphones).

**Où sont les données.** Tout vit dans `teamrewind/phone/` à la racine du serveur, **hors du dossier du monde** : un reset ne l'efface donc pas.

- `phone.json` : les comptes (un par joueur : numéro, code, contacts), les conversations et les groupes.
- `photos/` : les photos (PNG).
- `voices/` : les messages vocaux.

Le **numéro** de chaque joueur est tiré à sa première connexion et ne change plus jamais. Un contact n'est accepté que si ce numéro existe dans cette liste : c'est ce qui permet d'ajouter, sans aucune manipulation, un joueur qui a joué lors d'une run précédente.

**La voix des appels** passe par **Simple Voice Chat** (facultatif, côté serveur **et** côté joueurs). Chaque appel crée un groupe vocal **non persistant et caché** : il disparaît tout seul quand le dernier participant le quitte. Sans le mod, le téléphone marche (messages, photos, contacts, sonnerie) mais l'appel est muet. Dans `voicechat-server.properties`, laissez `enable_groups=true`.

**Commandes** (`/rewind phone …`) :

| Commande | Rôle |
|---|---|
| `give <joueurs>` (op 2) | Donne (ou redonne, avec le même numéro) un téléphone. |
| `list` (op 2) | Liste les numéros enregistrés, avec le pseudo et l'état de connexion. |
| `delete <numéro>` (op 3) | Supprime un compte (le joueur en aura un nouveau, avec un nouveau numéro, à sa prochaine connexion). |
| `wipe` puis `wipe confirm` (op 3) | Efface **tous** les téléphones : comptes, contacts, messages, photos et vocaux. |

**Pour remettre les téléphones à neuf à chaque reset** : `[phone] keepAcrossResets = false`. Pour le faire une seule fois : `/rewind phone wipe confirm`, ou arrêtez le serveur et supprimez `teamrewind/phone/`.

**Migration depuis CrazyPhone.** Les numéros et conversations de CrazyPhone ne sont **pas** repris : les joueurs reçoivent un nouveau numéro et doivent se rajouter en contact (une fois). Le dossier `teamrewind/crazyphone/` de l'ancienne version peut être supprimé. Pour garder CrazyPhone malgré tout : `[phone] useCrazyPhone = true`, et l'ancien comportement (téléphone rendu, données gardées) revient, sans le nouveau téléphone.

**Réseau.** Les photos montent par petits morceaux (limite de 300 Ko par défaut, `photoMaxKb`) et les vocaux sont enregistrés en qualité « téléphone » (8 kHz, 20 s au plus) : le trafic reste faible.

---

## Fichiers créés

À la racine du serveur :

| Fichier | Rôle |
|---|---|
| `teamrewind/history.json` | l'historique des runs (les 500 dernières), **hors du dossier du monde** : un reset ne l'efface pas |
| `teamrewind/current.json` | la run en cours (reprise automatique si le serveur redémarre en pleine run) |
| `teamrewind/director.json` | la progression de chaque joueur dans l'histoire du Directeur |
| `teamrewind/phone/phone.json` | les comptes du téléphone (numéros, contacts), les conversations et les groupes |
| `teamrewind/phone/photos/`, `voices/` | les photos (PNG) et les messages vocaux |
| `restart.flag` | demande de relance, lue et supprimée par le script de boucle |
| `rewind-expected.txt` | joueurs à attendre dans le nouveau monde, lu puis supprimé (ignoré s'il a plus de 15 min) |
| `rewind-archive/` | (si `archiveOldWorld`) les anciens mondes |

Sauvegardez `teamrewind/` si vous tenez à l'historique.

---

## Autres mods de vie partagée

Team Rewind **remplace** un mod de synchronisation des PV : retirez l'ancien, ou mettez `enableSharedHealth = false` ici si vous préférez le garder (les stats et notes marchent encore, mais les soins ne sont alors pas comptés, et si l'autre mod synchronise en infligeant de vrais dégâts à chaque joueur, ils seraient comptés plusieurs fois : à tester).

Le mod intercepte `LivingDeathEvent` avec la priorité la plus haute : la mort est annulée avant que les autres mods la voient. Si un autre mod fait mourir les joueurs autrement (PV mis à 0 directement), un filet de sécurité dans le tick serveur le détecte. En dernier recours, appelez `RewindServer.trigger(joueur, sourceDeDégâts)` depuis votre mod.

---

## Mettre à jour

1. Arrêtez le serveur. Remplacez le `.jar` dans `mods/` du serveur **et de tous les joueurs**.
2. Démarrez : les nouvelles options sont ajoutées automatiquement à vos fichiers de configuration (vos valeurs sont conservées).
3. L'historique reste lisible : les anciennes runs gardent leur ancienne note (sans quête) ; elles sont marquées comme telles dans l'onglet Quêtes.

Passage **0.5 → 0.6** : nouvelle version du protocole (6). Mettez à jour tout le monde en même temps. Nouvelles sections de configuration : `[quest]` et `difficulty`/`lockDifficulty` dans `[world]` (serveur), `lowHealthEffectSeconds` et `showQuest` (client).

Passage **0.6 → 0.7** : nouvelle version du protocole (7). Mettez à jour tout le monde en même temps. Nouvelles options : `startCountdownSeconds`, `waitRadius`, `spawnProtectionSeconds` dans `[respawn]`, et les sections `[phone]`, `[rewards]` et `[experiments]` (serveur). Les expériences en cours ne survivent pas à un redémarrage du serveur en pleine run : elles repartent de zéro.

Passage **0.7.3 → 0.8.0** : nouvelle version du protocole (10). **Mettez à jour tout le monde en même temps** (serveur et joueurs). Nouveau téléphone : retirez **CrazyPhone** du modpack, installez **Simple Voice Chat** (serveur et joueurs) si vous voulez de la voix, et lisez [Téléphones](#téléphones). Les numéros de CrazyPhone ne sont pas repris. Nouvelles options dans `[phone]` (`calls`, `groups`, `photos`, `voiceMessages`, `callVoiceMode`, `ringSeconds`, `groupMaxMembers`, `maxPhotos`, `photoMaxKb`, `voiceMessageMaxSeconds`, `useCrazyPhone`) et nouvelles touches (`N` téléphone, `M` raccrocher).

Passage **0.7.2 → 0.7.3** : le protocole ne change pas (9) ; seul le serveur a besoin de la mise à jour. Aucune nouvelle option : la réinscription des numéros au registre de CrazyPhone suit `[phone] keepAcrossResets`.

Passage **0.7.1 → 0.7.2** : nouvelle version du protocole (9). Mettez à jour tout le monde en même temps. Nouvelle section `[compass]` (serveur, `enabled`) et option `showCompass` (client). Le serveur envoie désormais la position des joueurs en vie deux fois par seconde (coupez-le avec `[compass] enabled = false`).

Passage **0.7.0 → 0.7.1** : nouvelle version du protocole (8). Mettez à jour tout le monde en même temps. Nouvelles options dans `[experiments]` : `perRun` et `giveUpMinutes`. Les valeurs par défaut de `firstDelayMinutes` (4 → 8) et `gapMinutes` (3 → 10) changent, mais **un fichier de configuration existant garde ses anciennes valeurs** : modifiez-les à la main (ou supprimez `teamrewind-common.toml` pour le régénérer) si vous voulez les nouvelles.

---

## Dépannage rapide

Voir la [FAQ](faq.md). Pour un build qui échoue, les endroits les plus susceptibles de demander un ajustement sur la 1.20.1 sont listés en bas de la FAQ.
