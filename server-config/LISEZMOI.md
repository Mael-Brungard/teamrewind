# Team Rewind : icône et description dans la liste des serveurs

🇫🇷 Français · [🇬🇧 English](#english)

Ce dossier contient de quoi habiller votre serveur dans **Multijoueur** : l'icône, la description sur deux lignes, les places.

| Fichier | À faire |
|---|---|
| `server-icon.png` | l'envoyer **tel quel, à la racine du serveur** (à côté de `server.properties`, `mods/`, `config/`). 64 × 64 pixels : ne le redimensionnez pas |
| `server.properties.exemple` | ouvrir `server.properties`, **remplacer seulement** les lignes `motd=`, `max-players=`, `hide-online-players=`, `enable-status=` par celles du fichier. Ne remplacez pas tout le fichier |

1. **Arrêtez le serveur** (panel : bouton Stop).
2. Onglet **Files** : envoyez `server-icon.png` à la racine. Le nom doit rester exactement `server-icon.png`.
3. Modifiez `server.properties` comme ci-dessus, puis enregistrez.
4. **Démarrez** : l'icône et la description sont lues au démarrage. Dans Minecraft, actualisez la liste **Multijoueur**.

Le reset du mod ne les touche pas : ils survivent à chaque run. Si l'icône reste grise, la console du serveur affiche `Couldn't load server icon` (image qui n'est pas en 64 × 64 pile).

Changer le texte : `python3 tools/motd.py "&4&lMon serveur" "&7Ma deuxième ligne"` (dossier du mod) affiche la ligne `motd=` à coller, avec les accents et les couleurs déjà convertis. Modèles : `horreur`, `directeur`, `sobre`. Tout le détail est dans le [guide serveur](../docs/fr/serveur.md#apparence-dans-la-liste-des-serveurs).

---

## English

This folder dresses your server up in **Multiplayer**: the icon, the two-line description, the slots.

| File | What to do |
|---|---|
| `server-icon.png` | upload it **as is, at the server root** (next to `server.properties`, `mods/`, `config/`). 64 × 64 pixels: do not resize it |
| `server.properties.exemple` | open `server.properties` and **replace only** the `motd=`, `max-players=`, `hide-online-players=`, `enable-status=` lines with the file's. Do not replace the whole file |

1. **Stop the server** (panel: Stop button).
2. **Files** tab: upload `server-icon.png` at the root. The name must stay exactly `server-icon.png`.
3. Edit `server.properties` as above, then save.
4. **Start**: the icon and the description are read at startup. In Minecraft, refresh the **Multiplayer** list.

The mod's reset does not touch them: they survive every run. If the icon stays grey, the server console prints `Couldn't load server icon` (the image is not exactly 64 × 64).

Changing the text: `python3 tools/motd.py "&4&lMy server" "&7My second line"` (from the mod folder) prints the `motd=` line to paste, with the colours and accents already converted. Presets: `horror`, `director`, `plain`. Full details in the [server guide](../docs/en/server.md#look-in-the-server-list).
