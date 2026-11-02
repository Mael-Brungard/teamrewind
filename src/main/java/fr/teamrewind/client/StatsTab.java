package fr.teamrewind.client;

import fr.teamrewind.stats.Cause;
import fr.teamrewind.stats.RunRecord;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Un onglet de {@link StatsScreen}. */
abstract class StatsTab {
    /** Infobulle demandée pendant le rendu (affichée par l'écran, par-dessus tout). */
    @Nullable
    List<Component> tip;

    /** Element survole (cle quelconque) : l'ecran en tire un petit son de survol. Remis a null a chaque image. */
    @Nullable
    Object hover;

    /** Zone de contenu, renseignée à chaque image avant {@link #render}. */
    int bx;
    int by;
    int bw;
    int bh;

    void bounds(int x, int y, int w, int h) {
        bx = x;
        by = y;
        bw = w;
        bh = h;
    }

    /** Appelé quand l'onglet devient visible. */
    void opened() {}

    abstract void render(GuiGraphics g, Font f, int mx, int my, double anim);

    boolean click(double mx, double my) {
        return false;
    }

    boolean scroll(double mx, double my, double delta) {
        return false;
    }

    /** Une touche du clavier (flèches, début, fin...). Rendre vrai si l'onglet l'a utilisée. */
    boolean key(int keyCode) {
        return false;
    }

    // ------------------------------------------------------------------ outils communs

    /** Espace entre deux colonnes de tableau. */
    static final int COL_GAP = 10;

    /** Largeur d'une colonne : le plus large entre son en-tête et un exemple de valeur. */
    static int colWidth(Font f, Component header, String sample) {
        return Math.max(f.width(header), f.width(sample));
    }

    /**
     * Place des colonnes alignées à droite entre {@code minLeft} et {@code right}.
     * Quand tout ne tient pas, on retire les dernières colonnes (les moins importantes) :
     * le texte ne se chevauche donc jamais, même sur une petite fenêtre.
     *
     * @return le bord droit de chaque colonne gardée, dans l'ordre (peut être plus court que {@code widths})
     */
    static int[] columns(int minLeft, int right, int[] widths) {
        int n = widths.length;
        while (n > 0) {
            int total = 0;
            for (int i = 0; i < n; i++) total += widths[i] + COL_GAP;
            if (right - total >= minLeft) break;
            n--;
        }
        int[] edges = new int[n];
        int edge = right;
        for (int i = n - 1; i >= 0; i--) {
            edges[i] = edge;
            edge -= widths[i] + COL_GAP;
        }
        return edges;
    }

    /** Bord gauche de la zone libre à côté de colonnes placées par {@link #columns} (le texte doit s'arrêter avant). */
    static int freeRight(int[] edges, int[] widths, int right) {
        return edges.length == 0 ? right : edges[0] - widths[0] - COL_GAP;
    }

    static void message(GuiGraphics g, Font f, int x, int y, int w, int h, Component title, @Nullable Component hint) {
        g.drawCenteredString(f, title, x + w / 2, y + h / 2 - 8, Ui.TEXT);
        if (hint != null) g.drawCenteredString(f, hint, x + w / 2, y + h / 2 + 6, Ui.MUTED);
    }

    /** Barre empilée des PV perdus par cause ; {@code scaleMax} PV = toute la largeur. */
    static void causeBar(GuiGraphics g, int x, int y, int w, int h, float[] causes, float scaleMax, double anim) {
        Ui.round(g, x, y, w, h, 3, Ui.TRACK);
        if (scaleMax <= 0.0F) return;
        float cursor = 0.0F;
        int drawn = 0;
        for (int i = 0; i < Cause.VALUES.length && i < causes.length; i++) {
            if (causes[i] <= 0.0F) continue;
            int from = x + (int) (w * Mth.clamp(cursor / scaleMax, 0.0F, 1.0F) * anim);
            cursor += causes[i];
            int to = x + (int) (w * Mth.clamp(cursor / scaleMax, 0.0F, 1.0F) * anim);
            if (to <= from) to = from + 1;
            g.fill(from, y + 1, Math.min(to, x + w - 1), y + h - 1, Cause.VALUES[i].color);
            drawn++;
        }
        if (drawn == 0) Ui.round(g, x, y, w, h, 3, Ui.TRACK);
    }

    /** Détail des dégâts d'un joueur (ou de l'équipe) par cause, pour l'infobulle. */
    static List<Component> causeTip(Component title, float[] causes) {
        List<Component> lines = new ArrayList<>();
        lines.add(title);
        boolean any = false;
        for (int i = 0; i < Cause.VALUES.length && i < causes.length; i++) {
            if (causes[i] <= 0.0F) continue;
            any = true;
            lines.add(coloured(Cause.VALUES[i], causes[i]));
        }
        if (!any) lines.add(Tr.t("teamrewind.stats.no_damage"));
        return lines;
    }

    private static Component coloured(Cause c, float value) {
        int rgb = c.color & 0xFFFFFF;
        return Component.literal("■ ").withStyle(s -> s.withColor(rgb))
                .append(Icons.causeName(c).copy().withStyle(s -> s.withColor(0xDDE2EA)))
                .append(Component.literal("  " + fr.teamrewind.stats.Scoring.hp(value)).withStyle(s -> s.withColor(0x9AA3B2)));
    }

    static String date(RunRecord r) {
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(r.startedAt));
    }
}
