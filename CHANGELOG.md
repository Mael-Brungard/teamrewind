# Historique des versions

🇫🇷 Français · [🇬🇧 English](CHANGELOG.en.md)

## 0.7.0 · « Les expériences du Directeur »

**Un départ propre, des téléphones qui survivent aux resets, des frayeurs à la demande, et un Directeur qui paie (un peu) ses cobayes.**

- **Départ en douceur** : quand tout le monde est revenu dans le monde neuf, un **compte à rebours de 3 secondes** (gros chiffre, barre, son) précède le départ. Tout le monde est alors posé sur un **point sûr** (sol plein, ni eau, ni lave, ni feu, de la place pour la tête) autour du point d'apparition : plus de chute de plusieurs blocs ni d'étouffement dans la roche. Les dégâts de chute et d'étouffement sont de plus ignorés pendant 6 secondes après le départ. Réglages : `startCountdownSeconds`, `spawnProtectionSeconds`.
- **Plus d'exploration pendant l'attente** : les joueurs en spectateur ne peuvent plus s'éloigner de plus de 24 blocs du point de départ (`waitRadius`), ni monter ou descendre trop ; le Directeur les retient avec un message. `/rewind force` pendant l'attente lance le compte à rebours.
- **CrazyPhone obligatoire et conservé** : avec le mod CrazyPhone installé, chaque joueur a toujours un téléphone dans son inventaire. S'il le perd, le Directeur le lui **rend avec le même numéro** (au plus 4 fois par run). Au reset du monde, les données de CrazyPhone (**numéros, contacts, groupes, conversations, photos**) sont copiées avant l'effacement puis remises dans le monde neuf. Section `[phone]`, tout se désactive.
- **`/rewind scare [joueurs] [type]`** (op) : déclenche à la demande une frayeur sur un joueur ou toute l'équipe. Par défaut un vrai **screamer** (image-choc, cri dans le dos, secousse) ; douze autres types (pas, coups, boîte à musique, yeux, noirceur…) ou `random`. Aucun dégât.
- **Aumônes du Directeur** : à chaque acte de la quête, chaque joueur en vie reçoit un petit coup de pouce (pommes, lingots d'or, potion de résistance au feu, de soin, de chute amortie, pommes en or). Quelques pommes, une poignée d'or, deux pommes en or sur toute la quête : ça aide à tenir, ça ne remplace pas la régénération naturelle. Section `[rewards]` (`amountPercent` pour doser).
- **Expériences du Directeur** (quêtes annexes) : huit missions proposées une à une (dormir, faire naître un bébé animal, commercer, préparer une potion, abattre dix monstres, dévier une flèche au bouclier, enchanter, guérir un villageois zombie), chacune avec son texte de l'histoire et sa récompense pour toute l'équipe. Sans limite de temps, dans un ordre qui change à chaque run (les plus simples d'abord). Un progrès déjà obtenu avant la run ne compte pas. Section `[experiments]` ; `/rewind experiment` (op) pour les voir, les valider ou les sauter.
- Protocole réseau **7** : mettez à jour le serveur et tous les joueurs en même temps.
- À savoir : les expériences en cours ne survivent pas à un redémarrage du serveur en pleine run ; `/rewind quest complete` et `/rewind experiment complete` donnent aussi les récompenses ; `/rewind resetall` ne touche pas aux téléphones ([comment les remettre à neuf](docs/fr/serveur.md#téléphones-crazyphone)).

## 0.6.3 · « La salle d'observation »

**Un écran d'accueil d'horreur, et de quoi y mettre le nom du modpack.**

- **Nouvel écran d'accueil** : le menu principal de Minecraft devient la salle d'observation du Directeur. Fond noir qui respire, portrait du Directeur qui sort de l'ombre (ses yeux suivent la souris), logo « TEAM REWIND » qui saigne et rembobine, horodatage de cassette, boutons rangés en lignes de menu à gauche, lumière qui vacille et qui saute de temps en temps, nappe angoissante à la place de la musique du menu. Dessiné sans texture supplémentaire.
- **Le Directeur parle sur l'accueil** : bienvenue (un autre texte en pleine nuit), remarques occasionnelles, et un commentaire quand on s'attarde sur un bouton. Même ton que le reste.
- **Pensé pour les modpacks** : section `[title]` du fichier client avec le nom et la version du modpack sous le logo, une phrase d'accroche, et un bouton **Rejoindre** vers le serveur du pack (`serverAddress`). Les boutons ajoutés par d'autres mods restent utilisables ; si un autre mod remplace déjà l'écran d'accueil, c'est le sien qui reste. `enabled = false` rend l'écran d'origine.
- Accessibilité : `reduceFlashing` coupe les clignotements, glitchs et frayeurs de l'accueil ; `jumpscares = false` coupe la frayeur.
- Réseau inchangé (protocole 6) : le serveur n'est pas concerné.

## 0.6.2 · « L'ordure du Directeur »

- **Le Directeur est devenu trash** : toutes ses répliques (français et anglais) sont réécrites sans filtre, avec insultes, jurons et violence de film d'horreur. **Langage grossier** : `enableDirector = false` le coupe, un resource pack peut réécrire ses phrases.
- **Une histoire qui suit la quête** : à chaque acte franchi, une étape du récit (le fer et l'expérience qui commence, le Nether « mon jardin », la forteresse et ses anciens cobayes, la cave du Dragon, l'End sans retour, la mort de sa pièce maîtresse), puis l'annonce de l'acte suivant. Une seule réplique par acte. Si l'équipe a été trop lente (plus de 1,7 fois le temps conseillé), une variante encore plus ordurière.
- La visite guidée `/rewind story`, les astuces, les piques et les commandes `/rewind director …` passent au même ton.
- Documentation : comment **repartir de zéro avec les réglages par défaut** (fichiers à supprimer) dans la FAQ.
- **Liste des serveurs** : dossier `server-config/` (icône `server-icon.png` 64 × 64 avec le portrait du Directeur, lignes de `server.properties` pour la description, les places et les joueurs en ligne), outil `tools/motd.py` pour écrire sa description sans se battre avec les `\u00A7`, et section dans le [guide serveur](docs/fr/serveur.md#apparence-dans-la-liste-des-serveurs). Aucun changement dans le `.jar`.
- Protocole inchangé (6).

## 0.6.1 · « Plus discret »

**Le mod se fait plus discret, parle français par défaut, et le Directeur se met à raconter sur commande.**

- **Filtre Nuit compatible avec les shaders** : il n'utilise plus l'effet de potion (ignoré par les packs de shaders) ; le mod éclaircit lui-même l'image du replay.
- **Suivi de run minimal** : une petite ligne discrète en haut à gauche (temps, PV perdus, note du moment) et l'acte de quête en cours. L'ancien panneau complet revient avec `hudStyle = "full"`.
- **Bulle du Directeur réduite** : petite, translucide, en haut à droite (sous les icônes d'effets), sans cadre sanglant ni cardiogramme, textes plus courts et affichés moins longtemps. Elle ne capte rien : on joue pendant qu'il parle.
- **Français par défaut** : nouvelle option client `language` (`fr`, `en` ou `auto`). Tout le texte du mod, y compris les messages du serveur dans le chat, suit ce choix.
- **Un Directeur beaucoup plus rare** : il ne parle plus que pour une nouveauté (accueil, première blessure, premier replay, vote, renaissance, chaque acte de la quête) ou pour se moquer d'une erreur (vie basse, gros coup, tir ami, stagnation, fin de run). Supprimés : jalons de survie, pique « bouclier / fantôme », retour après absence, chapitres de cours (cœur commun, registre, ombres, pacte, but). Nouveaux réglages par défaut : 240 s entre deux piques, 5 par run (les configs existantes gardent leurs valeurs).
- **`/rewind story`** : la visite guidée du Directeur (concept et bases du mod, ≈ 2 min, rien ne l'interrompt). `/rewind story stop` l'arrête, `/rewind story all` (op) la lance pour tous.
- **`/rewind resetall confirm`** (op, niveau 3) : remise à zéro complète. Toutes les runs passées sont effacées, la run en cours repart au numéro 1, la progression du Directeur est effacée et la visite guidée repart du début. Sans `confirm`, un simple avertissement.
- Compatible avec le protocole 6 (la 0.6.0 et la 0.6.1 se connectent), mais mettez tout le monde à jour pour voir les nouveautés.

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
