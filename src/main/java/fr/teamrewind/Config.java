package fr.teamrewind;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    private Config() {}

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- Serveur (config/teamrewind-common.toml) ----
    public static final ForgeConfigSpec.BooleanValue ENABLE_WORLD_RESET;
    public static final ForgeConfigSpec.BooleanValue ARCHIVE_OLD_WORLD;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRESERVED_FOLDERS;
    public static final ForgeConfigSpec.IntValue RESTART_COUNTDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue VOTE_TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.BooleanValue WAIT_FOR_PLAYERS;
    public static final ForgeConfigSpec.IntValue WAIT_TIMEOUT_SECONDS;

    // ---- Client (config/teamrewind-client.toml) ----
    public static final ForgeConfigSpec.IntValue BUFFER_SECONDS;
    public static final ForgeConfigSpec.IntValue RECORD_RADIUS;
    public static final ForgeConfigSpec.IntValue END_HOLD_TICKS;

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

        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        client.push("replay");
        BUFFER_SECONDS = client
                .comment("Duree (secondes) gardee en memoire avant la mort.")
                .defineInRange("bufferSeconds", 15, 5, 60);
        RECORD_RADIUS = client
                .comment("Rayon (blocs) autour de toi dans lequel les entites sont enregistrees.")
                .defineInRange("recordRadius", 64, 16, 128);
        END_HOLD_TICKS = client
                .comment("Pause (ticks) sur la derniere image avant que le replay reboucle.")
                .defineInRange("endHoldTicks", 60, 0, 400);
        client.pop();
        CLIENT_SPEC = client.build();
    }
}
