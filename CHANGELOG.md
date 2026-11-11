# Historique des versions

🇫🇷 Français · [🇬🇧 English](CHANGELOG.en.md)

## 0.8.1 · Contacts réciproques

- **Contacts réciproques** : quand un joueur vous ajoute en contact, il est **aussi ajouté à votre liste** (sous son pseudo, que vous pouvez renommer), et vous en êtes prévenu s'il est en ligne. Plus besoin de s'ajouter chacun de son côté.
- **Bouton dans la fiche du groupe** : « Ajouter N aux contacts » ajoute d'un coup tous les membres qui ne sont pas encore dans vos contacts (et vous dans les leurs). Il disparaît quand tout le monde y est.
- Compatible avec la 0.8.0 (même protocole) : un client sans cette version n'a juste pas le bouton.

## 0.8.0 · « Le téléphone du Directeur »

**Team Rewind a désormais son propre téléphone, et n'a plus besoin de CrazyPhone.** Le bug « on ne peut pas ajouter en contact un joueur d'une autre run » disparaît à la racine : les numéros appartiennent au mod.

- **Un vrai téléphone, aux couleurs du modpack** : objet *Téléphone* (noir, fêlé, taché), interface sombre et sanglante dessinée par le mod, **sans aucun screamer**. Touche `N` (ou clic droit) pour l'ouvrir, `M` pour raccrocher. Un téléphone obéit à son seul propriétaire ; le Directeur le **rend au bout de 10 secondes** (même numéro) si vous le perdez.
- **Un numéro fixe par joueur** (`555-0123`), jamais changé, hors du monde (`teamrewind/phone/`) : il survit aux resets, aux téléphones perdus et aux redémarrages. **On ajoute un contact par numéro ou par pseudo**, et seul un numéro qui existe sur le serveur est accepté.
- **Messages** : conversations privées et de groupe, texte, emojis, photos, messages vocaux (8 kHz, 20 s), suppression de ses messages, non lus, notifications.
- **Groupes** jusqu'à 12 membres : administrateur, ajout, retrait, départ, renommage, fil d'événements.
- **Appareil photo et galerie** : viseur libre (clic droit photo, clic gauche selfie, molette zoom), flash, déclic, 100 photos par joueur avec favorites, plein écran, envoi dans une conversation.
- **Appels avec de la voix** via **Simple Voice Chat** (facultatif) : sonnerie, décrocher / refuser, appels de groupe qu'on quitte et qu'on rejoint, appels manqués notés dans la conversation, et trois types de voix (fermé, discret, ouvert) qu'on change en cours d'appel. Sans Simple Voice Chat, tout marche sauf la voix.
- **Code à 4 chiffres** facultatif, vérifié par le serveur. Réglages : numéro, touches, état de la voix.
- **Commandes** `/rewind phone give | list | delete | wipe`.
- **Nouvelles options `[phone]`** : `calls`, `groups`, `photos`, `voiceMessages`, `callVoiceMode`, `ringSeconds`, `groupMaxMembers`, `maxPhotos`, `photoMaxKb`, `voiceMessageMaxSeconds`, `useCrazyPhone` ; 8 nouveaux sons (sonnerie, attente, notification, envoi, obturateur, décroché, raccroché, touche).
- **À faire en mettant à jour** : protocole **10** (serveur et joueurs ensemble) ; **retirez CrazyPhone** du modpack (sinon deux téléphones ; `useCrazyPhone = true` garde l'ancien mode) ; installez **Simple Voice Chat** (serveur et joueurs) pour la voix. Les numéros de CrazyPhone ne sont **pas** repris.
- ⚠️ Cette version n'a pas été compilée contre Minecraft avant livraison (voir la liste des appels à surveiller en bas de la [FAQ](docs/fr/faq.md)) : si le build échoue, copiez l'erreur.

## 0.7.3 · « Le bon numéro »

**On peut de nouveau ajouter en contact quelqu'un dont le téléphone date d'une run précédente.**

- **Téléphone : contacts d'une autre run** : CrazyPhone n'affiche un contact (et n'appelle un numéro) que si ce numéro est inscrit dans son registre. Quand un téléphone rendu portait un numéro que le registre ne connaissait plus, on pouvait taper le numéro sans que le contact apparaisse. Le mod **réinscrit** désormais tout téléphone réglé qu'il connaît (au démarrage du monde, toutes les 2 secondes pour les joueurs en ligne et avant de rendre un téléphone), sans jamais écraser une entrée existante, puis renvoie le registre aux joueurs : la liste se met à jour sans reconnexion. La console l'indique (`numero(s) absent(s) du registre de CrazyPhone reinscrit(s)`). Suit `[phone] keepAcrossResets`.
- Rien ne change côté client ni côté protocole (toujours 9) : seul le serveur a besoin de cette version.

## 0.7.2 · « La route du Directeur »

**Un onglet Quêtes refait de fond en comble, et une boussole pour ne plus perdre ses coéquipiers.**

- **Onglet « Quêtes » refait** : une **route** en haut (les neuf actes sont chacun représentés par leur objet, posés sur la barre de points : doré, qui bat ou voilé), les **expériences à gauche** (icône, avancée, qui l'a réussie) et, à droite, le **dossier** avec le Directeur dans son moniteur (voyant REC, parasites au changement de dossier, curseur qui clignote), un **tampon** « RÉUSSIE » / « ABANDONNÉE » / « FRANCHI », les **listes à cocher avec l'icône de chaque objet** (la prochaine ligne à trouver clignote), la jauge, et la **récompense en cases** (nom au survol, quantité). Infobulles, barres de défilement, animations d'entrée, **navigation au clavier** (`↑` `↓` `Début` `Fin` `Page ↑` `Page ↓`) et mise en page qui s'adapte aux petites fenêtres.
- **« Sous surveillance »** : trois jauges (**Faim**, **Blessures**, **Obscurité**) montrent ce que guette le Directeur, avec le répit avant sa prochaine proposition. Une expérience n'arrive plus « sans raison » : vous voyez la jauge se remplir. Un point qui bat sur l'onglet signale une expérience en cours.
- **À l'écran** : l'expérience en cours s'affiche sous le suivi de run (icône, nom, objets cochés en direct ou jauge), et un **bandeau** descend quand une expérience est proposée, réussie (et par qui) ou abandonnée.
- **Boussole des coéquipiers** : sur la **barre d'expérience**, un **petit point de couleur par coéquipier** indique dans quelle direction il se trouve par rapport à votre caméra (centre = devant, bords = côté, point pâle = derrière). Même très loin, même hors de vue. Rien d'autre n'est écrit à l'écran. La barre d'expérience garde son rôle ; chaque joueur a **la même couleur pour tout le monde** (retrouvée dans l'onglet Survie et le suivi complet). Réglages : `showCompass` (client), `[compass] enabled` (serveur, coupe tout).
- **Une seule source pour les récompenses et les icônes** : l'écran montre exactement ce que le serveur donne (même catalogue des deux côtés).
- Protocole réseau **9** : mettez à jour le serveur et tous les joueurs en même temps. Le serveur envoie désormais la position des joueurs en vie deux fois par seconde (`[compass] enabled = false` pour couper).
- Textes : les anciennes lignes de récompense en toutes lettres de l'onglet sont remplacées par les cases d'objets.

## 0.7.1 · « Le dossier du Directeur »

**Les quêtes ont un onglet et un narrateur, les expériences arrivent seulement quand on en a besoin, et le butin va à celui qui le mérite.**

- **Nouvel onglet « Quêtes »** (statistiques, touche `H`) : à gauche les dossiers (les neuf actes puis les expériences de la run), à droite le dossier choisi. Le **Directeur explique chaque quête** avec son lore, lettre par lettre, devant son portrait (un clic coupe la parole), puis l'objectif, la **liste à cocher** ou la jauge, et la récompense. Les quêtes sont **communes à toute l'équipe** : tout le monde voit l'avancée en direct, y compris ceux qui se connectent en cours de route. Les dossiers pas encore sortis restent scellés.
- **Quinze expériences, dont des défis à combinaison d'objets** : l'**autopsie** (chair putréfiée, os, ficelle, poudre à canon, œil d'araignée, à vous tous), le **laboratoire** (œil d'araignée fermenté, crème de magma, pastèque scintillante, carotte en or, larme de Ghast), le **bal masqué** (un joueur porte citrouille sculptée, plastron en cuir et jambières en or), la **chambre noire** (toute l'équipe 45 secondes dans le noir complet), le **menu dégustation** (8 aliments différents), des Creepers et des Endermen à abattre, en plus des huit de la 0.7.0. Certaines n'arrivent qu'après un acte de la quête.
- **Des expériences seulement en cas de besoin** : le Directeur ne propose plus rien au hasard. Il attend que l'équipe soit **affamée** (ventre presque vide, presque rien à manger), **blessée sans soin** (vie à moitié vide, ni pomme en or ni potion de soin) ou **dans le noir sans torche**, pendant 15 secondes, et le dit en une phrase. Au plus 5 par run (`perRun`), 8 minutes avant la première (`firstDelayMinutes`), 10 minutes de répit minimum (`gapMinutes`). Une expérience que personne ne réussit en 25 minutes est abandonnée (`giveUpMinutes`).
- **Moins de loot, et pour un seul joueur** : la récompense d'un acte ou d'une expérience va **uniquement à celui qui l'accomplit** (plus à toute l'équipe), et se réduit à **une pile** (nourriture, lingots d'or, une potion ou une pomme en or). Les récompenses des actes sont allégées.
- **Téléphone : plus de nouveau numéro à chaque retour** : le mod vérifie que `/crazyphone give <numéro>` a bien rendu le téléphone au bon numéro, sinon rend une copie sauvegardée, et ne donne un téléphone vierge qu'en dernier recours. La console indique la méthode utilisée.
- Protocole réseau **8** : mettez à jour le serveur et tous les joueurs en même temps. Les nouveaux défauts de `firstDelayMinutes` et `gapMinutes` ne s'appliquent pas à un fichier de configuration existant.
- À savoir : `/rewind experiment skip` abandonne l'expérience en cours à la main ; `/rewind quest complete` et `/rewind experiment complete` donnent la récompense à celui qui tape la commande.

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
