package fr.teamrewind.client;

import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Onglet "Classement" : les joueurs comparés sur toutes les runs, et les records du serveur. */
final class BoardTab extends StatsTab {
    private static final int ROW = 22;
    private static final int RECORDS_H = 40;
    private static final String[] COL_KEYS = {"runs", "avg", "best", "total_lost", "mvp", "boulet"};
    /** Plus grande valeur attendue de chaque colonne : sert à calculer sa largeur. */
    private static final String[] COL_SAMPLES = {"999", "S 100.0", "100.0", "-9999.9", "99", "99"};
    private int scroll;

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        List<ClientStats.Career> careers = ClientStats.careers;
        if (careers.isEmpty()) {
            message(g, f, bx, by, bw, bh, Component.translatable("teamrewind.stats.no_board"),
                    Component.translatable("teamrewind.stats.no_board_hint"));
            return;
        }

        // colonnes alignées à droite, calculées d'après la largeur réelle des textes ;
        // sur une fenêtre étroite on retire les dernières (boulet, MVP...) plutôt que de les écraser sur le nom
        int nameX = bx + 50;
        int[] widths = new int[COL_KEYS.length];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = colWidth(f, Component.translatable("teamrewind.stats.col." + COL_KEYS[i]), COL_SAMPLES[i]);
        }
        int[] edges = columns(nameX + 50, bx + bw - 8, widths);
        int free = freeRight(edges, widths, bx + bw - 8);

        int y = by + 2;
        header(g, f, "teamrewind.stats.col.player", nameX, y, false);
        for (int i = 0; i < edges.length; i++) {
            header(g, f, "teamrewind.stats.col." + COL_KEYS[i], edges[i], y, true);
        }

        int listY = y + 12;
        int listH = by + bh - listY - RECORDS_H - 6;
        int contentH = careers.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));

        String me = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getUUID().toString() : "";
        g.enableScissor(bx, listY, bx + bw, listY + listH);
        for (int i = 0; i < careers.size(); i++) {
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;
            ClientStats.Career c = careers.get(i);
            boolean mine = c.id.equals(me);
            boolean rowHover = my >= listY && my < listY + listH && Ui.in(mx, my, bx, ry, bw, ROW - 2);
            if (rowHover) hover = "row" + i;
            Ui.round(g, bx, ry, bw, ROW - 2, 5, mine || rowHover ? Ui.PANEL_HOVER : (i % 2 == 0 ? Ui.PANEL : Ui.PANEL_HI));
            if (mine) g.fill(bx, ry + 4, bx + 2, ry + ROW - 6, Fx.BLOOD_BRIGHT);

            if (i < 3) {
                Icons.item(g, Icons.MEDALS[i], bx + 5, ry + 2, 0.8F);
            } else {
                g.drawString(f, "#" + (i + 1), bx + 8, ry + 6, Ui.MUTED, false);
            }
            Ui.face(g, c.id, bx + 28, ry + 2, 16);
            g.drawString(f, f.plainSubstrByWidth(c.name, free - nameX), nameX, ry + 6, mine ? Ui.GOLD : Ui.TEXT, false);

            String avgGrade = Scoring.grade(c.average());
            for (int k = 0; k < edges.length; k++) {
                String text;
                int color;
                switch (k) {
                    case 0 -> {
                        text = String.valueOf(c.runs);
                        color = Ui.TEXT;
                    }
                    case 1 -> {
                        text = avgGrade + " " + Scoring.hp(c.average() * anim);
                        color = Scoring.color(avgGrade);
                    }
                    case 2 -> {
                        text = Scoring.hp(c.best);
                        color = Scoring.color(c.best);
                    }
                    case 3 -> {
                        text = Scoring.lost(c.taken);
                        color = c.taken < 0.05F ? Ui.MUTED : Ui.ACCENT;
                    }
                    case 4 -> {
                        text = String.valueOf(c.mvp);
                        color = c.mvp > 0 ? Ui.GOLD : Ui.MUTED;
                    }
                    default -> {
                        text = String.valueOf(c.boulet);
                        color = c.boulet > 0 ? Ui.ACCENT : Ui.MUTED;
                    }
                }
                right(g, f, text, edges[k], ry + 6, color);
            }
        }
        g.disableScissor();

        records(g, f, by + bh - RECORDS_H);
    }

    // ------------------------------------------------------------------ records

    private void records(GuiGraphics g, Font f, int y) {
        RunRecord longest = null;
        RunRecord cleanest = null;
        RunRecord bestTeam = null;
        RunRecord streak = null;
        for (RunRecord r : ClientStats.history) {
            if (r.practice) continue;
            if (longest == null || r.ticks > longest.ticks) longest = r;
            if (bestTeam == null || r.score > bestTeam.score) bestTeam = r;
            if (streak == null || r.noHit > streak.noHit) streak = r;
            if (cleanest == null || perMinute(r) < perMinute(cleanest)) cleanest = r;
        }

        int gap = 6;
        int w = (bw - 3 * gap) / 4;
        record(g, f, bx, y, w, "teamrewind.stats.rec.longest", Icons.CLOCK, longest,
                longest == null ? "" : Scoring.time(longest.ticks));
        record(g, f, bx + (w + gap), y, w, "teamrewind.stats.rec.cleanest", Icons.SHIELD, cleanest,
                cleanest == null ? "" : Scoring.hp(perMinute(cleanest)) + "/min");
        record(g, f, bx + 2 * (w + gap), y, w, "teamrewind.stats.rec.best_team", Icons.MEDALS[0], bestTeam,
                bestTeam == null ? "" : Scoring.grade(bestTeam.score) + " " + Scoring.hp(bestTeam.score));
        record(g, f, bx + 3 * (w + gap), y, w, "teamrewind.stats.rec.streak", Icons.award("ghost"), streak,
                streak == null ? "" : Scoring.time(streak.noHit));
    }

    private static double perMinute(RunRecord r) {
        return r.totalTaken() / Math.max(1.0, r.ticks / 1200.0);
    }

    private void record(GuiGraphics g, Font f, int x, int y, int w, String labelKey,
                        net.minecraft.world.item.ItemStack icon, RunRecord run, String value) {
        Ui.round(g, x, y, w, RECORDS_H, 5, Ui.PANEL);
        Icons.item(g, icon, x + 6, y + 12, 1.0F);
        g.drawString(f, f.plainSubstrByWidth(Component.translatable(labelKey).getString(), w - 30), x + 26, y + 6, Ui.MUTED, false);
        g.drawString(f, value, x + 26, y + 17, Ui.TEXT, false);
        if (run != null) {
            String tag = "#" + run.number;
            g.drawString(f, tag, x + 26, y + 28, Ui.GOLD, false);
        }
    }

    private static void header(GuiGraphics g, Font f, String key, int x, int y, boolean rightAligned) {
        Component c = Component.translatable(key);
        g.drawString(f, c, rightAligned ? x - f.width(c) : x, y, Ui.MUTED, false);
    }

    private static void right(GuiGraphics g, Font f, String s, int rightEdge, int y, int color) {
        g.drawString(f, s, rightEdge - f.width(s), y, color, false);
    }

    @Override
    boolean scroll(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) (delta * 18));
        return true;
    }
}
