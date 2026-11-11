# Team Rewind · *Forge 1.20.1*

> **Une seule barre de vie pour toute l'équipe. Un seul but : tuer l'Ender Dragon. Un docteur fou qui vous regarde échouer.**

🇫🇷 Français · [🇬🇧 English](README.en.md)

Team Rewind transforme une partie coopérative en **expérience d'horreur** : vos PV sont partagés, la nature ne vous soigne plus, le monde est en difficulté **Difficile**, et quand l'équipe meurt, la mort est annulée : tout le monde regarde **le replay de ses dernières secondes, ensemble**, puis vote pour effacer le monde et recommencer à zéro. Chaque run est chronométrée, **notée selon sa progression vers le Dragon**, et commentée par **le Directeur**, un docteur fou en pixel-art qui vous guide… et vous méprise.

Conçu pour les modpacks d'horreur et les serveurs entre amis (2 à 8 joueurs), mais utilisable partout : tout se règle dans les fichiers de configuration.

---

## Ce que ça fait

| | |
|---|---|
| ❤️ **Vie partagée** | Un seul cœur pour tous. Quand l'un saigne, tous saignent. Pas de régénération naturelle : seuls les **pommes dorées et les potions** soignent. |
| 🐉 **La quête du Dragon** | Neuf actes (fer → diamant → Nether → forteresse → bâton de Blaze → Œil d'Ender → forteresse enterrée → l'End → **le Dragon**) suivis en direct. L'objectif en cours est affiché à l'écran, et **la note de la run en dépend**. |
| 🏆 **Notes S à F** | Chaque joueur et l'équipe reçoivent une note : progression vers le Dragon, rythme, conduite de chacun (PV perdus, tirs amis…). Récompenses fun : MVP, Boulet, Traître, Pionnier, Tueur de Dragon… |
| 🎬 **Replay partagé** | À la mort, le serveur envoie **la même vidéo des 15 dernières secondes** à tous. Même seconde pour tout le monde, pause/vitesse/saut partagés, caméra autour du joueur de votre choix, **avec son corps entier**. |
| 🔦 **Quatre filtres utiles** | **Net**, **Nuit** (vraie vision nocturne), **Menaces** (les monstres brillent à travers les murs + compteur), **Blessures** (chaque coup reçu repéré sur la timeline, clic pour y sauter). |
| 🕯️ **Vote par bougies** | Tout le monde allume sa bougie : le monde est **entièrement effacé** (blocs, structures, Nether, End, inventaires, progrès) et un monde neuf démarre quand tout le monde est revenu. |
| 🧑‍⚕️ **Le Directeur** | Un docteur fou pixel-art dans un vieux moniteur : petite bulle discrète en haut à droite : `/rewind story` lui fait raconter le concept du mod (2 min), il annonce chaque acte de la quête, signale les nouveautés et se moque de vos erreurs. Rare, jamais aimable. |
| 🖥️ **Écran d'accueil** | Le menu principal devient la salle d'observation du Directeur : il sort de l'ombre, ses yeux suivent la souris, le logo saigne. **Nom du modpack et bouton « Rejoindre » configurables**, compatible avec les boutons des autres mods. |
| ⏱️ **Départ sûr** | Quand tout le monde est revenu : compte à rebours de 3 s, puis chacun est posé sur un **point sûr** (ni chute, ni étouffement). Pendant l'attente, impossible d'explorer : les joueurs restent près du point de départ. |
| 🎁 **Aumônes et expériences** | À chaque acte de la quête, le Directeur jette un petit coup de pouce (une pile : pomme, or, potion) à **celui qui l'a franchi**. Et quand l'équipe est **dans le besoin** (faim, blessures sans soin, noir sans torche), il sort une **expérience** annexe parmi quinze : combinaison d'objets à réunir (l'autopsie, le laboratoire), costume à porter, chambre noire, menu dégustation, Creepers, Endermen… Le butin va à celui qui l'accomplit. Tout est expliqué par le Directeur dans l'onglet **Quêtes** (route des actes, surveillance de ses jauges de besoin, dossiers, listes à objets, récompenses en cases). Utile, jamais suffisant. |
| 🧭 **Boussole des coéquipiers** | Sur la barre d'expérience, un **petit point de couleur par coéquipier** indique dans quelle direction il se trouve (même très loin, même derrière vous). Rien d'autre à l'écran ; la barre garde son rôle, et chaque joueur a la même couleur pour tout le monde. |
| 📱 **Téléphone** | Un **vrai téléphone dans l'inventaire** de chaque joueur, aux couleurs du Directeur (sans screamer) : numéro fixe, contacts, messages, groupes, **photos**, **messages vocaux** et **appels avec de la voix** (Simple Voice Chat). Tout est conservé d'un reset à l'autre. |
| 😱 **Horreur** | Direction artistique VHS/cimetière, sang à l'écran, battements de cœur quand la vie est basse (qui **s'estompent après quelques secondes** pour vous laisser jouer), frayeurs aléatoires **sans aucun dégât** (et `/rewind scare` pour en envoyer à la demande), 48 sons synthétisés, cinématique de mort. |
| ♿ **Accessible** | Option « moins de flashs » (coupe flashs, tremblements, jumpscares), volumes réglables, textes en français et anglais, tout se règle sans toucher au code. |

