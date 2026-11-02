package fr.teamrewind.client;

import fr.teamrewind.stats.Cause;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Onglet "En direct" : la run en cours, mise à jour en continu. */
final class LiveTab extends StatsTab {
    private static final int ROW = 26;
    private static final int BADGE = 20;
    private static final int FACE_X = 28;
    private static final int TEXT_X = 52;   // début du bloc nom + sous-titre, depuis le bord gauche
    private static final int NAME_MAX = 100;
    private static final int GAP = 8;
    private static final int BAR_MIN = 24;
    private static final int BAR_MAX = 150;
    private int scroll;

    /** Colonnes d'une ligne joueur, calculées une fois par image avec la largeur réelle des textes. */
    private record Cols(int textX, int textW, int numRight, int numW, int barX, int barW,
                        int zoneRight, int badgeX, int scoreRight) {}

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        RunRecord r = ClientStats.current;
        if (r == null) {
            message(g, f, bx, by, bw, bh,
                    Tr.t("teamrewind.stats.no_run"),
                    Tr.t("teamrewind.stats.no_run_hint"));
            return;
        }

        // --- trois tuiles
        int gap = 6;
        int tileW = (bw - 2 * gap) / 3;
        tile(g, f, bx, by, tileW, Icons.CLOCK, "teamrewind.stats.time",
                Scoring.time((int) ClientStats.liveTicks()), Ui.TEXT);
        tile(g, f, bx + tileW + gap, by, tileW, null, "teamrewind.stats.hp_lost",
                Scoring.lost(r.totalTaken() * Ui.ease(anim)), Fx.BLOOD_BRIGHT);
        tile(g, f, bx + 2 * (tileW + gap), by, tileW, Icons.SHIELD, "teamrewind.stats.no_hit",
                Scoring.time(r.noHit), Ui.GREEN);

        // --- vie partagée : le texte d'abord, les coeurs seulement s'il reste de la place
        int y = by + 46;
        Component sharedLabel = Tr.t("teamrewind.stats.shared_hp");
        g.drawString(f, sharedLabel, bx, y + 1, Ui.MUTED, false);
        String hp = Scoring.hp(r.hp) + " / " + Scoring.hp(r.hpMax);
        int hpX = bx + f.width(sharedLabel) + 8;
        g.drawString(f, hp, hpX, y + 1, Ui.TEXT, false);
        int barW = Math.min(170, bx + bw - (hpX + f.width(hp) + 14));
        if (barW >= 40 && r.hpMax > 0.0F) {
            float frac = Math.max(0.0F, Math.min(1.0F, r.hp / r.hpMax));
            int color = frac < 0.3F ? Ui.shade(Fx.BLOOD_BRIGHT, 0.25 * Fx.pulse(0.8)) : Fx.BLOOD;
            Fx.bloodBar(g, bx + bw - barW, y + 1, barW, 8, frac, color);
        }

        // --- joueurs
        List<PlayerStats> ranking = ClientStats.ranking();
        int listY = y + 16;
        int legendH = 14;
        int listH = by + bh - listY - legendH - 4;
        float maxTaken = 0.0F;
        for (PlayerStats p : ranking) maxTaken = Math.max(maxTaken, p.taken);

