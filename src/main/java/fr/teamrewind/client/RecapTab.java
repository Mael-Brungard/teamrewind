package fr.teamrewind.client;

import com.google.gson.JsonParseException;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Onglet "Récap" : le bilan d'une run (la dernière par défaut) avec podium, tableau et récompenses. */
final class RecapTab extends StatsTab {
    private static final int[] MEDAL = {0xFFFFD43B, 0xFFC9D1DC, 0xFFCD7F32};
    private static final int[] PODIUM_H = {32, 22, 16};
    private static final int ROW = 26;

    private final StatsScreen screen;
    private int scroll;

    private RunRecord deathOf;
    private Component deathText = Component.empty();

    RecapTab(StatsScreen screen) {
        this.screen = screen;
    }

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        RunRecord r = screen.selectedRun();
        if (r == null) {
            message(g, f, bx, by, bw, bh, Component.translatable("teamrewind.stats.no_recap"), null);
            return;
        }
        int lw = Math.min(150, bw * 32 / 100);
        int rx = bx + lw + 8;
        int rw = bw - lw - 8;
        left(g, f, r, bx, by, lw, anim);

        List<PlayerStats> ranking = Scoring.ranking(r);
        podium(g, f, ranking, rx, by, rw, mx, my, anim);
        table(g, f, ranking, rx, by + 84, rw, mx, my, anim);
    }

    // ------------------------------------------------------------------ colonne de gauche

    private void left(GuiGraphics g, Font f, RunRecord r, int x, int y, int w, double anim) {
        Ui.round(g, x, y, w, bh, 5, Ui.PANEL);
        g.enableScissor(x, y, x + w, y + bh);

        g.drawString(f, Component.translatable("teamrewind.stats.run", r.number).withStyle(ChatFormatting.BOLD),
                x + 10, y + 8, Ui.TEXT, false);
        if (r.practice) {
            g.drawString(f, Component.translatable("teamrewind.stats.practice"),
                    x + w - 10 - f.width(Component.translatable("teamrewind.stats.practice")), y + 8, Ui.AMBER, false);
        }
        g.drawString(f, f.plainSubstrByWidth(date(r), w - 20), x + 10, y + 19, Ui.MUTED, false);

        String grade = Scoring.grade(r.score);
        Ui.badge(g, f, x + (w - 48) / 2, y + 32, 48, grade);
        Ui.big(g, f, Scoring.hp(r.score * anim) + " / 100", x + w / 2, y + 85, 1.1F, Scoring.color(grade));

        // Tout s'empile de haut en bas selon la place réellement prise par chaque bloc :
        // un verdict sur 3 lignes ne passe plus par-dessus les stats.
        int ty = y + 100;
        int shown = 0;
        for (FormattedCharSequence line : f.split(Component.translatable("teamrewind.verdict." + grade), w - 16)) {
            if (shown++ >= 3) break;
            g.drawString(f, line, x + 8, ty, Ui.TEXT, false);
            ty += 10;
        }

        ty += 6;
        ty = stat(g, f, x, ty, w, "teamrewind.stats.time", Scoring.time(r.ticks), Ui.TEXT);
        ty = stat(g, f, x, ty, w, "teamrewind.stats.hp_lost", Scoring.lost(r.totalTaken() * anim),
                r.totalTaken() < 0.05F ? Ui.MUTED : Ui.ACCENT);
        ty = stat(g, f, x, ty, w, "teamrewind.stats.no_hit", Scoring.time(r.noHit), Ui.GREEN);

        g.drawString(f, Component.translatable("teamrewind.stats.run_end"), x + 10, ty + 6, Ui.MUTED, false);
        ty += 17;
        for (FormattedCharSequence line : f.split(deathMessage(r), w - 16)) {
            if (ty + 8 > y + bh - 4) break;
            g.drawString(f, line, x + 8, ty, Ui.TEXT, false);
            ty += 10;
        }
        g.disableScissor();
    }

    private int stat(GuiGraphics g, Font f, int x, int y, int w, String labelKey, String value, int color) {
        g.drawString(f, Component.translatable(labelKey), x + 10, y, Ui.MUTED, false);
        g.drawString(f, value, x + w - 10 - f.width(value), y, color, false);
        return y + 11;
    }

    private Component deathMessage(RunRecord r) {
        if (r != deathOf) {
            deathOf = r;
            deathText = parse(r.death, r.victim);
        }
        return deathText;
    }

    private static Component parse(@Nullable String json, String victim) {
        if (json != null && !json.isEmpty()) {
            try {
                Component c = Component.Serializer.fromJson(json);
                if (c != null) return c;
            } catch (JsonParseException ignored) {
                // message abîmé : on retombe sur le nom de la victime
            }
        }
        return Component.translatable("teamrewind.death.unknown", victim);
    }

    // ------------------------------------------------------------------ podium

    private void podium(GuiGraphics g, Font f, List<PlayerStats> ranking, int x, int y, int w,
                        int mx, int my, double anim) {
        int count = Math.min(3, ranking.size());
        if (count == 0) return;
        int[] order = count >= 3 ? new int[] {1, 0, 2} : count == 2 ? new int[] {1, 0} : new int[] {0};
        int slotW = Math.min(76, w / 3);
        int total = count * slotW + (count - 1) * 6;
        int sx = x + (w - total) / 2;
        int baseY = y + 78;

        for (int k = 0; k < count; k++) {
            int rank = order[k];
            PlayerStats p = ranking.get(rank);
            int h = Math.max(2, (int) (PODIUM_H[rank] * anim));
            int px = sx + k * (slotW + 6);
            int top = baseY - h;
            int medal = MEDAL[rank];

            Ui.round(g, px, top, slotW, h, 3, Ui.alpha(medal, 0.30));
            g.fill(px + 2, top, px + slotW - 2, top + 2, medal);
            String grade = Scoring.grade(p.score);
            if (h >= 16) Ui.big(g, f, grade, px + slotW / 2, top + (h - 8) / 2 + 1, 1.3F, Scoring.color(grade));

            Ui.face(g, p.id, px + (slotW - 20) / 2, top - 23, 20);
            String name = f.plainSubstrByWidth(p.name, slotW);
            g.drawString(f, name, px + (slotW - f.width(name)) / 2, top - 33, rank == 0 ? Ui.GOLD : Ui.TEXT, false);

            if (Ui.in(mx, my, px, top - 34, slotW, h + 34)) {
                tip = List.of(Component.literal(p.name).withStyle(ChatFormatting.BOLD),
                        Component.translatable("teamrewind.stats.score_line", grade, Scoring.hp(p.score))
                                .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    // ------------------------------------------------------------------ tableau

    private static final String[] COL_KEYS = {"score", "lost", "healed", "friendly", "kills", "blocks"};
    /** Plus grande valeur attendue de chaque colonne : sert à calculer sa largeur. */
    private static final String[] COL_SAMPLES = {"S 100.0", "-100.0", "100.0", "10.0", "999", "99999"};
    private static final Component[] HEADS = new Component[COL_KEYS.length];
    private static final Component[] HEAD_TIPS = new Component[COL_KEYS.length];

    static {
        for (int i = 0; i < COL_KEYS.length; i++) {
            HEADS[i] = Component.translatable("teamrewind.stats.col." + COL_KEYS[i]);
            HEAD_TIPS[i] = Component.translatable("teamrewind.stats.col." + COL_KEYS[i] + ".tip");
        }
    }

    /**
     * Colonnes calculées de droite à gauche d'après la largeur réelle des textes ; quand la fenêtre est étroite
     * on retire les dernières (blocs, kills, tirs amis...) plutôt que de les écraser sur le nom.
     */
    private void table(GuiGraphics g, Font f, List<PlayerStats> ranking, int x, int y, int w,
                       int mx, int my, double anim) {
        int right = x + w - 8;
        int nameX = x + 30;
        int[] widths = new int[COL_KEYS.length];
        for (int i = 0; i < widths.length; i++) widths[i] = colWidth(f, HEADS[i], COL_SAMPLES[i]);
        int[] edges = columns(nameX + 50, right, widths);
        int free = freeRight(edges, widths, right); // le nom et les icônes s'arrêtent ici

        int hy = y + 2;
        boolean inHeader = my >= hy - 2 && my < hy + 11;
        for (int i = 0; i < edges.length; i++) {
            g.drawString(f, HEADS[i], edges[i] - f.width(HEADS[i]), hy, Ui.MUTED, false);
            if (inHeader && Ui.in(mx, my, edges[i] - widths[i], hy - 2, widths[i], 13)) {
                tip = List.of(HEAD_TIPS[i]);
            }
        }

        int listY = y + 14;
        int listH = by + bh - listY;
        int contentH = ranking.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));

        g.enableScissor(x, listY, x + w, listY + listH);
        boolean inList = my >= listY && my < listY + listH;
        for (int i = 0; i < ranking.size(); i++) {
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;
            PlayerStats p = ranking.get(i);
            Ui.round(g, x, ry, w, ROW - 2, 5, i % 2 == 0 ? Ui.PANEL : Ui.PANEL_HI);

            Ui.face(g, p.id, x + 8, ry + 4, 16);
            g.drawString(f, f.plainSubstrByWidth(p.name, free - nameX), nameX, ry + 4, Ui.TEXT, false);

            // récompenses sous le nom ; "+N" s'il n'y a pas la place pour toutes
            int ix = nameX;
            int shown = 0;
            for (String key : p.awards) {
                if (ix + 11 > free) break;
                Icons.item(g, Icons.award(key), ix, ry + 13, 0.6F);
                if (inList && Ui.in(mx, my, ix, ry + 13, 10, 10)) tip = Icons.awardTip(key);
                ix += 11;
                shown++;
            }
            if (shown < p.awards.size()) {
                String more = "+" + (p.awards.size() - shown);
                if (ix + f.width(more) <= free) g.drawString(f, more, ix, ry + 14, Ui.MUTED, false);
            }

            String grade = Scoring.grade(p.score);
            for (int k = 0; k < edges.length; k++) {
                String s;
                int color;
                switch (k) {
                    case 0 -> {
                        s = grade + " " + Scoring.hp(p.score * anim);
                        color = Scoring.color(grade);
                    }
                    case 1 -> {
                        s = Scoring.lost(p.taken);
                        color = p.taken < 0.05F ? Ui.MUTED : Ui.ACCENT;
                    }
                    case 2 -> {
                        s = Scoring.amount(p.healed);
                        color = p.healed < 0.05F ? Ui.MUTED : Ui.GREEN;
                    }
                    case 3 -> {
                        s = Scoring.amount(p.friendly);
                        color = p.friendly > 0.05F ? 0xFFE056FD : Ui.MUTED;
                    }
                    case 4 -> {
                        s = String.valueOf(p.kills);
                        color = Ui.TEXT;
                    }
                    default -> {
                        s = String.valueOf(p.blocks);
                        color = Ui.TEXT;
                    }
                }
                right(g, f, s, edges[k], ry + 9, color);
            }

            if (inList && edges.length > 1 && Ui.in(mx, my, edges[1] - widths[1] - 4, ry, widths[1] + 8, ROW - 2)) {
                tip = causeTip(Component.translatable("teamrewind.stats.damage_sources", p.name), p.causes);
            }
        }
        g.disableScissor();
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
