package fr.teamrewind;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    private Config() {}

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- Client (config/teamrewind-client.toml) ----
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;
    public static final ForgeConfigSpec.DoubleValue UI_VOLUME;
    public static final ForgeConfigSpec.DoubleValue AMBIENCE_VOLUME;
    public static final ForgeConfigSpec.DoubleValue HEARTBEAT_VOLUME;
    public static final ForgeConfigSpec.BooleanValue LOW_HEALTH_FX;
    public static final ForgeConfigSpec.BooleanValue BLOOD_OVERLAY;
    public static final ForgeConfigSpec.BooleanValue SCREEN_SHAKE;
    public static final ForgeConfigSpec.BooleanValue VHS_NOISE;
    public static final ForgeConfigSpec.BooleanValue JUMPSCARES;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHING;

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

    public static final ForgeConfigSpec.BooleanValue SCARES_ENABLED;
    public static final ForgeConfigSpec.IntValue SCARE_MIN_SECONDS;
    public static final ForgeConfigSpec.IntValue SCARE_MAX_SECONDS;
    public static final ForgeConfigSpec.IntValue SCARE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue SCARE_DARKNESS;
    public static final ForgeConfigSpec.BooleanValue SCARE_FAKE_CHAT;
    public static final ForgeConfigSpec.BooleanValue SCARE_SOUNDS;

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

        common.push("horror");
        SCARES_ENABLED = common
                .comment("Le Directeur de la Peur : pendant la partie, de petites frayeurs surviennent au hasard",
                        "(pas dans le dos, coups sur une porte, boite a musique, noirceur, faux messages, ecran qui gresille...).",
                        "Aucune ne fait de degats. false = aucune frayeur.")
                .define("enableScares", true);
        SCARE_MIN_SECONDS = common
                .comment("Delai minimum (secondes) entre deux frayeurs pour un joueur.")
                .defineInRange("scareMinSeconds", 150, 20, 3600);
        SCARE_MAX_SECONDS = common
                .comment("Delai maximum (secondes) entre deux frayeurs pour un joueur. Plus la vie de l'equipe est basse,",
                        "plus ca se rapproche du minimum.")
                .defineInRange("scareMaxSeconds", 420, 30, 7200);
        SCARE_INTENSITY = common
                .comment("1 = discret (sons lointains), 2 = normal, 3 = cauchemar (flashs, cris, noirceur plus longue).")
                .defineInRange("scareIntensity", 2, 1, 3);
        SCARE_DARKNESS = common
                .comment("Autorise l'effet Noirceur (ecran qui s'assombrit comme face au Warden) pendant quelques secondes.",
                        "Jamais declenche quand un monstre hostile est proche.")
                .define("scareDarkness", true);
        SCARE_FAKE_CHAT = common
                .comment("Autorise les faux messages dans le chat (\"???\" : \"Je vous vois.\").")
                .define("scareFakeChat", true);
        SCARE_SOUNDS = common
                .comment("Autorise les sons dans le dos du joueur (pas, grattements, coups, boite a musique).")
                .define("scareSounds", true);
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
        client.push("audio");
        UI_VOLUME = client
                .comment("Volume des sons d'interface (clics, survol, tampon, cloche...). 0 = muet.")
                .defineInRange("uiVolume", 1.0, 0.0, 2.0);
        AMBIENCE_VOLUME = client
                .comment("Volume de la nappe sonore angoissante pendant le replay et les statistiques. 0 = aucune.")
                .defineInRange("ambienceVolume", 0.45, 0.0, 1.0);
        HEARTBEAT_VOLUME = client
                .comment("Volume du battement de coeur quand la vie de l'equipe est basse. 0 = aucun.")
                .defineInRange("heartbeatVolume", 0.8, 0.0, 1.0);
        client.pop();

        client.push("fx");
        LOW_HEALTH_FX = client
                .comment("Vignette rouge qui pulse et ecran qui se ternit quand la vie de l'equipe est basse.")
                .define("lowHealthEffects", true);
        BLOOD_OVERLAY = client
                .comment("Eclaboussures de sang sur l'ecran quand l'equipe encaisse un coup.")
                .define("bloodOverlay", true);
        SCREEN_SHAKE = client
                .comment("Tremblement de camera quand l'equipe encaisse un coup ou pendant une frayeur.")
                .define("screenShake", true);
        VHS_NOISE = client
                .comment("Neige, lignes de balayage et vignette sur l'ecran de replay (style camescope).")
                .define("vhsNoise", true);
        JUMPSCARES = client
                .comment("Rares surprises-chocs (une image qui surgit avec un cri) dans les menus. Tres occasionnel.")
                .define("jumpscares", true);
        REDUCE_FLASHING = client
                .comment("Accessibilite : supprime les flashs, le clignotement, le tremblement et les jumpscares.")
                .define("reduceFlashing", false);
        client.pop();

        CLIENT_SPEC = client.build();
    }
}
