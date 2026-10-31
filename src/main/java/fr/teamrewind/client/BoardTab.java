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

        // colonnes alignées à droite
        int end = bx + bw - 8;
        int cBoulet = end;
        int cMvp = end - 42;
        int cLost = end - 90;
        int cBest = end - 140;
        int cAvg = end - 188;
        int cRuns = end - 232;

        int y = by + 2;
        header(g, f, "teamrewind.stats.col.player", bx + 52, y, false);
        header(g, f, "teamrewind.stats.col.runs", cRuns, y, true);
        header(g, f, "teamrewind.stats.col.avg", cAvg, y, true);
        header(g, f, "teamrewind.stats.col.best", cBest, y, true);
        header(g, f, "teamrewind.stats.col.total_lost", cLost, y, true);
        header(g, f, "teamrewind.stats.col.mvp", cMvp, y, true);
        header(g, f, "teamrewind.stats.col.boulet", cBoulet, y, true);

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
            Ui.round(g, bx, ry, bw, ROW - 2, 5, mine ? Ui.PANEL_HOVER : (i % 2 == 0 ? Ui.PANEL : Ui.PANEL_HI));
            if (mine) g.fill(bx, ry + 4, bx + 2, ry + ROW - 6, Ui.ACCENT);

            if (i < 3) {
                Icons.item(g, Icons.MEDALS[i], bx + 5, ry + 2, 0.8F);
            } else {
                g.drawString(f, "#" + (i + 1), bx + 8, ry + 6, Ui.MUTED, false);
            }
            Ui.face(g, c.id, bx + 28, ry + 2, 16);
            g.drawString(f, f.plainSubstrByWidth(c.name, cRuns - bx - 72), bx + 50, ry + 6, mine ? Ui.GOLD : Ui.TEXT, false);

            String avgGrade = Scoring.grade(c.average());
            right(g, f, String.valueOf(c.runs), cRuns, ry + 6, Ui.TEXT);
            right(g, f, avgGrade + " " + Scoring.hp(c.average() * anim), cAvg, ry + 6, Scoring.color(avgGrade));
            right(g, f, Scoring.hp(c.best), cBest, ry + 6, Scoring.color(c.best));
            right(g, f, "-" + Scoring.hp(c.taken), cLost, ry + 6, Ui.ACCENT);
            right(g, f, String.valueOf(c.mvp), cMvp, ry + 6, c.mvp > 0 ? Ui.GOLD : Ui.MUTED);
            right(g, f, String.valueOf(c.boulet), cBoulet, ry + 6, c.boulet > 0 ? Ui.ACCENT : Ui.MUTED);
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
