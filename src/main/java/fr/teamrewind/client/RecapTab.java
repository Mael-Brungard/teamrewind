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

        int ty = y + 100;
        for (FormattedCharSequence line : f.split(Component.translatable("teamrewind.verdict." + grade), w - 16)) {
            g.drawString(f, line, x + 8, ty, Ui.TEXT, false);
            ty += 10;
            if (ty > y + 120) break;
        }

        ty = y + 126;
        ty = stat(g, f, x, ty, w, "teamrewind.stats.time", Scoring.time(r.ticks), Ui.TEXT);
        ty = stat(g, f, x, ty, w, "teamrewind.stats.hp_lost", "-" + Scoring.hp(r.totalTaken() * anim), Ui.ACCENT);
        ty = stat(g, f, x, ty, w, "teamrewind.stats.no_hit", Scoring.time(r.noHit), Ui.GREEN);

        g.drawString(f, Component.translatable("teamrewind.stats.run_end"), x + 10, ty + 6, Ui.MUTED, false);
        ty += 17;
        for (FormattedCharSequence line : f.split(deathMessage(r), w - 16)) {
            g.drawString(f, line, x + 8, ty, Ui.TEXT, false);
            ty += 10;
            if (ty > y + bh) break;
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

    private void table(GuiGraphics g, Font f, List<PlayerStats> ranking, int x, int y, int w,
                       int mx, int my, double anim) {
        int end = x + w - 6;
        int cScore = end - 196;
        int cLost = end - 152;
        int cHealed = end - 112;
        int cFriendly = end - 72;
        int cKills = end - 38;
        int cBlocks = end;

        int hy = y + 2;
        header(g, f, "teamrewind.stats.col.score", cScore + 44, hy);
        header(g, f, "teamrewind.stats.col.lost", cLost + 44, hy);
        header(g, f, "teamrewind.stats.col.healed", cHealed + 40, hy);
        header(g, f, "teamrewind.stats.col.friendly", cFriendly + 40, hy);
        header(g, f, "teamrewind.stats.col.kills", cKills + 34, hy);
        header(g, f, "teamrewind.stats.col.blocks", cBlocks, hy);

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
            g.drawString(f, f.plainSubstrByWidth(p.name, cScore - x - 36), x + 30, ry + 4, Ui.TEXT, false);

            // récompenses sous le nom
            int ix = x + 30;
            for (String key : p.awards) {
                if (ix + 11 > cScore) break;
                Icons.item(g, Icons.award(key), ix, ry + 13, 0.6F);
                if (inList && Ui.in(mx, my, ix, ry + 13, 10, 10)) tip = Icons.awardTip(key);
                ix += 11;
            }

            String grade = Scoring.grade(p.score);
            String score = grade + " " + Scoring.hp(p.score * anim);
            g.drawString(f, score, cScore + 44 - f.width(score), ry + 9, Scoring.color(grade), false);
            right(g, f, "-" + Scoring.hp(p.taken), cLost + 44, ry + 9, Ui.ACCENT);
            right(g, f, Scoring.hp(p.healed), cHealed + 40, ry + 9, Ui.GREEN);
            right(g, f, Scoring.hp(p.friendly), cFriendly + 40, ry + 9, p.friendly > 0.05F ? 0xFFE056FD : Ui.MUTED);
            right(g, f, String.valueOf(p.kills), cKills + 34, ry + 9, Ui.TEXT);
            right(g, f, String.valueOf(p.blocks), cBlocks, ry + 9, Ui.TEXT);

            if (inList && Ui.in(mx, my, cLost - 4, ry, 48, ROW - 2)) {
                tip = causeTip(Component.translatable("teamrewind.stats.damage_sources", p.name), p.causes);
            }
        }
        g.disableScissor();
    }

    private static void header(GuiGraphics g, Font f, String key, int rightEdge, int y) {
        Component c = Component.translatable(key);
        g.drawString(f, c, rightEdge - f.width(c), y, Ui.MUTED, false);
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
