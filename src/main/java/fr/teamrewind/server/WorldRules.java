package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;

/**
 * Règles de jeu (gamerules) imposées par la config, section {@code [world] rules}.
 *
 * Le reset du monde supprime {@code level.dat}, donc un monde neuf repart avec les règles par défaut de Minecraft.
 * On les remet ici à chaque démarrage du serveur et au début de chaque run : par défaut
 * {@code naturalRegeneration=false}, pour qu'on ne puisse se soigner qu'avec des pommes dorées, des potions, etc.
 *
 * Les règles sont passées par la commande vanilla {@code /gamerule}, qui valide elle-même le nom et la valeur
 * (une règle inconnue ou une valeur invalide est simplement signalée dans les logs).
 *
 * La difficulté ({@code [world] difficulty}, "hard" par défaut) suit le même principe : un monde neuf repart avec celle de
 * server.properties, on la remet donc à chaque démarrage et à chaque run, et {@link #enforceDifficulty} la maintient
 * si {@code lockDifficulty = true}.
 */
public final class WorldRules {
    private WorldRules() {}

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern VALUE = Pattern.compile("[A-Za-z0-9_.-]+");

    /** Applique toutes les règles de la config sur le serveur. Ne plante jamais : au pire, un avertissement dans les logs. */
    public static void apply(MinecraftServer server) {
        CommandSourceStack source;
        try {
            source = server.createCommandSourceStack().withSuppressedOutput();
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Impossible d'appliquer les regles de jeu (monde pas pret) : {}", ex.toString());
            return;
        }

        applyDifficulty(server, source);

        List<? extends String> rules = Config.WORLD_RULES.get();
        if (rules.isEmpty()) return;

        for (String rule : rules) {
            int eq = rule.indexOf('=');
            String name = eq > 0 ? rule.substring(0, eq).trim() : "";
            String value = eq > 0 ? rule.substring(eq + 1).trim() : "";
            if (!NAME.matcher(name).matches() || !VALUE.matcher(value).matches()) {
                TeamRewind.LOGGER.warn("[Team Rewind] Regle ignoree \"{}\" : le format attendu est nom=valeur (ex. naturalRegeneration=false).", rule);
                continue;
            }
            try {
                server.getCommands().getDispatcher().execute("gamerule " + name + " " + value, source);
                TeamRewind.LOGGER.info("[Team Rewind] Regle de jeu {} = {}", name, value);
            } catch (CommandSyntaxException | RuntimeException ex) {
                TeamRewind.LOGGER.warn("[Team Rewind] Regle \"{}\" refusee par le jeu : {}", rule, ex.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ difficulté

    /** La difficulté voulue par la config, ou null si on ne doit rien imposer. */
    @Nullable
    public static Difficulty wantedDifficulty() {
        String name = Config.WORLD_DIFFICULTY.get();
        if (name == null || name.isBlank()) return null;
        try {
            return Difficulty.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static void applyDifficulty(MinecraftServer server, CommandSourceStack source) {
        Difficulty wanted = wantedDifficulty();
        if (wanted == null) return;
        try {
            server.getCommands().getDispatcher().execute("difficulty " + wanted.getKey(), source);
            TeamRewind.LOGGER.info("[Team Rewind] Difficulte = {}", wanted.getKey());
        } catch (CommandSyntaxException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Difficulte \"{}\" refusee : {}", wanted.getKey(), ex.getMessage());
        }
    }

    /** Appelé régulièrement : si la difficulté a été changée en jeu et que {@code lockDifficulty} est actif, on la remet. */
    public static void enforceDifficulty(MinecraftServer server) {
        if (!Config.LOCK_DIFFICULTY.get()) return;
        Difficulty wanted = wantedDifficulty();
        ServerLevel overworld = server.overworld();
        if (wanted == null || overworld == null || overworld.getDifficulty() == wanted) return;
        try {
            applyDifficulty(server, server.createCommandSourceStack().withSuppressedOutput());
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Impossible de maintenir la difficulte : {}", ex.toString());
        }
    }
}
