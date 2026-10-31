package fr.teamrewind.client;

import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Onglet "Historique" : courbe des notes et liste de toutes les runs, la plus récente en premier. */
final class HistoryTab extends StatsTab {
    private static final int ROW = 24;
    private static final int CHART_H = 46;
    private static final int MAX_BARS = 40;

    private final StatsScreen screen;
    private final DateFormat dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private int scroll;

    // zones cliquables, remplies pendant le rendu
    private final List<int[]> barHits = new ArrayList<>(); // x, y, w, h, index dans history
    private int listY;
    private int listH;

    HistoryTab(StatsScreen screen) {
        this.screen = screen;
    }

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        List<RunRecord> runs = ClientStats.history;
        barHits.clear();
        if (runs.isEmpty()) {
            message(g, f, bx, by, bw, bh, Component.translatable("teamrewind.stats.no_history"), null);
            return;
        }

        chart(g, f, runs, mx, my, anim);

        // --- colonnes : calculées d'après la largeur réelle des textes. La date saute d'abord si c'est trop étroit.
        RunRecord latest = runs.get(runs.size() - 1);
        int pad = 8;
        int numW = f.width("#" + latest.number);
        int dateW = f.width(dateFormat.format(new Date(latest.startedAt)));
        int timeW = Math.max(f.width("0:00:00"), f.width(Component.translatable("teamrewind.stats.time")));
        int lostW = 11 + Math.max(f.width("-999.9"), f.width(Component.translatable("teamrewind.stats.col.lost")));
        int gradeW = 22 + Math.max(f.width("100.0"), f.width(Component.translatable("teamrewind.stats.col.score")));
        int tagW = f.width(Component.translatable("teamrewind.stats.practice")) + 8;

        boolean showDate = true;
        int x0 = bx + pad;
        int cDate = x0 + Math.max(numW, f.width(Component.translatable("teamrewind.stats.run_short"))) + 12;
        int cTime = cDate + dateW + 12;
        if (bx + bw - (cTime + timeW + 14 + lostW + 14 + gradeW + 14 + 14) - tagW < 70) {
            showDate = false; // pas assez de place pour le nom de la victime : on retire la date
            cTime = cDate;
        }
        int cHp = cTime + timeW + 14;
        int cGrade = cHp + lostW + 14;
        int cEnd = cGrade + gradeW + 14;
        int cName = cEnd + 14;
        int nameMax = Math.max(0, bx + bw - 6 - cName - tagW);

        int y = by + CHART_H + 8;
        header(g, f, "teamrewind.stats.run_short", x0, y, 0);
        if (showDate) header(g, f, "teamrewind.stats.col.date", cDate, y, 0);
        header(g, f, "teamrewind.stats.time", cTime, y, 0);
        header(g, f, "teamrewind.stats.col.lost", cHp + 11, y, 0);
        header(g, f, "teamrewind.stats.col.score", cGrade, y, 0);
        header(g, f, "teamrewind.stats.run_end", cEnd, y, bx + bw - 6 - cEnd);

