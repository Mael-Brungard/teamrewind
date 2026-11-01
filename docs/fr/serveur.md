# Guide serveur

*Pour les personnes qui installent et administrent un serveur Team Rewind.*

**Sommaire** : [Prérequis](#prérequis) · [Compiler le .jar](#compiler-le-jar) · [Installer](#installer) · [Hébergeur avec panel](#hébergeur-avec-panel-pterodactyl-oragon-cloud) · [Ce que le reset supprime](#ce-que-le-reset-supprime-et-ce-quil-garde) · [Règles du monde](#règles-du-monde) · [Fichiers créés](#fichiers-créés) · [Autres mods de vie partagée](#autres-mods-de-vie-partagée) · [Mettre à jour](#mettre-à-jour)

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
3. Quand il est vert, ouvrez l'exécution et téléchargez l'artefact **teamrewind-jar** : un zip qui contient `teamrewind-0.6.2.jar`.
4. Workflow rouge ? Ouvrez le journal et copiez l'erreur de compilation.

### Option B : sur votre PC

Prérequis : **JDK 17** (ForgeGradle 6 n'est garanti qu'avec Java 17 ; si vous avez plusieurs Java, mettez `JAVA_HOME` sur le 17).

```
./gradlew build            (Windows : gradlew.bat build)
```

Le mod est dans `build/libs/teamrewind-0.6.2.jar`. Pour développer : `./gradlew genEclipseRuns` ou `genIntellijRuns`, puis ouvrez le dossier dans votre IDE.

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

## Ce que le reset supprime (et ce qu'il garde)

Il vide le contenu du dossier du monde **sauf** `datapacks/` et `serverconfig/`. Le reste du serveur (`mods/`, `config/`, `ops.json`, whitelist…) n'est **jamais** touché. Des garde-fous refusent de supprimer quoi que ce soit si le dossier n'est pas un monde Minecraft (présence de `level.dat`) situé dans le dossier du serveur.

Option de prudence : `archiveOldWorld = true` déplace l'ancien monde dans `rewind-archive/` au lieu de le supprimer.

---

## Règles du monde

Un reset supprime `level.dat` : un monde neuf repartirait avec les règles par défaut de Minecraft. Le mod remet donc **à chaque démarrage du serveur et au début de chaque run** :

- **La difficulté** (section `[world]`, `difficulty`) : **`hard` par défaut** (le maximum de monstres, plus de dégâts). Valeurs : `peaceful`, `easy`, `normal`, `hard`, ou vide pour ne rien imposer. Avec `lockDifficulty = true` (défaut), si quelqu'un la change en jeu avec `/difficulty`, elle est **remise toute seule dans les 10 secondes** ; mettez `false` pour ne l'imposer qu'au démarrage et à chaque run.
- **Les règles de jeu** (`rules`) : par défaut `["naturalRegeneration=false"]` (pas de régénération naturelle : seuls pommes dorées et potions soignent). Format `"nom=valeur"` ; vous pouvez en ajouter (`"doInsomnia=false"`, `"playersSleepingPercentage=0"`…). Une liste vide `[]` n'impose rien. Une règle inconnue est signalée dans les logs (`[Team Rewind] Règle … refusée`) et ignorée.

Ces règles sont posées par les commandes vanilla `/gamerule` et `/difficulty`.

---

## Fichiers créés

À la racine du serveur :

| Fichier | Rôle |
|---|---|
| `teamrewind/history.json` | l'historique des runs (les 500 dernières), **hors du dossier du monde** : un reset ne l'efface pas |
| `teamrewind/current.json` | la run en cours (reprise automatique si le serveur redémarre en pleine run) |
| `teamrewind/director.json` | la progression de chaque joueur dans l'histoire du Directeur |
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
3. L'historique reste lisible : les anciennes runs gardent leur ancienne note (sans quête) ; elles sont marquées comme telles dans l'onglet Quête.

Passage **0.5 → 0.6** : nouvelle version du protocole (6). Mettez à jour tout le monde en même temps. Nouvelles sections de configuration : `[quest]` et `difficulty`/`lockDifficulty` dans `[world]` (serveur), `lowHealthEffectSeconds` et `showQuest` (client).

---

## Dépannage rapide

Voir la [FAQ](faq.md). Pour un build qui échoue, les endroits les plus susceptibles de demander un ajustement sur la 1.20.1 sont listés en bas de la FAQ.
