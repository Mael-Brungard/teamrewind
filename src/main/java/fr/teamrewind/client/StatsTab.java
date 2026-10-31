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

    // ------------------------------------------------------------------ outils communs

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
        if (!any) lines.add(Component.translatable("teamrewind.stats.no_damage"));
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
