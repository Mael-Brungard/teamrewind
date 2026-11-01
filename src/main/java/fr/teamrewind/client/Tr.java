package fr.teamrewind.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

/**
 * La langue du mod, cote client.
 *
 * <p>Par defaut le mod parle francais, quelle que soit la langue du jeu (option client {@code language} :
 * {@code fr}, {@code en} ou {@code auto} pour suivre la langue de Minecraft). Pour cela, tout le texte du mod
 * dessine par le client passe par {@link #t}, qui lit directement les fichiers {@code fr_fr.json} /
 * {@code en_us.json} au lieu de la langue active du jeu. Les messages que le serveur envoie dans le chat sont
 * des composants a traduire : {@link #localize} les reecrit a l'arrivee.</p>
 *
 * <p>Tout ce qui n'est pas une cle du mod (textes de Minecraft, noms d'objets...) reste dans la langue du jeu.</p>
 */
public final class Tr {
    private Tr() {}

    private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");
    private static final Map<String, Map<String, String>> TABLES = new HashMap<>();

    /** Appele quand les ressources sont rechargees (F3+T, changement de pack...). */
    public static void reset() {
        TABLES.clear();
    }

    // ------------------------------------------------------------------ API

    /** Equivalent de {@code Component.translatable}, dans la langue choisie pour le mod. */
    public static MutableComponent t(String key, Object... args) {
        String pattern = pattern(key);
        if (pattern == null) return Component.translatable(key, args);
        return format(pattern, args);
    }

    /** Le texte traduit, sans style. */
    public static String get(String key, Object... args) {
        String pattern = pattern(key);
        if (pattern == null) return I18n.get(key, args);
        return format(pattern, args).getString();
    }

    /** Vrai si la cle existe (dans la langue du mod, l'autre langue du mod, ou la langue du jeu). */
    public static boolean has(String key) {
        return pattern(key) != null || I18n.exists(key);
    }

    /**
     * Reecrit un composant recu du serveur : chaque {@code teamrewind.*} a traduire est resolu dans la langue du mod.
     * Le reste (texte brut, cles de Minecraft) est conserve tel quel, avec ses styles.
     */
    public static Component localize(Component c) {
        if (c == null || "auto".equalsIgnoreCase(mode()) || !mentionsMod(c)) return c;
        MutableComponent out;
        if (c.getContents() instanceof TranslatableContents tc && tc.getKey().startsWith(TeamRewind.MOD_ID + ".")) {
            Object[] args = tc.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component sub) args[i] = localize(sub);
            }
            out = t(tc.getKey(), args);
        } else {
            out = MutableComponent.create(c.getContents());
            // les arguments d'un texte de Minecraft peuvent contenir du texte du mod
            if (c.getContents() instanceof TranslatableContents tc) {
                Object[] args = tc.getArgs().clone();
                boolean changed = false;
                for (int i = 0; i < args.length; i++) {
                    if (args[i] instanceof Component sub) {
                        args[i] = localize(sub);
                        changed = true;
                    }
                }
                if (changed) out = Component.translatable(tc.getKey(), args);
            }
        }
        out.setStyle(c.getStyle());
        for (Component sibling : c.getSiblings()) out.append(localize(sibling));
        return out;
    }

    // ------------------------------------------------------------------ internes

    /** Vrai si ce composant (ou un de ses morceaux) est un texte du mod a traduire : sinon on n'y touche pas. */
    private static boolean mentionsMod(Component c) {
        if (c.getContents() instanceof TranslatableContents tc) {
            if (tc.getKey().startsWith(TeamRewind.MOD_ID + ".")) return true;
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component sub && mentionsMod(sub)) return true;
            }
        }
        for (Component sibling : c.getSiblings()) {
            if (mentionsMod(sibling)) return true;
        }
        return false;
    }

    /** Le modele de phrase pour cette cle, ou null pour laisser Minecraft traduire. */
    private static String pattern(String key) {
        String mode = mode();
        if ("auto".equalsIgnoreCase(mode)) return null;
        String first = "en".equalsIgnoreCase(mode) ? "en_us" : "fr_fr";
        String second = "en".equalsIgnoreCase(mode) ? "fr_fr" : "en_us";
        String s = table(first).get(key);
        if (s == null) s = table(second).get(key);
        return s;
    }

    /** L'option {@code language} (fr par defaut, meme si la config n'est pas encore chargee). */
    private static String mode() {
        try {
            return Config.LANGUAGE.get();
        } catch (RuntimeException e) {
            return "fr";
        }
    }

    private static Map<String, String> table(String code) {
        Map<String, String> t = TABLES.get(code);
        if (t != null) return t;
        t = new HashMap<>();
        ResourceLocation file = new ResourceLocation(TeamRewind.MOD_ID, "lang/" + code + ".json");
        try {
            // toutes les versions du fichier (le mod, puis les resource packs), la derniere l'emporte : comme le fait Minecraft
            for (var res : Minecraft.getInstance().getResourceManager().getResourceStack(file)) {
                try (Reader in = new InputStreamReader(res.open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                        if (e.getValue().isJsonPrimitive()) t.put(e.getKey(), e.getValue().getAsString());
                    }
                }
            }
        } catch (Exception e) {
            TeamRewind.LOGGER.warn("Fichier de langue {} illisible : {}", file, e.toString());
        }
        // une table vide n'est pas memorisee : on reessaiera (les ressources ne sont peut-etre pas encore pretes)
        if (!t.isEmpty()) TABLES.put(code, t);
        return t;
    }

    /** Meme logique que {@code TranslatableContents} : %s, %d, %1$s, %%, les arguments gardent leur style. */
    private static MutableComponent format(String pattern, Object[] args) {
        MutableComponent out = Component.literal("");
        Matcher m = FORMAT.matcher(pattern);
        int pos = 0;
        int next = 0;
        while (m.find(pos)) {
            int start = m.start();
            int end = m.end();
            if (start > pos) out.append(Component.literal(pattern.substring(pos, start)));
            String kind = m.group(2);
            if ("%".equals(kind)) {
                out.append(Component.literal("%"));
            } else if (kind != null && (kind.equals("s") || kind.equals("d"))) {
                String index = m.group(1);
                int i = index != null ? Integer.parseInt(index) - 1 : next++;
                if (i >= 0 && i < args.length) out.append(argument(args[i]));
            } else {
                out.append(Component.literal(m.group()));
            }
            pos = end;
            if (end == start) break;
        }
        if (pos < pattern.length()) out.append(Component.literal(pattern.substring(pos)));
        return out;
    }

    private static Component argument(Object o) {
        if (o instanceof Component c) return c;
        return Component.literal(o == null ? "null" : o.toString());
    }
}