> 📖 **Nouveau ?** Lisez le [guide du joueur](docs/fr/joueur.md) (10 minutes), il explique tout, étape par étape.

---

## Installation en 3 étapes

> Le mod doit être installé **sur le serveur ET chez chaque joueur, dans la même version.**

1. **Récupérez le `.jar`** (`teamrewind-0.8.1.jar`) : compilez-le (gratuitement, sans rien installer, via GitHub : voir [Compiler](docs/fr/serveur.md#compiler-le-jar)) ou récupérez celui d'une version publiée.
2. **Copiez-le dans le dossier `mods/`** du serveur et de chaque joueur (Forge 1.20.1, version 47.x ; testé avec 47.4.8, Java 17).
3. **Lancez.** Les valeurs par défaut sont prévues pour jouer immédiatement. Dans `server.properties`, laissez `level-seed=` **vide** pour obtenir un monde différent à chaque run.

Serveur dédié avec reset du monde : lisez le [guide serveur](docs/fr/serveur.md) (script de redémarrage, Pterodactyl, sécurités). Solo / LAN : tout fonctionne **sauf** l'effacement du monde (le vote ramène simplement au jeu).

---

## Touches (modifiables dans *Options → Contrôles → Team Rewind*)

| Touche | Action |
|---|---|
| `H` | Statistiques : **Survie · Quête · Autopsie · Cimetière · Panthéon** |
| `G` | Afficher / masquer le suivi de run à l'écran |
| `K` | Voter pour recommencer |
| `V` | Replay : filtre suivant (`Maj`+`V` : précédent). Ou cliquez sur un filtre dans la barre |
| `C` | Replay : joueur suivi suivant (`Maj`+`C` : précédent) |
| `B` | Replay : vitesse (×0.25, ×0.5, ×1, ×2) |
| `R` | Replay : revoir depuis le début |
| `Espace` · `←` `→` | Replay : lecture/pause · ±1 s (`Maj` : ±5 s) |

Commandes : `/rewind vote`, `/rewind quest`, `/rewind story`, `/rewind director skip|again`, et pour les opérateurs `test`, `force`, `abort`, `resetstats`, `resetall confirm`… → [liste complète](docs/fr/configuration.md#commandes).

---

## Documentation

| Pour qui | Document |
|---|---|
| **Joueurs** | [Guide du joueur](docs/fr/joueur.md) : vie partagée, quête, notes, replay, filtres, Directeur |
| **Admins de serveur** | [Guide serveur](docs/fr/serveur.md) : installation, reset du monde, Pterodactyl, compilation, fichiers créés, **icône et description dans la liste des serveurs** |
| **Tout régler** | [Configuration & commandes](docs/fr/configuration.md) : chaque option, sa valeur par défaut, son effet |
| **En cas de souci** | [FAQ & dépannage](docs/fr/faq.md) |
| **Historique** | [CHANGELOG](CHANGELOG.md) |

---

## Compatibilité et limites en bref

- Forge **1.20.1** (47.x), Java 17. Côté serveur **et** client, même version du mod (le protocole réseau est vérifié à la connexion).
- Compatible avec les modpacks qui gardent les **progrès (advancements) vanilla** : c'est ainsi que la quête est suivie, sans fichier de données à ajouter. Un acte non détecté peut être validé par un opérateur avec `/rewind quest complete <1-9>`.
- **Simple Voice Chat** (facultatif) : donne de la voix aux appels du téléphone (serveur et joueurs). Sans lui, le reste du téléphone marche, les appels sonnent mais restent muets. **CrazyPhone n'est plus nécessaire** (retirez-le) : voir [Téléphones](docs/fr/serveur.md#téléphones).
- Si vous avez un autre mod qui synchronise les PV, désactivez-le ou mettez `enableSharedHealth = false` (voir [FAQ](docs/fr/faq.md)).
- Les blocs ne sont pas rejoués dans le replay (le décor est dans son état final), et les particules/sons du jeu non plus. Détails dans le [guide du joueur](docs/fr/joueur.md#limites-connues).

## Licence

MIT. Tous les sons et textures sont générés par les scripts de `tools/` : aucun asset externe, rien à créditer.