        int contentH = ranking.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));

        Cols cols = rowColumns(f, ranking);
        g.enableScissor(bx, listY, bx + bw, listY + listH);
        for (int i = 0; i < ranking.size(); i++) {
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;
            row(g, f, ranking.get(i), i, ry, cols, maxTaken, mx, my, anim, my >= listY && my < listY + listH);
        }
        g.disableScissor();

        // --- légende
        legend(g, f, r, bx, by + bh - legendH + 2, bw);
    }

    private void tile(GuiGraphics g, Font f, int x, int y, int w, ItemStack icon,
                      String labelKey, String value, int color) {
        Ui.round(g, x, y, w, 38, 5, Ui.PANEL);
        Fx.drips(g, x + 4, y, w - 8, x, Ui.alpha(Fx.BLOOD, 0.8), 7);
        if (icon != null) {
            Icons.item(g, icon, x + 8, y + 11, 1.0F);
        } else {
            Ui.heart(g, x + 11, y + 14, 2);
        }
        int tx = x + 32;
        int avail = Math.max(10, x + w - 6 - tx);
        g.drawString(f, f.plainSubstrByWidth(Tr.t(labelKey).getString(), avail), tx, y + 7, Ui.MUTED, false);
        if (f.width(value) * 1.5F <= avail) {
            Ui.text(g, f, value, tx, y + 18, 1.5F, color);
        } else {
            Ui.text(g, f, f.plainSubstrByWidth(value, avail), tx, y + 21, 1.0F, color);
        }
    }

    // ------------------------------------------------------------------ lignes joueurs

    private static String fullLine(PlayerStats p) {
        return Tr.t("teamrewind.stats.line", p.kills, p.blocks, Scoring.hp(p.healed)).getString();
    }

    /**
     * Répartit la largeur de droite à gauche : pastille, note, barre, PV perdus, puis le bloc nom + sous-titre
     * avec tout ce qui reste. Si ça ne tient pas, la barre rétrécit, puis disparaît, puis le texte est coupé :
     * rien ne se chevauche.
     */
    private Cols rowColumns(Font f, List<PlayerStats> ranking) {
        int right = bx + bw - 6;
        int badgeX = right - BADGE;
        int scoreRight = badgeX - 6;
        int zoneRight = scoreRight - f.width("100.0") - GAP;
        int textX = bx + TEXT_X;
        int numW = f.width("-100.0");

        int want = 40;
        for (PlayerStats p : ranking) {
            want = Math.max(want, Math.min(f.width(p.name), NAME_MAX));
            want = Math.max(want, f.width(fullLine(p)));
        }
        int textMin = Math.min(want, 110);
        int avail = Math.max(0, zoneRight - textX);
        int numAndBar = GAP + numW + 4;

        int textW;
        int barW;
        if (avail >= want + numAndBar + BAR_MIN) {
            textW = want;
            barW = Math.min(BAR_MAX, avail - want - numAndBar);
        } else if (avail >= textMin + numAndBar + BAR_MIN) {
            barW = BAR_MIN;
            textW = avail - numAndBar - BAR_MIN;
        } else {
            barW = 0;
            textW = Math.max(20, avail - GAP - numW);
        }
        int barX = zoneRight - barW;
        int numRight = barW > 0 ? barX - 4 : zoneRight;
        return new Cols(textX, textW, numRight, numW, barX, barW, zoneRight, badgeX, scoreRight);
    }

    private void row(GuiGraphics g, Font f, PlayerStats p, int rank, int ry, Cols c, float maxTaken,
                     int mx, int my, double anim, boolean listHover) {
        boolean hover = listHover && Ui.in(mx, my, bx, ry, bw, ROW - 2);
        if (hover) this.hover = "p" + rank;
        Ui.round(g, bx, ry, bw, ROW - 2, 5, hover ? Ui.PANEL_HOVER : Ui.PANEL_HI);

        g.drawString(f, "#" + (rank + 1), bx + 7, ry + 9, rank == 0 ? Ui.GOLD : Ui.MUTED, false);
        Ui.face(g, p.id, bx + FACE_X, ry + 3, 18);
        int tint = CompassHud.colorOf(p.id); // sa couleur sur la boussole de la barre d'XP
        if (tint != 0) CompassHud.dot(g, bx + FACE_X + 14, ry + 3 + 14, 3, tint, 1.0);

        // nom + sous-titre (version courte si la complète ne tient pas, coupée en dernier recours)
        String full = fullLine(p);
        String sub = full;
        if (f.width(sub) > c.textW()) {
            sub = Tr.t("teamrewind.stats.line_short", p.kills, p.blocks).getString();
        }
        g.drawString(f, f.plainSubstrByWidth(p.name, c.textW()), c.textX(), ry + 3, Ui.TEXT, false);
        g.drawString(f, f.plainSubstrByWidth(sub, c.textW()), c.textX(), ry + 13, Ui.MUTED, false);
        if (hover && Ui.in(mx, my, c.textX(), ry, c.textW(), ROW - 2)
                && (f.width(p.name) > c.textW() || !sub.equals(full))) {
            tip = List.of(Component.literal(p.name).withStyle(ChatFormatting.BOLD),
                    Component.literal(full).withStyle(ChatFormatting.GRAY));
        }

        // note
        RunRecord cur = ClientStats.current;
        String grade = cur == null ? Scoring.grade(p.score) : Scoring.liveGrade(cur, p.score);
        Ui.badge(g, f, c.badgeX(), ry + 2, BADGE, grade);
        String score = Scoring.hp(p.score);
        g.drawString(f, score, c.scoreRight() - f.width(score), ry + 9, Scoring.color(grade), false);

        // PV perdus (alignés à droite : la colonne reste droite d'une ligne à l'autre) + barre par cause
        String lost = Scoring.lost(p.taken);
        g.drawString(f, lost, c.numRight() - f.width(lost), ry + 9, p.taken < 0.05F ? Ui.MUTED : Ui.ACCENT, false);
        if (c.barW() > 0) {
            causeBar(g, c.barX(), ry + 9, c.barW(), 8, p.causes, Math.max(maxTaken, 1.0F), anim);
        }
        int zoneX = c.numRight() - c.numW();
        if (hover && Ui.in(mx, my, zoneX, ry + 4, c.zoneRight() - zoneX, ROW - 10)) {
            tip = causeTip(Tr.t("teamrewind.stats.damage_sources", p.name), p.causes);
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
