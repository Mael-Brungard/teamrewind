@echo off
REM Lance le serveur Forge en boucle (voir start-loop.sh). A placer a la racine du serveur.
REM Adapte FORGE a ta version.
set FORGE=1.20.1-47.3.0

cd /d "%~dp0"

:loop
java @user_jvm_args.txt @libraries/net/minecraftforge/forge/%FORGE%/win_args.txt nogui
if exist restart.flag (
    del restart.flag
    echo [Team Rewind] Redemarrage dans 3 secondes...
    timeout /t 3 /nobreak >nul
    goto loop
)
echo [Team Rewind] Arret du serveur.
