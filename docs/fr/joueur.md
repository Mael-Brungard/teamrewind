# Guide du joueur

*Tout ce qu'il faut savoir pour jouer avec Team Rewind. Comptez dix minutes de lecture, ou tapez `/rewind story` en jeu : le Directeur vous l'explique en deux minutes, avec le mépris en plus.*

**Sommaire** : [Le principe](#le-principe) · [La vie partagée](#la-vie-partagée) · [La quête du Dragon](#la-quête-du-dragon) · [Les aumônes](#les-aumônes-du-directeur) · [Les expériences](#les-expériences-du-directeur) · [Le téléphone](#le-téléphone) · [Notes et récompenses](#notes-et-récompenses) · [La mort et le replay](#la-mort-et-le-replay) · [Les filtres](#les-filtres-du-replay) · [Le vote et le nouveau monde](#le-vote-et-le-nouveau-monde) · [Les statistiques](#les-statistiques-touche-h) · [Le Directeur](#le-directeur) · [L'écran d'accueil](#lécran-daccueil) · [Les frayeurs](#les-frayeurs) · [Accessibilité](#accessibilité) · [Limites connues](#limites-connues)

---

## Le principe

Vous jouez à Minecraft en équipe avec **un seul objectif : tuer l'Ender Dragon**. Mais :

- vous partagez **une seule barre de vie** ;
- le monde est en difficulté **Difficile** (le maximum de monstres, qui frappent plus fort) ;
- votre corps **ne guérit plus tout seul** ;
- quand la barre tombe à zéro, **l'équipe entière meurt**, et la partie est jugée.

Alors vous regardez ensemble comment vous êtes morts, vous votez, le monde est **effacé**, et vous recommencez avec un monde neuf, en essayant d'aller plus loin. Votre note dépend de **la progression vers le Dragon**, pas seulement du temps passé en vie.

---

## La vie partagée

- La barre de vie en haut de l'écran est **la même pour tous** : un coup reçu par l'un est retiré à tous, une guérison profite à tous.
- Les **soins** : seulement les **pommes dorées**, les **potions** (Soin instantané, Régénération) et assimilés. La régénération naturelle est coupée par défaut (voir `[world] rules`).
- Les **PV d'absorption** (pomme dorée) restent personnels.
- Les tirs amis comptent : frapper un coéquipier lui est reproché dans la note et dans les récompenses (« Le Traître »).
- **Quand la vie est basse** (sous 45 %) : l'écran pulse en rouge, un cœur bat, la respiration s'accélère. Ces effets sont là pour vous mettre la pression, pas pour vous gêner : **ils restent à pleine intensité environ 4 secondes** après un coup ou quand la vie passe sous le seuil, puis **s'estompent en quelques secondes** (il ne reste qu'un filet rouge discret et silencieux). Un nouveau coup les rallume. Durée réglable : `lowHealthEffectSeconds`.

---

## La quête du Dragon

C'est **le fil conducteur** de la run. Neuf actes, toujours dans cet ordre conseillé, mais l'équipe peut les franchir dans l'ordre qu'elle veut :

| Acte | Objectif | Détection | Points | Temps conseillé |
|---|---|---|---:|---:|
| **I** · L'âge du fer | Faire fondre du minerai de fer | progrès vanilla `story/smelt_iron` | 6 | 10 min |
| **II** · Les diamants | Obtenir un diamant | progrès vanilla `story/mine_diamond` | 9 | 22 min |
| **III** · Le Nether | Entrer dans le Nether | progrès vanilla `story/enter_the_nether` | 11 | 30 min |
| **IV** · La forteresse du Nether | Trouver une forteresse du Nether | progrès vanilla `nether/find_fortress` | 9 | 40 min |
| **V** · Le bâton de Blaze | Obtenir un bâton de Blaze | progrès vanilla `nether/obtain_blaze_rod` | 11 | 50 min |
| **VI** · L'Œil d'Ender | Posséder un Œil d'Ender | un Œil d'Ender dans l'inventaire d'un joueur | 9 | 60 min |
| **VII** · La forteresse enterrée | Entrer dans la forteresse (stronghold) | progrès vanilla `story/follow_ender_eye` | 10 | 70 min |
| **VIII** · L'End | Entrer dans l'End | progrès vanilla `story/enter_the_end` | 12 | 80 min |
| **IX** · L'Ender Dragon | **Tuer le Dragon** | mort de l'Ender Dragon | 23 | 95 min |

