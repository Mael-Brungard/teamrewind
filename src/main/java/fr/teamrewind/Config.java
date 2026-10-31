package fr.teamrewind;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    private Config() {}

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- Client (config/teamrewind-client.toml) ----
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;

    // ---- Serveur (config/teamrewind-common.toml) ----
    public static final ForgeConfigSpec.BooleanValue SHARED_HEALTH;
    public static final ForgeConfigSpec.DoubleValue SHARED_MAX_HEALTH;
    public static final ForgeConfigSpec.BooleanValue SCALE_REGEN;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> WORLD_RULES;
    public static final ForgeConfigSpec.IntValue MIN_RUN_SECONDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WORLD_RESET;
    public static final ForgeConfigSpec.BooleanValue ARCHIVE_OLD_WORLD;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRESERVED_FOLDERS;
    public static final ForgeConfigSpec.IntValue RESTART_COUNTDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue VOTE_TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.BooleanValue WAIT_FOR_PLAYERS;
    public static final ForgeConfigSpec.IntValue WAIT_TIMEOUT_SECONDS;

    public static final ForgeConfigSpec.IntValue REPLAY_SECONDS;
    public static final ForgeConfigSpec.IntValue RECORD_RADIUS;
    public static final ForgeConfigSpec.IntValue END_HOLD_SECONDS;
    public static final ForgeConfigSpec.IntValue MAX_REPLAY_KILOBYTES;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();

        common.push("reset");
        ENABLE_WORLD_RESET = common
                .comment("Si true : apres le vote, le serveur s'arrete et SUPPRIME le contenu du dossier du monde.",
                        "Necessite le script scripts/start-loop.sh (ou .bat) pour relancer le serveur.")
                .define("enableWorldReset", true);
        ARCHIVE_OLD_WORLD = common
                .comment("Si true : l'ancien monde est deplace dans rewind-archive/ au lieu d'etre supprime.")
                .define("archiveOldWorld", false);
        PRESERVED_FOLDERS = common
                .comment("Dossiers a l'interieur du monde qui ne sont JAMAIS supprimes lors du reset.",
                        "Par defaut : tes datapacks et les configs serveur des mods (world/serverconfig).")
                .defineListAllowEmpty("preservedFolders", List.of("datapacks", "serverconfig"), o -> o instanceof String);
        RESTART_COUNTDOWN_SECONDS = common
                .comment("Compte a rebours (secondes) entre le dernier vote et l'arret du serveur.")
                .defineInRange("restartCountdownSeconds", 5, 0, 60);
        VOTE_TIMEOUT_SECONDS = common
                .comment("Redemarre automatiquement apres ce delai si tout le monde n'a pas vote. 0 = jamais.",
                        "(Un op peut aussi forcer avec /rewind force.)")
                .defineInRange("voteTimeoutSeconds", 0, 0, 3600);
        common.pop();

        common.push("respawn");
        WAIT_FOR_PLAYERS = common
                .comment("Si true : apres le reset, le nouveau monde reste fige (spectateurs) tant que tous les joueurs",
                        "d'avant le reset ne sont pas reconnectes, puis tout le monde demarre en meme temps.")
                .define("waitForPlayers", true);
        WAIT_TIMEOUT_SECONDS = common
                .comment("Temps maximum d'attente (secondes) avant de demarrer meme s'il manque des joueurs.")
                .defineInRange("waitTimeoutSeconds", 90, 10, 600);
        common.pop();

        common.push("health");
        SHARED_HEALTH = common
                .comment("Si true : ce mod gere la barre de vie PARTAGEE (tous les joueurs ont les memes PV).",
                        "Mets false si tu gardes ton autre mod de synchro des PV (sinon les deux se battent).")
                .define("enableSharedHealth", true);
        SHARED_MAX_HEALTH = common
                .comment("PV de la barre partagee (20 = 10 coeurs).")
                .defineInRange("sharedMaxHealth", 20.0, 2.0, 200.0);
        SCALE_REGEN = common
                .comment("Si true : la regeneration NATURELLE est divisee par le nombre de joueurs,",
                        "sinon 4 joueurs regenereraient 4 fois plus vite qu'un seul.",
                        "Sans effet quand la regeneration naturelle est coupee (gamerule naturalRegeneration=false) :",
                        "les pommes dorees et les potions soignent alors toujours leur valeur entiere.")
                .define("scaleRegenByPlayers", true);
        common.pop();

        common.push("world");
        WORLD_RULES = common
                .comment("Regles de jeu (gamerules) reappliquees a chaque demarrage du serveur et au debut de chaque run.",
                        "Un monde neuf perd les gamerules du precedent (level.dat est supprime) : celles-ci les remettent.",
                        "Format : \"nom=valeur\". Par defaut, la regeneration naturelle est coupee :",
                        "on ne se soigne qu'avec des pommes dorees, des potions, etc.",
                        "Exemples : \"naturalRegeneration=false\", \"doInsomnia=false\", \"playersSleepingPercentage=0\".",
                        "Liste vide ([]) = n'impose rien. Une regle inconnue est signalee dans les logs et ignoree.")
                .defineListAllowEmpty("rules", List.of("naturalRegeneration=false"),
                        o -> o instanceof String s && s.indexOf('=') > 0);
        common.pop();

        common.push("stats");
        MIN_RUN_SECONDS = common
                .comment("Une run plus courte que ca (tests avec /rewind test...) est marquee \"essai\" :",
                        "visible dans l'historique mais exclue des classements.")
                .defineInRange("minRunSeconds", 30, 0, 600);
        common.pop();

        common.push("replay");
        REPLAY_SECONDS = common
                .comment("Duree (secondes) du replay : le serveur garde ce temps en memoire avant la mort.")
                .defineInRange("replaySeconds", 15, 5, 60);
        RECORD_RADIUS = common
                .comment("Rayon (blocs) autour de chaque joueur dans lequel les entites sont enregistrees.")
                .defineInRange("recordRadius", 64, 16, 128);
        END_HOLD_SECONDS = common
                .comment("Pause (secondes) sur la derniere image avant que le replay reboucle tout seul.")
                .defineInRange("endHoldSeconds", 3, 0, 20);
        MAX_REPLAY_KILOBYTES = common
                .comment("Taille maximale (Ko, compresse) du replay envoye a chaque joueur.",
                        "Si c'est trop gros, le debut du replay est raccourci.")
                .defineInRange("maxReplayKilobytes", 3072, 256, 16384);
        common.pop();

        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        SHOW_HUD = client
                .comment("Affiche le suivi de run (temps, PV perdus, notes) en haut a gauche pendant la partie.")
                .define("showHud", true);
        CLIENT_SPEC = client.build();
    }
}
