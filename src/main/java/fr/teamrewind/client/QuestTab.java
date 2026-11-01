package fr.teamrewind.client;

import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Onglet "Quête" : les neuf actes qui mènent à la mort de l'Ender Dragon, avec pour chacun ce qu'il faut faire,
 * quand l'équipe l'a franchi, qui l'a fait et si elle était dans les temps. C'est ce suivi qui donne sa note à la run.
 */
final class QuestTab extends StatsTab {
    private static final int ROW = 28;
    private static final int HEAD = 50;
    private static final ItemStack DRAGON = new ItemStack(Items.DRAGON_HEAD);

    private int scroll;

    @Override
    void opened() {
        scroll = 0;
    }

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        RunRecord r = ClientStats.current != null ? ClientStats.current : ClientStats.last();
        if (r == null || !Quest.tracked(r)) {
            message(g, f, bx, by, bw, bh,
                    Component.translatable("teamrewind.quest.tab.none"),
                    Component.translatable("teamrewind.quest.tab.none_hint"));
            return;
        }
        boolean live = r == ClientStats.current;
        int done = Quest.doneCount(r);
        int points = Quest.points(r);

        // ---- en-tête : titre, avancée, barre de points avec un repère par acte
        Icons.item(g, DRAGON, bx + 2, by - 1, 1.0F);
        Component title = Component.translatable(r.victory ? "teamrewind.quest.tab.title_win" : "teamrewind.quest.tab.title")
                .withStyle(ChatFormatting.BOLD);
        g.drawString(f, title, bx + 24, by + 2, r.victory ? Ui.GOLD : Ui.TEXT, false);
        Component sub = Component.translatable(live ? "teamrewind.quest.tab.live" : "teamrewind.quest.tab.run", r.number);
        g.drawString(f, sub, bx + 24, by + 13, Ui.MUTED, false);

        String count = Component.translatable("teamrewind.quest.tab.count", done, Quest.VALUES.length, points).getString();
        g.drawString(f, count, bx + bw - f.width(count), by + 2, Ui.GOLD, false);
        String score = Component.translatable("teamrewind.quest.tab.score", Scoring.hp(Quest.score(r)),
                Scoring.hp(r.score), Scoring.liveGrade(r, r.score)).getString();
        if (f.width(score) + f.width(title) + 40 < bw) {
            g.drawString(f, score, bx + bw - f.width(score), by + 13, Ui.MUTED, false);
        }

        int barY = by + 30;
        Fx.bloodBar(g, bx, barY, bw, 7, (float) (points / 100.0 * Ui.ease(anim)), r.victory ? Ui.GOLD : Fx.BLOOD);
        int cum = 0;
        for (Quest q : Quest.VALUES) {
            cum += q.weight;
            if (cum >= 100) break;
            int x = bx + (int) (bw * (cum / 100.0));
            g.fill(x, barY, x + 1, barY + 7, 0x66FFFFFF);
        }

        // ---- les actes
        int listY = by + HEAD;
        int listH = by + bh - listY;
        int contentH = Quest.VALUES.length * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - listH)));
        Quest next = Quest.next(r);

        g.enableScissor(bx, listY, bx + bw, listY + listH);
        for (int i = 0; i < Quest.VALUES.length; i++) {
            int ry = listY + i * ROW - scroll;
            if (ry + ROW < listY || ry > listY + listH) continue;
            row(g, f, r, Quest.VALUES[i], ry, Quest.VALUES[i] == next, mx, my, my >= listY && my < listY + listH);
        }
        g.disableScissor();
    }

    private void row(GuiGraphics g, Font f, RunRecord r, Quest q, int ry, boolean isNext, int mx, int my, boolean listHover) {
        boolean done = Quest.done(r, q);
        boolean hover = listHover && Ui.in(mx, my, bx, ry, bw, ROW - 3);
        if (hover) this.hover = "q" + q.ordinal();
        Ui.round(g, bx, ry, bw, ROW - 3, 5, hover ? Ui.PANEL_HOVER : (isNext ? Ui.PANEL_HI : Ui.PANEL));
        int accent = done ? Ui.GOLD : isNext ? Ui.shade(Fx.BLOOD_BRIGHT, 0.2 * Fx.pulse(1.2)) : Ui.TRACK;
        g.fill(bx, ry + 4, bx + 2, ry + ROW - 7, accent);

        // numéro de l'acte (ou coche quand il est franchi)
        String roman = q.roman();
        int numX = bx + 20 - f.width(roman) / 2;
        g.drawString(f, roman, numX, ry + 10, done ? Ui.GOLD : isNext ? Ui.TEXT : Ui.MUTED, false);

        // colonne de droite : points puis temps
        int right = bx + bw - 8;
        String pts = "+" + q.weight;
        g.drawString(f, pts, right - f.width(pts), ry + 4, done ? Ui.GOLD : Ui.MUTED, false);
        String time;
        int timeColor;
        if (done) {
            int ticks = Quest.ticksOf(r, q);
            time = Scoring.time(ticks);
            timeColor = ticks <= q.parMinutes * 1200 ? Ui.GREEN : Ui.AMBER;
        } else {
            time = "≤ " + q.parMinutes + " min";
            timeColor = Ui.MUTED;
        }
        g.drawString(f, time, right - f.width(time), ry + 14, timeColor, false);
        int colW = Math.max(f.width(time), f.width(pts)) + 12;

        // nom + détail
        int textX = bx + 38;
        int textW = Math.max(30, right - colW - textX);
        Component name = Component.translatable(q.nameKey());
        if (isNext) name = name.copy().withStyle(ChatFormatting.BOLD);
        g.drawString(f, f.plainSubstrByWidth(name.getString(), textW), textX, ry + 4, done || isNext ? Ui.TEXT : Ui.MUTED, false);
        String detail;
        if (done) {
            String who = nameOf(r, r.questBy[q.ordinal()]);
            detail = Component.translatable("teamrewind.quest.row.done", who).getString();
            if (Quest.pace(r, q) >= 0.999) detail += "  " + Component.translatable("teamrewind.quest.row.onpace").getString();
        } else {
            detail = Component.translatable(q.hintKey()).getString();
        }
        g.drawString(f, f.plainSubstrByWidth(detail, textW), textX, ry + 14, done ? Ui.MUTED : (isNext ? Ui.TEXT : Ui.MUTED), false);
        if (hover && f.width(detail) > textW) {
            tip = List.of(name, Component.literal(detail).withStyle(ChatFormatting.GRAY));
        }
    }

    private static String nameOf(RunRecord r, String id) {
        if (id == null || id.isEmpty()) return "?";
        for (PlayerStats p : r.players) {
            if (p.id.equals(id)) return p.name;
        }
        return "?";
    }

    @Override
    boolean scroll(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) (delta * 18));
        return true;
    }
}