        // --- liste
        listY = y + 12;
        listH = by + bh - listY;
        int contentH = runs.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));

        g.enableScissor(bx, listY, bx + bw, listY + listH);
        boolean inList = my >= listY && my < listY + listH;
        for (int i = 0; i < runs.size(); i++) {
            RunRecord r = runs.get(runs.size() - 1 - i);
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;

            boolean rowHover = inList && Ui.in(mx, my, bx, ry, bw, ROW - 2);
            if (rowHover) this.hover = "run" + i;
            boolean selected = r == screen.selectedRun();
            Ui.round(g, bx, ry, bw, ROW - 2, 5, rowHover ? Ui.PANEL_HOVER : (selected ? Ui.PANEL_HI : Ui.PANEL));
            if (selected) g.fill(bx, ry + 4, bx + 2, ry + ROW - 6, Fx.BLOOD_BRIGHT);

            int dim = 0xFF7C8494; // runs d'essai : grisées
            int text = r.practice ? dim : Ui.TEXT;
            String grade = Scoring.grade(r.score);

            g.drawString(f, "#" + r.number, x0, ry + 8, r.practice ? dim : Ui.GOLD, false);
            if (showDate) g.drawString(f, dateFormat.format(new Date(r.startedAt)), cDate, ry + 8, Ui.MUTED, false);
            g.drawString(f, Scoring.time(r.ticks), cTime, ry + 8, text, false);
            Ui.heart(g, cHp, ry + 7, 2);
            g.drawString(f, Scoring.lost(r.totalTaken()), cHp + 11, ry + 8,
                    r.practice ? dim : (r.totalTaken() < 0.05F ? Ui.MUTED : Ui.ACCENT), false);
            Ui.badge(g, f, cGrade, ry + 2, 18, grade);
            g.drawString(f, Scoring.hp(r.score), cGrade + 22, ry + 8, r.practice ? dim : Scoring.color(grade), false);

            Icons.item(g, Icons.SKULL, cEnd, ry + 5, 0.75F);
            g.drawString(f, f.plainSubstrByWidth(r.victim, nameMax), cName, ry + 8, text, false);
            if (r.practice) {
                Component tag = Component.translatable("teamrewind.stats.practice");
                g.drawString(f, tag, bx + bw - 6 - f.width(tag), ry + 8, Ui.AMBER, false);
            }
        }
        g.disableScissor();
    }

    /** Une barre par run (la hauteur = la note, la couleur = la lettre). */
    private void chart(GuiGraphics g, Font f, List<RunRecord> runs, int mx, int my, double anim) {
        Ui.round(g, bx, by, bw, CHART_H, 5, Ui.PANEL);
        int first = Math.max(0, runs.size() - MAX_BARS);
        int count = runs.size() - first;
        int inner = bw - 16;
        int slot = Math.max(3, Math.min(16, inner / count));
        int width = Math.max(2, slot - 2);
        int left = bx + 8 + Math.max(0, (inner - count * slot) / 2);
        int base = by + CHART_H - 6;
        int maxH = CHART_H - 14;

        g.fill(bx + 8, base - (int) (maxH * 0.6) , bx + bw - 8, base - (int) (maxH * 0.6) + 1, 0x30FFFFFF); // repère "C" (60)
        g.fill(bx + 6, base, bx + bw - 6, base + 1, Ui.alpha(Fx.BLOOD, 0.8)); // le sol

        for (int i = 0; i < count; i++) {
            RunRecord r = runs.get(first + i);
            int h = Math.max(2, (int) (maxH * Math.min(100.0F, r.score) / 100.0F * anim));
            int x = left + i * slot;
            int color = r.practice ? 0xFF4A5160 : Scoring.color(r.score);
            // une petite pierre tombale par run : sommet arrondi, croix gravee sur les plus hautes
            g.fill(x, base - h + 2, x + width, base, color);
            g.fill(x + 1, base - h + 1, x + width - 1, base - h + 2, color);
            if (width >= 6) g.fill(x + 2, base - h, x + width - 2, base - h + 1, color);
            if (width >= 8 && h >= 12) {
                int cx = x + width / 2;
                int dark = Ui.shade(color, -0.6);
                g.fill(cx, base - h + 4, cx + 1, base - h + 9, dark);
                g.fill(cx - 1, base - h + 5, cx + 2, base - h + 6, dark);
            }
            barHits.add(new int[] {x - 1, by, slot, CHART_H, first + i});
            if (Ui.in(mx, my, x - 1, by, slot, CHART_H)) {
                hover = "bar" + i;
                g.fill(x - 1, by + 3, x + width + 1, base + 2, 0x30FFFFFF);
                tip = List.of(
                        Component.translatable("teamrewind.stats.run", r.number).withStyle(ChatFormatting.BOLD),
                        Component.translatable("teamrewind.stats.score_line", Scoring.grade(r.score), Scoring.hp(r.score))
                                .withStyle(ChatFormatting.GRAY),
                        Component.literal(Scoring.time(r.ticks) + "  " + Scoring.lost(r.totalTaken()))
                                .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** En-tête de colonne ; {@code maxWidth} > 0 : coupé pour ne pas déborder du panneau. */
    private static void header(GuiGraphics g, Font f, String key, int x, int y, int maxWidth) {
        String text = Component.translatable(key).getString();
        g.drawString(f, maxWidth > 0 ? f.plainSubstrByWidth(text, maxWidth) : text, x, y, Ui.MUTED, false);
    }

    @Override
    boolean click(double mx, double my) {
        List<RunRecord> runs = ClientStats.history;
        for (int[] b : barHits) {
            if (Ui.in(mx, my, b[0], b[1], b[2], b[3]) && b[4] < runs.size()) {
                screen.select(runs.get(b[4]), true);
                return true;
            }
        }
        if (my >= listY && my < listY + listH) {
            int index = (int) ((my - listY + scroll) / ROW);
            if (index >= 0 && index < runs.size()) {
                screen.select(runs.get(runs.size() - 1 - index), true);
                return true;
            }
        }
        return false;
    }

    @Override
    boolean scroll(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) (delta * 18));
        return true;
    }
}
