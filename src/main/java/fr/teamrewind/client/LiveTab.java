package fr.teamrewind.client;

import fr.teamrewind.stats.Cause;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Onglet "En direct" : la run en cours, mise à jour en continu. */
final class LiveTab extends StatsTab {
    private static final int ROW = 26;
    private int scroll;

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        RunRecord r = ClientStats.current;
        if (r == null) {
            message(g, f, bx, by, bw, bh,
                    Component.translatable("teamrewind.stats.no_run"),
                    Component.translatable("teamrewind.stats.no_run_hint"));
            return;
        }

        // --- trois tuiles
        int gap = 6;
        int tileW = (bw - 2 * gap) / 3;
        tile(g, f, bx, by, tileW, Icons.CLOCK, "teamrewind.stats.time",
                Scoring.time((int) ClientStats.liveTicks()), Ui.TEXT);
        tile(g, f, bx + tileW + gap, by, tileW, null, "teamrewind.stats.hp_lost",
                "-" + Scoring.hp(r.totalTaken() * Ui.ease(anim)), Ui.ACCENT);
        tile(g, f, bx + 2 * (tileW + gap), by, tileW, Icons.SHIELD, "teamrewind.stats.no_hit",
                Scoring.time(r.noHit), Ui.GREEN);

        // --- vie partagée
        int y = by + 46;
        g.drawString(f, Component.translatable("teamrewind.stats.shared_hp"), bx, y + 1, Ui.MUTED, false);
        String hp = Scoring.hp(r.hp) + " / " + Scoring.hp(r.hpMax);
        int labelW = f.width(Component.translatable("teamrewind.stats.shared_hp")) + 8;
        g.drawString(f, hp, bx + labelW, y + 1, Ui.TEXT, false);
        Ui.hearts(g, bx + bw - 80, y, r.hp, r.hpMax);

        // --- joueurs
        List<PlayerStats> ranking = ClientStats.ranking();
        int listY = y + 16;
        int legendH = 14;
        int listH = by + bh - listY - legendH - 4;
        float maxTaken = 0.0F;
        for (PlayerStats p : ranking) maxTaken = Math.max(maxTaken, p.taken);

        int contentH = ranking.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));

        g.enableScissor(bx, listY, bx + bw, listY + listH);
        for (int i = 0; i < ranking.size(); i++) {
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;
            row(g, f, ranking.get(i), i, ry, maxTaken, mx, my, anim, my >= listY && my < listY + listH);
        }
        g.disableScissor();

        // --- légende
        legend(g, f, r, bx, by + bh - legendH + 2, bw);
    }

    private void tile(GuiGraphics g, Font f, int x, int y, int w, ItemStack icon,
                      String labelKey, String value, int color) {
        Ui.round(g, x, y, w, 38, 5, Ui.PANEL);
        if (icon != null) {
            Icons.item(g, icon, x + 8, y + 11, 1.0F);
        } else {
            Ui.heart(g, x + 11, y + 14, 2);
        }
        g.drawString(f, Component.translatable(labelKey), x + 32, y + 7, Ui.MUTED, false);
        Ui.text(g, f, value, x + 32, y + 18, 1.5F, color);
    }

    private void row(GuiGraphics g, Font f, PlayerStats p, int rank, int ry, float maxTaken,
                     int mx, int my, double anim, boolean listHover) {
        boolean hover = listHover && Ui.in(mx, my, bx, ry, bw, ROW - 2);
        Ui.round(g, bx, ry, bw, ROW - 2, 5, hover ? Ui.PANEL_HOVER : Ui.PANEL_HI);

        g.drawString(f, "#" + (rank + 1), bx + 7, ry + 9, rank == 0 ? Ui.GOLD : Ui.MUTED, false);
        Ui.face(g, p.id, bx + 28, ry + 3, 18);
        g.drawString(f, f.plainSubstrByWidth(p.name, 90), bx + 52, ry + 3, Ui.TEXT, false);
        g.drawString(f, Component.translatable("teamrewind.stats.line", p.kills, p.blocks, Scoring.hp(p.healed)),
                bx + 52, ry + 13, Ui.MUTED, false);

        String grade = Scoring.grade(p.score);
        int badge = 20;
        int badgeX = bx + bw - badge - 4;
        Ui.badge(g, f, badgeX, ry + 2, badge, grade);
        String score = Scoring.hp(p.score);
        g.drawString(f, score, badgeX - 6 - f.width(score), ry + 9, Scoring.color(grade), false);

        // PV perdus + barre par cause
        int numX = bx + 150;
        String lost = "-" + Scoring.hp(p.taken);
        g.drawString(f, lost, numX, ry + 9, Ui.ACCENT, false);
        int barX = numX + 42;
        int barW = Math.max(30, badgeX - 6 - f.width(score) - 10 - barX);
        causeBar(g, barX, ry + 9, barW, 8, p.causes, Math.max(maxTaken, 1.0F), anim);
        if (hover && Ui.in(mx, my, barX, ry + 5, barW, 16)) {
            tip = causeTip(Component.translatable("teamrewind.stats.damage_sources", p.name), p.causes);
        }
    }

    private void legend(GuiGraphics g, Font f, RunRecord r, int x, int y, int w) {
        float[] totals = r.totalCauses();
        int cx = x;
        for (Cause c : Cause.VALUES) {
            if (totals[c.ordinal()] <= 0.0F) continue;
            Component name = Icons.causeName(c);
            int need = 10 + f.width(name) + 8;
            if (cx + need > x + w) break;
            g.fill(cx, y + 1, cx + 6, y + 7, c.color);
            g.drawString(f, name, cx + 10, y, Ui.MUTED, false);
            cx += need;
        }
    }

    @Override
    boolean scroll(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) (delta * 18));
        return true;
    }
}