*Les progrès sont ceux du jeu de base (onglets « Histoire », « Nether » et « L'End » du menu des progrès) : si vous les voyez s'afficher en jeu, l'acte est franchi.*

**Comment ça marche**

- **L'équipe franchit un acte dès qu'UN de ses joueurs le réussit.** Le joueur est crédité (« Pionnier »).
- Le serveur vérifie les progrès **une fois par seconde**. Aucun fichier de données à installer : ça marche avec n'importe quel modpack qui garde les progrès vanilla.
- Un acte **déjà accompli avant la run** (par exemple si le monde n'a pas été effacé, ou si un joueur arrive avec d'anciens progrès) **ne compte pas**. À chaque nouvelle run sans effacement du monde, le mod retire aussi les progrès de la quête pour qu'on puisse les refaire.
- À chaque acte : un **bandeau** barre l'écran (numéro, nom, qui, quand), un message part dans le chat, et **le Directeur fait avancer son histoire** (insultes comprises) puis annonce le suivant.
- À l'écran, le suivi de run indique **l'acte en cours et le nombre d'actes franchis** (désactivable : `showQuest`) ; avec `hudStyle = "full"`, un panneau détaille aussi comment le faire et les neuf actes en pastilles. L'onglet **Quêtes** des statistiques (`H`) détaille tout : points, temps, qui a fait quoi, si l'équipe était dans les temps, et le lore du Directeur sur chaque acte.
- Si l'équipe stagne longtemps, le Directeur la pousse vers l'acte suivant (en se moquant).
- **Victoire** : quand le Dragon meurt, après quelques secondes (pour le voir tomber et ramasser l'expérience), la run se termine en **victoire** : cinématique dorée, replay des derniers instants, note finale, puis vote pour recommencer un monde neuf. Vous pouvez aussi laisser l'équipe continuer à jouer (`endRunOnVictory = false`).

> **Le Directeur n'est pas un guide bienveillant.** Il vous dit quoi faire, pas qu'il est content.

---

## Les aumônes du Directeur

À chaque **acte de la quête**, le Directeur jette un petit quelque chose au **joueur qui l'a franchi** (« une aumône ») : une seule pile, pas de quoi équiper toute la bande. À lui de la partager, ou pas. Ça aide à tenir, ça ne fait pas la partie à votre place : il n'y a pas de régénération naturelle, mais pas non plus de quoi la remplacer.

| Acte | Récompense |
|---|---|
| **I** · L'âge du fer | 2 pommes |
| **II** · Les diamants | 3 lingots d'or |
| **III** · Le Nether | potion de résistance au feu |
| **IV** · La forteresse du Nether | 2 pommes |
| **V** · Le bâton de Blaze | potion de soin |
| **VI** · L'Œil d'Ender | 1 pomme en or |
| **VII** · La forteresse enterrée | potion de soin II |
| **VIII** · L'End | 1 pomme en or |
| **IX** · L'Ender Dragon | rien : la run est finie |

*Si l'inventaire est plein, l'objet tombe aux pieds. Les quantités se règlent avec `amountPercent` (section `[rewards]`).*

## Les expériences du Directeur

Le Directeur ne vous embête pas pour rien : il ne vous confie une **expérience** (une petite mission annexe) que lorsque vous en avez **vraiment besoin**. Il surveille trois choses :

| Besoin | Quand il se déclenche | Ce que l'expérience rapporte |
|---|---|---|
| **Faim** | Quelqu'un a le ventre presque vide (4 gigots ou moins) **et** l'équipe n'a presque rien à manger (5 aliments ou moins en tout) | de la nourriture |
| **Blessures** | La barre de vie est à moitié vide **et** personne n'a de pomme en or ni de potion de soin | une pomme en or ou une potion |
| **Noir** | Quelqu'un est dans le noir complet **et** personne n'a de torche ni de lanterne | des torches |

Le besoin doit durer **15 secondes** d'affilée : un coup de mou passager ne déclenche rien. Le Directeur le dit en une phrase (« vous avez faim, j'ai une expérience »), puis annonce l'expérience dans le chat et à l'écran. Si vous vous en sortez, il se tait.

- **Rare** : la première ne peut arriver qu'après 8 minutes de jeu, il y a au moins 10 minutes entre deux, au plus 5 par run, et **une seule à la fois**. Une expérience que personne ne réussit en 25 minutes est abandonnée par le Directeur (sans récompense) pour passer à la suivante.
- **Le butin va à un seul joueur** : celui qui accomplit l'expérience (l'auteur du dernier geste : le dernier monstre, l'objet qui complète la liste, le porteur du costume). Pour « Le menu dégustation », celui qui avale le dernier plat ; pour « La chambre noire », que toute l'équipe fait ensemble, le Directeur tire au sort. À lui de partager.
- **Tirées au sort** : chaque run pioche dans les quinze, un peu de chaque besoin. Certaines n'arrivent qu'après un acte de la quête (inutile de demander un philtre avant le Nether).
- Un progrès que vous aviez **déjà** avant la run ne compte pas. Un rappel discret s'affiche de temps en temps au-dessus de la barre d'objets.

| Besoin | Expérience | À faire | Récompense | Après l'acte |
|---|---|---|---|---|
| Faim | **Sommeil sans rêve** | Dormir dans un lit (la nuit, ou par temps d'orage) | 2 pommes | |
| Faim | **Reproduction** | Faire naître un bébé animal | 3 côtelettes cuites | |
| Faim | **Commerce avec le cheptel** | Échanger avec un villageois | 4 pains | |
| Faim | **L'autopsie** | Réunir, à vous tous : chair putréfiée, os, ficelle, poudre à canon, œil d'araignée | 4 steaks cuits | |
| Faim | **Le menu dégustation** | Manger 8 aliments différents, à vous tous | 3 carottes en or | |
| Blessures | **Spécimens hostiles** | Abattre 10 monstres | 1 pomme en or | |
| Blessures | **Pétards mouillés** | Abattre 3 Creepers | potion de soin | |
| Blessures | **Test de réflexes** | Dévier une flèche avec un bouclier | potion de soin | I |
| Blessures | **Conditionnement** | Enchanter un objet | 1 pomme en or | II |
| Blessures | **Le bal masqué** | Un seul joueur porte : citrouille sculptée (tête), plastron en cuir, jambières en or | potion de régénération | III |
| Blessures | **Les longs cous** | Abattre 2 Endermen | 1 pomme en or | III |
| Blessures | **Chimie d'amateur** | Préparer une potion à l'alambic | potion de soin | V |
| Blessures | **Le Docteur Zombie** | Guérir un villageois zombie | potion de soin II | V |
| Blessures | **Le laboratoire** | Réunir, à vous tous : œil d'araignée fermenté, crème de magma, tranche de pastèque scintillante, carotte en or, larme de Ghast | potion de soin II | V |
| Noir | **La chambre noire** | Toute l'équipe reste 45 secondes dans le noir complet (le compteur recule si l'un de vous touche la lumière) | 16 torches | |

Les expériences à liste (l'autopsie, le laboratoire, le bal masqué) se cochent **en direct** : l'onglet **Quêtes** (touche `H`) montre ce qui est déjà réuni. `/rewind experiment` (op) montre où en est le Directeur.

### L'onglet Quêtes

Dans les statistiques (`H`, deuxième onglet). Il est **commun à toute l'équipe** : tout le monde voit la même chose, en direct, même ceux qui se connectent en cours de route.

- **La route**, en haut : les neuf actes de la quête, chacun représenté par son objet (lingot de fer, diamant, briquet, briques du Nether, bâton de Blaze, Œil d'Ender, cadre de portail, pierre de l'End, tête de Dragon) et posés sur la barre de points. Doré = franchi, qui bat = l'acte en cours, voilé = à venir. Survolez un objet pour le détail, cliquez pour ouvrir son dossier.
- **À gauche**, les **expériences** du Directeur pour cette run : une icône, un nom et l'avancée (`3 / 10`, `2 / 5` objets, qui l'a réussie). Celles que le Directeur n'a pas encore sorties restent **scellées**. Un point qui bat sur l'onglet *Quêtes* signale qu'une expérience est en cours.
- **Sous cette liste, « Sous surveillance »** : trois jauges (**Faim**, **Blessures**, **Obscurité**) qui montent tant que l'équipe en souffre. À 15 secondes, le Directeur peut proposer une expérience qui y répond. Dessous : le répit avant la prochaine proposition, ou ce qu'il fait (« Il vous observe… »). Vous voyez donc **pourquoi** une expérience arrive, et jamais sans raison.
- **À droite**, le dossier choisi : le **Directeur l'explique** lettre par lettre devant son portrait (un clic coupe la parole), puis l'**objectif**, la **liste à cocher avec les objets** à réunir (la prochaine ligne à trouver clignote) ou la jauge, et la **récompense en cases** (survolez pour le nom, le chiffre indique la quantité). Un **tampon** « RÉUSSIE », « ABANDONNÉE » ou « FRANCHI » marque les dossiers clos.
- **Clavier** : `↑` `↓` parcourent les dossiers, `Début` / `Fin` sautent au premier / dernier, `Page ↑` / `Page ↓` font défiler le texte. `←` `→` ou `1`-`5` changent d'onglet.

Pendant la partie, l'**expérience en cours** s'affiche aussi sous le suivi de run (icône, nom, objets à cocher ou jauge), et un **bandeau** descend quelques secondes en haut de l'écran quand une expérience est proposée, réussie ou abandonnée. Le suivi se coupe avec `showQuest = false`.

## La boussole des coéquipiers

Pour se retrouver sans se perdre de vue : sur la **barre d'expérience**, un **petit point de couleur par coéquipier** indique **dans quelle direction il se trouve** par rapport à votre caméra. Le centre de la barre, c'est droit devant ; les bords, c'est sur le côté. Un point collé au bord et plus pâle est **derrière vous** : tournez-vous de ce côté-là. Ça marche **même très loin**, même hors de vue.

- Chaque joueur a **sa couleur, la même pour tout le monde** (« le jaune, c'est Alex »). Elle se retrouve dans l'onglet *Survie* (pastille sur la tête) et dans le suivi complet.
- **Rien d'autre n'est écrit à l'écran** : pas de pseudo ni de distance au milieu de l'écran, seulement les points sur la barre.
- La barre d'expérience **garde son rôle** : les points se posent par-dessus, sans la remplacer. Les joueurs d'une autre dimension n'apparaissent pas.
- Réglages : `showCompass` (chaque joueur, voir [configuration](configuration.md)) ; `[compass] enabled` côté serveur coupe la boussole pour tout le monde.

## Le téléphone

Le mod a **son propre téléphone** (objet *Téléphone* : noir, fêlé, taché de sang). **Chaque joueur en a un en permanence** : le Directeur le donne à l'arrivée et le **rend** (même numéro) une dizaine de secondes après que vous l'avez jeté, perdu dans un coffre ou dans la lave. Un téléphone n'obéit qu'à son propriétaire.

**Ouvrir** : touche `N` (modifiable dans *Options > Contrôles*) ou clic droit avec le téléphone en main. **Raccrocher** : touche `M`.

### Votre numéro
Sept chiffres, affichés sous la forme `555-0123`. Il est **fixé une fois pour toutes** à votre compte : il ne change ni quand on vous rend un téléphone, ni après un reset du monde. Vous le trouvez sur l'écran d'accueil, dans les Réglages et dans *Contacts > Ajouter*.

Pour ajouter quelqu'un : *Contacts > Ajouter*, puis son **numéro ou son pseudo**. **Les contacts sont réciproques** : quand vous ajoutez quelqu'un, vous apparaissez aussi dans ses contacts (il en est prévenu s'il est en ligne), et il n'a rien à faire. Un numéro qui n'existe pas est refusé ; tout joueur qui s'est connecté au serveur depuis la 0.8 (même lors d'une run précédente) est joignable.

### Les applications

| Appli | Ce qu'elle fait |
|---|---|
| **Messages** | Conversations privées et de groupe : texte, emojis (☺ ♥ ★ …), **photos** (bouton `+`), **messages vocaux** (le micro à droite : un clic pour enregistrer, un clic pour envoyer). Pastille de messages non lus, notification en haut de l'écran quand un message arrive. Une petite croix sur vos propres messages permet de les supprimer. |
| **Contacts** | Votre répertoire (100 contacts) : favoris ★, renommer, supprimer, écrire, appeler. Les contacts en ligne ont un point vert. |
| **Téléphone** | Le clavier : tapez un numéro et appelez. Vos favoris sont listés en dessous. |
| **Appareil** | Un viseur plein écran : vous vous déplacez et regardez librement. **Clic droit** : photo de ce que vous voyez. **Clic gauche** : selfie (la caméra se retourne). **Molette** : zoom. `Échap` : ranger le téléphone. Un flash blanc et le déclic de l'obturateur confirment la photo. |
| **Galerie** | Vos photos (100 gardées, les plus anciennes disparaissent, **sauf les favorites**) : ouvrir en plein écran, ★ favori, envoyer à une conversation, supprimer. Les photos reçues par message se voient et se rangent aussi. |
| **Groupes** | Un groupe (jusqu'à 12 personnes) : choisissez un nom et vos contacts. Le créateur est administrateur : il peut ajouter ou retirer des membres. Chacun peut quitter. Le bouton **Ajouter N aux contacts** de la fiche du groupe ajoute d'un coup tous les membres qui ne sont pas encore dans vos contacts (et vous chez eux). Le fil du groupe note qui arrive, qui part, les appels manqués et leur durée. |
| **Réglages** | Votre numéro, un **code à 4 chiffres** (facultatif) pour verrouiller le téléphone, rappel des touches, état de la voix. |

### Les appels
Depuis un contact, le clavier ou un groupe : le téléphone de l'autre **sonne** (sonnerie angoissante, bandeau en haut de l'écran, `N` pour décrocher, `M` pour refuser). Sans réponse au bout de 30 secondes, l'appel est manqué et la conversation le note.

- **Appel à deux** : ça sonne, l'autre décroche, vous parlez. `M` raccroche.
- **Appel de groupe** : tout le groupe sonne. Chacun peut **décrocher, refuser, quitter et revenir** (bouton *Rejoindre* sur l'écran d'accueil du téléphone) tant que quelqu'un est en ligne.
- **La voix passe par Simple Voice Chat** : à l'appel, chaque participant est placé dans un canal vocal caché. Si le mod est absent du serveur, l'appel sonne mais personne ne s'entend (un message le dit).
- **Trois types de voix**, changeables pendant l'appel (touchez la carte *Voix*) : **fermé** (seuls les participants s'entendent, vous n'entendez plus le monde autour), **discret** (seuls les participants vous entendent, vous entendez aussi ceux qui sont près de vous) et **ouvert** (ceux qui sont près de vous entendent la conversation). Le choix par défaut est réglé par le serveur.

Un joueur déjà en communication est « occupé ». Un appel se termine tout seul quand il ne reste qu'une personne en ligne (et que plus rien ne sonne), ou quand le serveur s'arrête.

### Ce qui est gardé
Tout est stocké **hors du monde** : numéros, contacts, conversations, groupes, photos et messages vocaux **survivent aux resets** (sauf si le serveur le désactive : `[phone] keepAcrossResets`).

---

## Notes et récompenses

Chaque run reçoit une **note d'équipe**, et chaque joueur sa **note individuelle**, de **S à F** (S ≥ 90 · A ≥ 80 · B ≥ 70 · C ≥ 60 · D ≥ 50 · E ≥ 35 · F en dessous).

**Note de quête Q (sur 100)** : 92 % des points des actes franchis + jusqu'à 8 points de **rythme** (chaque acte franchi dans le temps conseillé donne son bonus complet, plus lent donne moins).

**Conduite C d'un joueur (sur 100)** : sa façon de jouer, quelle que soit l'avancée.

| | Points |
|---|---|
| base | 55 |
| durée de la run | + 1 par minute (max 15) |
| sa part des PV perdus | de −35 à +25 (part équitable = 0 ; intouché = +25) |
| dégâts infligés à ses coéquipiers | −2 par PV (max −20) |
| coup fatal encaissé | −8 |
| monstres tués | +0,4 chacun (max 10) |
| dégâts infligés aux monstres | +1 par 25 PV (max 8) |
| distance parcourue | +1 par 800 blocs (max 5) |

**Note finale**

- **Joueur** = 50 % Q + 35 % C + jusqu'à 15 points pour **sa part des actes réalisés** (celui qui a fait avancer la quête est récompensé).
- **Équipe** = 60 % Q + 40 % (moyenne des C + jusqu'à 5 points pour la plus longue série sans aucun dégât).

Conséquences : mourir vite sans rien accomplir donne un **F/E** quelle que soit la conduite ; tuer le Dragon proprement donne un **S** ; une run qui ne fait que survivre sans avancer plafonne bas. Pendant les 4 premières minutes sans acte franchi, la note en direct affiche **?** (trop tôt pour juger).

Les runs d'avant la version 0.6 gardent leur ancienne formule (conduite seule) dans l'historique.

**Récompenses** (une par catégorie, survolez l'icône dans l'Autopsie pour la description) : MVP · Le Boulet · Le Punching-ball (le plus de dégâts encaissés) · Le Fantôme (le moins) · Le Traître (tirs amis) · Le Chasseur · Le Mineur · L'Explorateur · Coup de grâce · Le Cascadeur (chutes) · Le Grillé (feu) · Le Kamikaze (explosions) · **Le Pionnier** (le plus de points d'actes) · **Tueur de Dragon** (coup fatal sur le Dragon). Les récompenses de comparaison ne sont données qu'à partir de 2 joueurs.

---

## La mort et le replay

Quand la vie partagée tombe à 0 :

1. **La mort est annulée** : pas d'écran de mort. Tout le monde passe en **spectateur**, les monstres sont **figés**.
2. **Cinématique** (≈ 5 s, un clic la passe) : écran noir, électrocardiogramme qui s'aplatit, tampon « DÉCÈS CONSTATÉ », nom de la victime, épitaphe. (En cas de victoire : le cœur continue de battre, tampon doré « DRAGON ABATTU ».)
3. **Replay partagé** des **15 dernières secondes** (réglable), enregistré par le serveur : **tous les joueurs voient la même vidéo à la même seconde**. N'importe qui peut mettre en pause, changer la vitesse, cliquer sur la timeline : **tout le monde suit** (une notification dit qui a fait quoi).
4. Chacun choisit **qui suivre** : caméra à la 3ᵉ personne qui tourne autour du joueur (glissez pour tourner, molette pour zoomer, pas de caméra libre). Le joueur est affiché **en entier** (corps, armure, objets en main).

### Commandes du replay

| | |
|---|---|
| Timeline en bas | cliquez ou glissez : **tout le monde** saute à cet instant (le dernier trait, c'est la mort) |
| `Espace` | lecture / pause |
| `←` / `→` | −1 s / +1 s (`Maj` : 5 s) |
| `B` | vitesse ×0.25 / ×0.5 / ×1 / ×2 |
| `R` | revoir depuis le début |
| `C` / `Maj`+`C` | joueur suivi suivant / précédent (ou cliquez dans la liste en haut à droite) |
| `V` / `Maj`+`V` | filtre suivant / précédent (ou cliquez dans la barre des filtres) |
| `K` | voter pour recommencer |

---

## Les filtres du replay

Une barre est affichée **juste au-dessus de la timeline** : à gauche la touche de changement de filtre (`V` par défaut), puis les quatre filtres. Le filtre actif est en rouge, et **la barre clignote au début de chaque replay** pour vous rappeler qu'elle existe. Survolez un filtre pour lire ce qu'il fait. Votre choix est gardé d'un replay à l'autre pendant la session de jeu.

| Filtre | À quoi il sert |
|---|---|
| **Net** | Image nette, sans effet. La plus lisible pour comprendre. |
| **Nuit** | La lumière est amplifiée : vous voyez ce qui se cachait dans la grotte ou la nuit noire (un léger voile vert rappelle que le filtre est actif). Dessiné par le mod par-dessus l'image, il **fonctionne aussi avec les shaders**. |
| **Menaces** | Les **monstres hostiles brillent à travers les murs, avec leur nom**, et un compteur en haut annonce **combien entouraient le joueur suivi** : vous voyez ce qui vous a tués. |
| **Blessures** | **Chaque coup reçu** par un joueur est repéré par un trait sur la timeline et listé à gauche (heure, qui). **Cliquez** sur un trait ou une ligne : tout le monde saute **une seconde avant** le coup, pour voir d'où il venait. Le dernier coup (le fatal) porte une tête de mort. |

---

## Le vote et le nouveau monde

1. Pendant le replay (et après), **chacun vote** pour recommencer : bouton en bas, touche `K`, ou `/rewind vote`. Une **bougie** par joueur s'allume à chaque vote.
2. Quand **tout le monde** a voté : compte à rebours (l'écran rougit), puis le serveur **s'arrête, efface le monde et redémarre** avec un monde neuf. L'historique des runs et vos statistiques sont conservés (hors du dossier du monde).
3. Les clients **se reconnectent tout seuls** (pendant 4 minutes). Le nouveau monde reste **figé** jusqu'à ce que tous les joueurs soient revenus : pendant l'attente vous êtes en spectateur et vous ne pouvez pas vous éloigner du point de départ (24 blocs). Puis un **compte à rebours de 3 secondes** précède le départ, et tout le monde démarre **en même temps** (« ÉVEILLEZ-VOUS »), posé sur un **point sûr** : pas de chute, pas d'étouffement dans un bloc (et ces deux dégâts sont ignorés pendant les 6 premières secondes).
4. Vous gardez vos **notes et vos remords**, pas vos cabanes.

Le reset ne fonctionne que sur un **serveur dédié** (voir le [guide serveur](serveur.md)). En solo/LAN, le vote ramène simplement au jeu.

---

## Les statistiques (touche `H`)

Accessible **partout**, aussi en pleine partie.

| Onglet | Contenu |
|---|---|
| **Survie** | La run en direct : note provisoire, PV perdus par joueur et par cause, soins, monstres tués, blocs minés, distance, série sans coup. |
| **Quêtes** | La route des neuf actes, les expériences du Directeur, sa surveillance (faim, blessures, obscurité) et un dossier par quête, expliqué par lui, avec listes à cocher à objets, jauges et récompenses. |
| **Autopsie** | Récap de la dernière run : la note qui défile puis se fige (tampon), podium, récompenses. |
| **Cimetière** | L'historique : une pierre tombale par run, courbe des notes. |
| **Panthéon** | Le classement général et les records, en podium de pierres tombales. |

Le suivi à l'écran (`G` pour l'afficher/masquer) est **minimal et discret** : une petite ligne en haut à gauche (temps, PV perdus, note du moment) et, dessous, l'**objectif en cours** ; des bulles « −3.5 PV Alex » apparaissent à chaque coup. Le détail par joueur est dans les statistiques (`H`). Les anciens panneaux complets reviennent avec `hudStyle = "full"` (voir [configuration](configuration.md)).

Des surprises cachées existent dans l'écran des stats : cinq clics rapides sur le crâne du titre, et le code Konami (`↑ ↑ ↓ ↓ ← → ← → B A`). À vous de voir.

---

## Le Directeur

**Le Directeur** est un personnage : un **docteur fou pixel-art** qui apparaît dans une **petite bulle** en haut à droite de l'écran (translucide : elle ne capte ni la souris ni les touches, on continue de jouer). Chaque phrase s'écrit lettre par lettre avec une voix de borborygmes (yeux qui roulent, bouche qui s'ouvre, rire), et est **copiée dans le chat** pour pouvoir la relire.

Il est **trash, ordurier et rare** : quand il parle, il insulte, il jure et il se moque, sans filtre (**langage grossier, à déconseiller aux plus jeunes** ; `enableDirector = false` le coupe, un resource pack peut réécrire ses phrases). Il ne parle que dans trois cas.

**1. La visite guidée, à la demande.** `/rewind story` lui fait raconter le concept et les bases du mod, en une douzaine de phrases (environ 2 minutes) : l'équipe et le Dragon, la vie partagée, les soins, la quête, les notes, le suivi de run, les frayeurs, la mort et le replay, les filtres, le vote, la renaissance. Rien ne l'interrompt pendant la visite ; `/rewind story stop` le fait taire. Un opérateur peut la lancer pour toute l'équipe avec `/rewind story all`.

**2. Une nouveauté.** Chaque astuce n'est dite qu'**une seule fois par joueur** (la progression est conservée d'un monde à l'autre) :

| Quand | Ce qu'il dit |
|---|---|
| 15 s après votre arrivée | l'accueil, et l'existence de `/rewind story` |
| la première fois que l'équipe saigne | la règle des soins (pommes d'or, potions) |
| à votre première mort | le replay, les caméras, **les filtres** |
| pendant le vote | comment voter, le monde qui sera effacé |
| au début de la run suivante | ce que vous gardez après un reset |

À cela s'ajoute, à chaque **acte de la quête** franchi, une étape de son histoire puis l'annonce de l'acte suivant : le fer (l'expérience commence), les diamants, le Nether (« mon jardin »), la forteresse (le cimetière de ses anciens cobayes), le Blaze, l'Œil d'Ender, la forteresse enterrée (la cave du Dragon), l'End (« plus de retour »), et enfin la mort du Dragon, sa pièce maîtresse. Une seule réplique par acte, soit neuf au plus par run. Si l'équipe a mis plus de 1,7 fois le temps conseillé, la réplique est **encore plus ordurière**. Ses astuces n'arrivent **jamais en plein combat** (monstre à moins de 14 blocs ou coup reçu depuis moins de 8 s) et jamais à moins de 45 s d'intervalle. Les touches qu'il cite sont **celles que vous avez configurées**.

**3. Une erreur.** Pour s'en moquer : vie basse ou critique, gros coup (phrases propres aux chutes, explosions, feu, flèches, noyade, monstres), **tir ami**, équipe qui **stagne**, retardataire au vote, et la critique de **fin de run** (note, durée, record, jusqu'où vous êtes allés dans la quête). Par défaut : 4 minutes minimum entre deux piques pour toute l'équipe, 5 piques par run au plus, et une probabilité réglable.

Il vous agace ? `/rewind director skip` coupe ses astuces pour vous ; `/rewind director again` les rétablit. Côté client, `popup = false` ne garde que le chat ; `voiceVolume = 0` coupe sa voix. Ses phrases existent en français et en anglais et sont modifiables par resource pack (voir [configuration](configuration.md#personnaliser-le-directeur)).

---

## L'écran d'accueil

Le menu principal de Minecraft est remplacé par **la salle d'observation du Directeur** : un fond noir qui respire, le docteur fou qui sort de l'ombre à droite, le logo **TEAM REWIND** qui saigne et « rembobine » de temps en temps (◀◀), et un horodatage de cassette qui défile en haut à gauche.

- **Les boutons** (Jeu solo, Multijoueur, Mods, Options, Quitter) sont rangés à gauche. Ils font exactement ce que font ceux de Minecraft ; les boutons ajoutés par d'autres mods rejoignent la même colonne. Le bouton Realms est caché (option `hideRealms`).
- **Le Directeur vous regarde** : ses yeux suivent la souris, et quand vous la laissez tranquille ils se baladent. Il vous accueille à la première ouverture (autrement en pleine nuit), glisse une remarque de temps en temps, et commente un bouton si vous vous y attardez.
- **La lumière vacille**, et environ toutes les une à deux minutes elle saute une seconde : quand elle revient, il est plus près. Coupé par `reduceFlashing` ou par `jumpscares = false`.
- **Le son** : la nappe angoissante remplace la musique douce du menu (`[title] ambience`, volume `ambienceVolume`).
- **Bouton serveur** : si `serverAddress` est renseigné dans la config du modpack, une ligne **« Rejoindre … »** apparaît tout en haut du menu et se connecte directement.

Tout se règle dans la section `[title]` du fichier client ([configuration](configuration.md)), et `enabled = false` rend l'écran d'origine. Si un autre mod (ou votre modpack) remplace déjà l'écran d'accueil, c'est le sien qui s'affiche : Team Rewind ne remplace que l'écran de Minecraft d'origine.

---

## Les frayeurs

Pour entretenir la peur, un « Directeur de la Peur » déclenche de **petites frayeurs au hasard**, de plus en plus fréquentes quand la vie baisse : pas et coups dans le dos, boîte à musique, grattements, lumière qui vacille, neige à l'écran, **deux yeux rouges** dans le noir, chuchotements, faux messages `<???>` dans le chat, noirceur du Warden.

**Aucune ne fait de dégâts** et aucune ne fait apparaître de monstre : ce sont des sons et des effets d'écran. Elles ne se déclenchent jamais dans la première minute d'une run, ni quand un monstre hostile est proche (pour la noirceur). Intensité de 1 (discret) à 3 (cauchemar), ou désactivation complète : voir `[horror]`.

Un opérateur peut aussi en déclencher une **à la demande**, sur un joueur ou sur toute l'équipe : `/rewind scare Steve` (une vraie frayeur : image-choc, cri dans le dos), `/rewind scare @a eyes`, etc. Sans cible, la frayeur est pour vous (pour tester). La liste des types est dans les [commandes](configuration.md#commandes).

---

## Accessibilité

- **`reduceFlashing = true`** (client) coupe d'un coup les flashs, clignotements, tremblements de caméra et jumpscares ; chaque effet a aussi son interrupteur.
- **Volumes** séparés : sons d'interface, ambiance, battements de cœur, voix du Directeur.
- **Effets de vie basse** réglables en durée ou désactivables.
- **Textes** en **français par défaut**, ou en anglais (option client `language` : `fr`, `en` ou `auto` pour suivre la langue du jeu).
- Les phrases du Directeur sont aussi dans le **chat** (relisibles, copiables).
- Tout est **configurable sans toucher au code**, côté serveur (`config/teamrewind-common.toml`) et côté joueur (`config/teamrewind-client.toml`).

---

## Limites connues

- Les **blocs ne sont pas rejoués** : pendant le replay le décor est dans son état final. Pas de particules ni de sons du jeu dans le replay.
- Un joueur à cheval ou en bateau est rejoué debout à côté de sa monture.
- Le serveur enregistre les entités à moins de `recordRadius` blocs d'un joueur (600 au plus par image). Les joueurs sont toujours enregistrés.
- À la mort, les spectateurs éloignés (plus de 48 blocs ou autre dimension) sont téléportés sur le lieu de la mort pour que le replay se joue sur le vrai décor ; `/rewind abort` les remet où ils étaient.
- Les entités non vivantes (flèches, objets, TNT) continuent de bouger côté serveur pendant le vote.
- L'horloge partagée a un décalage réseau de l'ordre d'une image ; la position est resynchronisée toutes les 2 secondes.
- Le Directeur ne parle qu'aux joueurs qui ont le mod, et les astuces avancent **par joueur** (un nouveau reçoit l'accueil).
- Les stats ne comptent que les joueurs en ligne : un joueur qui arrive en cours de run est ajouté à ce moment-là.
- La quête repose sur les **progrès vanilla** : un modpack qui les supprime ou les modifie peut empêcher la détection (voir la [FAQ](faq.md#un-acte-de-la-quête-nest-pas-validé)).
