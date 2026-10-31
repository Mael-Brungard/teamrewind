package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

/**
 * Règles de jeu (gamerules) imposées par la config, section {@code [world] rules}.
 *
 * Le reset du monde supprime {@code level.dat}, donc un monde neuf repart avec les règles par défaut de Minecraft.
 * On les remet ici à chaque démarrage du serveur et au début de chaque run : par défaut
 * {@code naturalRegeneration=false}, pour qu'on ne puisse se soigner qu'avec des pommes dorées, des potions, etc.
 *
 * Les règles sont passées par la commande vanilla {@code /gamerule}, qui valide elle-même le nom et la valeur
 * (une règle inconnue ou une valeur invalide est simplement signalée dans les logs).
 */
public final class WorldRules {
    private WorldRules() {}

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern VALUE = Pattern.compile("[A-Za-z0-9_.-]+");

    /** Applique toutes les règles de la config sur le serveur. Ne plante jamais : au pire, un avertissement dans les logs. */
    public static void apply(MinecraftServer server) {
        List<? extends String> rules = Config.WORLD_RULES.get();
        if (rules.isEmpty()) return;

        CommandSourceStack source;
        try {
            source = server.createCommandSourceStack().withSuppressedOutput();
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Impossible d'appliquer les regles de jeu (monde pas pret) : {}", ex.toString());
            return;
        }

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
}
