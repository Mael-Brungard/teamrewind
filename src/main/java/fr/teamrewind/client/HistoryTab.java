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

        // --- en-têtes
        int y = by + CHART_H + 8;
        int cDate = bx + 46;
        int cTime = bx + 150;
        int cHp = bx + 202;
        int cGrade = bx + 268;
        int cEnd = bx + 318;
        header(g, f, "teamrewind.stats.run_short", bx + 8, y);
        header(g, f, "teamrewind.stats.col.date", cDate, y);
        header(g, f, "teamrewind.stats.time", cTime, y);
        header(g, f, "teamrewind.stats.col.lost", cHp, y);
        header(g, f, "teamrewind.stats.col.score", cGrade, y);
        header(g, f, "teamrewind.stats.run_end", cEnd, y);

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

            boolean hover = inList && Ui.in(mx, my, bx, ry, bw, ROW - 2);
            boolean selected = r == screen.selectedRun();
            Ui.round(g, bx, ry, bw, ROW - 2, 5, hover ? Ui.PANEL_HOVER : (selected ? Ui.PANEL_HI : Ui.PANEL));
            if (selected) g.fill(bx, ry + 4, bx + 2, ry + ROW - 6, Ui.ACCENT);

            int dim = 0xFF7C8494; // runs d'essai : grisées
            int text = r.practice ? dim : Ui.TEXT;
            String grade = Scoring.grade(r.score);

            g.drawString(f, "#" + r.number, bx + 8, ry + 8, r.practice ? dim : Ui.GOLD, false);
            g.drawString(f, dateFormat.format(new Date(r.startedAt)), cDate, ry + 8, Ui.MUTED, false);
            g.drawString(f, Scoring.time(r.ticks), cTime, ry + 8, text, false);
            Ui.heart(g, cHp, ry + 7, 2);
            g.drawString(f, "-" + Scoring.hp(r.totalTaken()), cHp + 11, ry + 8, r.practice ? dim : Ui.ACCENT, false);
            Ui.badge(g, f, cGrade, ry + 2, 18, grade);
            g.drawString(f, Scoring.hp(r.score), cGrade + 22, ry + 8, r.practice ? dim : Scoring.color(grade), false);

            Icons.item(g, Icons.SKULL, cEnd, ry + 5, 0.75F);
            int nameX = cEnd + 14;
            String victim = f.plainSubstrByWidth(r.victim, bx + bw - nameX - (r.practice ? 44 : 6));
            g.drawString(f, victim, nameX, ry + 8, text, false);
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

        for (int i = 0; i < count; i++) {
            RunRecord r = runs.get(first + i);
            int h = Math.max(2, (int) (maxH * Math.min(100.0F, r.score) / 100.0F * anim));
            int x = left + i * slot;
            int color = r.practice ? 0xFF4A5160 : Scoring.color(r.score);
            g.fill(x, base - h, x + width, base, color);
            barHits.add(new int[] {x - 1, by, slot, CHART_H, first + i});
            if (Ui.in(mx, my, x - 1, by, slot, CHART_H)) {
                g.fill(x - 1, by + 3, x + width + 1, base + 2, 0x30FFFFFF);
                tip = List.of(
                        Component.translatable("teamrewind.stats.run", r.number).withStyle(ChatFormatting.BOLD),
                        Component.translatable("teamrewind.stats.score_line", Scoring.grade(r.score), Scoring.hp(r.score))
                                .withStyle(ChatFormatting.GRAY),
                        Component.literal(Scoring.time(r.ticks) + "  -" + Scoring.hp(r.totalTaken()))
                                .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static void header(GuiGraphics g, Font f, String key, int x, int y) {
        g.drawString(f, Component.translatable(key), x, y, Ui.MUTED, false);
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
