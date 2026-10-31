#!/usr/bin/env bash
# Lance le serveur Forge en boucle. A placer a la racine du serveur.
# Quand le mod demande un reset il a deja vide le monde et laisse un fichier restart.flag :
# on relance simplement le serveur. Sinon (arret normal, crash) la boucle s'arrete.
# Adapte FORGE a ta version (dossier libraries/net/minecraftforge/forge/<FORGE>).
FORGE="1.20.1-47.3.0"

cd "$(dirname "$0")" || exit 1

while true; do
  java @user_jvm_args.txt "@libraries/net/minecraftforge/forge/${FORGE}/unix_args.txt" nogui
  if [ -f restart.flag ]; then
    rm -f restart.flag
    echo "[Team Rewind] Redemarrage dans 3 secondes..."
    sleep 3
  else
    echo "[Team Rewind] Arret du serveur."
    break
  fi
done
