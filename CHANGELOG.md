# Historique des versions

🇫🇷 Français · [🇬🇧 English](CHANGELOG.en.md)

## 0.6.0 · « Le seul but »

**La run a enfin un objectif : tuer l'Ender Dragon.**

- **Quête du Dragon** : neuf actes suivis pour toute l'équipe (fer, diamant, Nether, forteresse du Nether, bâton de Blaze, Œil d'Ender, forteresse enterrée, l'End, le Dragon), détectés par les progrès vanilla (aucun fichier de données à installer). Panneau d'objectif à l'écran, bandeau à chaque acte, message dans le chat, nouvel onglet **Quête** dans les stats (`H`), commande `/rewind quest`.
- **Notation relative au Dragon** : la note d'une run dépend de sa progression (60 % pour l'équipe, 50 % pour un joueur), du rythme et de la conduite. Note en direct « ? » pendant les 4 premières minutes. Nouvelles récompenses : **Le Pionnier**, **Tueur de Dragon**. Les anciennes runs gardent leur formule.
- **Victoire** : la mort du Dragon termine la run en victoire (cinématique dorée, replay, note finale, vote). Réglable (`endRunOnVictory`).
- **Le Directeur guide la quête** : nouveau chapitre « III · Le seul but » (le tutoriel passe à 10 chapitres), commentaires à chaque acte puis annonce du suivant, relances quand l'équipe stagne, critique de fin de run qui dit jusqu'où vous êtes allés.
- **Difficulté Difficile imposée** à la création du monde et à chaque run (`[world] difficulty`, `lockDifficulty`).
- **Effets de vie basse atténués** : cœur qui bat, respiration et vignette restent ≈ 4 s à pleine intensité puis s'estompent (un filet rouge discret reste), un nouveau coup les rallume. Option `lowHealthEffectSeconds`.
- **Filtres du replay refaits, avec une vraie utilité** : *Net*, *Nuit* (vraie vision nocturne), *Menaces* (monstres lumineux à travers les murs avec leur nom + compteur), *Blessures* (chaque coup reçu repéré sur la timeline et listé, clic pour y sauter). Barre de filtres visible au-dessus de la timeline, qui clignote au début du replay, tooltip, `Maj`+`V` pour revenir en arrière. Les anciens filtres décoratifs (Cassette, Sang, Cendres) sont supprimés.
- **Replay : le corps entier des joueurs** est maintenant visible (avant, seule la tête apparaissait).
- **Son de fermeture du menu** remplacé (l'ancien ressemblait à un pet) ; nouveaux sons pour la quête et le changement de filtre (40 sons au total).
- **Documentation complète** (FR + EN) : guide du joueur, guide serveur, configuration, FAQ.
- **Protocole réseau 6** : mettez à jour le serveur **et** tous les clients en même temps.
- Nouvelles options : serveur `[quest]` (`enabled`, `endRunOnVictory`, `victoryDelaySeconds`), `[world]` (`difficulty`, `lockDifficulty`) ; client `showQuest`, `lowHealthEffectSeconds`. Nouvelle commande `/rewind quest [complete N]`, `/rewind director test` accepte 0–9.

## 0.5.0 · « Le Directeur »

- Le Directeur devient un **personnage** : docteur fou pixel-art dans un moniteur de surveillance, voix de borborygmes, tutoriel d'horreur en 9 chapitres, piques et critique du tableau des scores.
- Nouvelles options `[director]` (serveur et client), commandes `/rewind director …`, 4 nouveaux sons (38 au total), fichier `teamrewind/director.json`.
- Nouvelle version du protocole.

## 0.4.1

- Dégâts « infinis » (`/kill`, vide) corrigés : seuls les PV réellement perdus sont comptés. Anciennes runs réparées automatiquement. Nombres plafonnés à 9999.9 dans l'interface.

## 0.4.0 · « Édition Horreur »

- Refonte graphique complète (VHS/cimetière), sons d'interface, cinématique de mort, filtres de caméra, bougies de vote, sang à l'écran, battements de cœur, frayeurs, surprises cachées, option « moins de flashs ». Replay lancé ≈ 5 s après la mort.

## 0.3.1

- ATH corrigé ; régénération naturelle coupée sur chaque nouveau monde (`[world] rules`) ; workflow GitHub indépendant de `gradle-wrapper.jar`.
