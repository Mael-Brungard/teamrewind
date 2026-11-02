package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.QuestCatalog;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntUnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Onglet « Quêtes » : le dossier de la run, vu par le Directeur.
 *
 * <ul>
 *   <li><b>La route</b>, en haut : les neuf actes de la quête du Dragon, chacun avec son objet, posés sur la barre de
 *       points. Franchi = doré, en cours = qui bat, à venir = voilé.</li>
 *   <li><b>À gauche</b>, les expériences du Directeur (icône, état, avancée) et, dessous, sa <i>surveillance</i> : les trois
 *       jauges qui montent quand l'équipe a faim, est blessée ou dans le noir, et le répit avant qu'il propose quoi que ce soit.</li>
 *   <li><b>À droite</b>, le dossier choisi : le Directeur l'explique lettre par lettre dans son moniteur, puis l'objectif,
 *       la liste à cocher (avec les objets) ou la jauge, et la récompense en cases. Un tampon marque ce qui est réussi
 *       ou abandonné.</li>
 * </ul>
 *
 * Les quêtes sont communes à toute l'équipe : l'avancée vient du serveur (les actes via la run en cours, les expériences
 * et la surveillance via {@link ClientStats}), donc tous les joueurs voient la même chose. Clavier : ↑ ↓ pour parcourir
 * les dossiers, Début / Fin, Page ↑ / Page ↓ pour faire défiler le texte. Un clic dans le dossier coupe la parole au Directeur.
 */
final class QuestTab extends StatsTab {
    private static final int HEAD = 56;
    private static final int ROW = 22;
    private static final int SECTION = 15;
    private static final int NODE = 18;
    private static final int LINE = 10;
    /** Identifiants de dossier : 0..8 = actes, 100.. = expériences (dans l'ordre de la run). */
    private static final int EXP_BASE = 100;

    private static final int TODO = 0;
    private static final int ACTIVE = 1;
    private static final int DONE = 2;
    private static final int SKIPPED = 3;

    private static final ItemStack EYE = new ItemStack(Items.ENDER_EYE);
    private static final IntUnaryOperator PAL = c -> DirectorArt.color((char) c);
    private static final int[][] PUPIL_LEFT = {{7, 13}, {8, 13}};
    private static final int[][] PUPIL_RIGHT = {{14, 13}, {15, 13}, {14, 14}, {15, 14}};

    /** Dossier choisi ; -1 = automatique (l'expérience en cours, sinon le prochain acte). */
    private int sel = -1;
    private int shownNow;
    private int listScroll;
    private int detailScroll;
    private int listContent;
    private int rowsH;
    private int detailContentH;
    private boolean reveal;

    private String typedKey = "";
    private long typedAt;
    private long selectedAt;
    private int lastBlip;
    private boolean typing;
    private String stampKey = "";
    private long stampAt;

    // zones de clic, recalculées à chaque image : {x, y, w, h, id}
    private final List<int[]> hits = new ArrayList<>();
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int rowsY;
    private int detailX;
    private int detailY;
    private int detailW;
    private int detailH;

    @Override
    void opened() {
        sel = -1;
        listScroll = 0;
        detailScroll = 0;
        typedKey = "";
        stampKey = "";
        reveal = true;
    }

    // ================================================================== rendu

    @Override
    void render(GuiGraphics g, Font f, int mx, int my, double anim) {
        RunRecord r = ClientStats.current != null ? ClientStats.current : ClientStats.last();
        if (r == null || !Quest.tracked(r)) {
            message(g, f, bx, by, bw, bh,
                    Tr.t("teamrewind.quest.tab.none"),
                    Tr.t("teamrewind.quest.tab.none_hint"));
            return;
        }
        boolean live = r == ClientStats.current;
        List<Packets.ExperimentsMsg.Entry> exps = live ? ClientStats.experiments : List.of();
        hits.clear();

        if (sel != -1 && !valid(sel, exps)) sel = -1;
        int shown = sel != -1 ? sel : defaultSel(r, exps);
        shownNow = shown;

        header(g, f, r, live, exps, shown, mx, my, anim);

        int top = by + HEAD;
        int areaH = Math.max(40, by + bh - top);
        int gap = 8;
        boolean wide = bw >= 250;
        listW = wide ? Mth.clamp((int) (bw * 0.38), 118, 188) : 0;
        listX = bx;
        listY = top;
        listH = areaH;
        detailX = bx + (wide ? listW + gap : 0);
        detailY = top;
        detailW = bw - (wide ? listW + gap : 0);
        detailH = areaH;

        if (wide) drawList(g, f, r, live, exps, shown, mx, my, anim);
        drawDetail(g, f, r, exps, shown, mx, my);
    }

    // ------------------------------------------------------------------ en-tête : titre, compteurs, route

    private void header(GuiGraphics g, Font f, RunRecord r, boolean live, List<Packets.ExperimentsMsg.Entry> exps,
                        int shown, int mx, int my, double anim) {
        int done = Quest.doneCount(r);
        int points = Quest.points(r);

        Component title = Tr.t(r.victory ? "teamrewind.quest.tab.title_win" : "teamrewind.quest.tab.title")
                .withStyle(ChatFormatting.BOLD);
        g.drawString(f, title, bx, by + 1, r.victory ? Ui.GOLD : Ui.TEXT, false);
        g.drawString(f, Tr.t(live ? "teamrewind.quest.tab.live" : "teamrewind.quest.tab.run", r.number), bx, by + 12, Ui.MUTED, false);

        String count = Tr.t("teamrewind.quest.tab.count", done, Quest.VALUES.length, points).getString();
        g.drawString(f, count, bx + bw - f.width(count), by + 1, Ui.GOLD, false);
        if (live && !exps.isEmpty()) {
            int ok = 0;
            for (Packets.ExperimentsMsg.Entry e : exps) {
                if (e.state() == DONE) ok++;
            }
            String ex = Tr.t("teamrewind.quest.tab.exps", ok, exps.size()).getString();
            if (f.width(ex) + f.width(title) + 70 < bw) g.drawString(f, ex, bx + bw - f.width(ex), by + 12, Ui.MUTED, false);
        }

        // ---- la route : neuf objets posés sur la barre de points
        int n = Quest.VALUES.length;
        int half = NODE / 2;
        int y0 = by + 25;
        int[] xs = new int[n];
        int cum = 0;
        for (Quest q : Quest.VALUES) {
            double mid = (cum + q.weight / 2.0) / 100.0;
            xs[q.ordinal()] = bx + Mth.clamp((int) Math.round(mid * bw), half, Math.max(half, bw - half));
            cum += q.weight;
        }
        int step = NODE + 2;
        for (int i = 1; i < n; i++) xs[i] = Math.max(xs[i], xs[i - 1] + step);
        int limit = bx + bw - half;
        if (xs[n - 1] > limit) {
            xs[n - 1] = limit;
            for (int i = n - 2; i >= 0; i--) xs[i] = Math.min(xs[i], xs[i + 1] - step);
        }

        int barY = y0 + NODE + 3;
        Fx.bloodBar(g, bx, barY, bw, 6, (float) (points / 100.0 * Ui.ease(anim)), r.victory ? Ui.GOLD : Fx.BLOOD);
        int edge = 0;
        for (Quest q : Quest.VALUES) {
            edge += q.weight;
            if (edge >= 100) break;
            int x = bx + (int) (bw * (edge / 100.0));
            g.fill(x, barY, x + 1, barY + 6, 0x66FFFFFF);
        }

        Quest next = Quest.next(r);
        for (int i = 0; i + 1 < n; i++) { // le chemin entre deux objets
            boolean lit = Quest.done(r, Quest.VALUES[i]) && Quest.done(r, Quest.VALUES[i + 1]);
            g.fill(xs[i] + half, y0 + half, xs[i + 1] - half, y0 + half + 1, lit ? Ui.alpha(Ui.GOLD, 0.7) : Ui.TRACK);
        }
        for (Quest q : Quest.VALUES) {
            int i = q.ordinal();
            int state = Quest.done(r, q) ? DONE : q == next ? ACTIVE : TODO;
            double appear = Ui.ease(Mth.clamp(anim * 1.6 - i * 0.07, 0.0, 1.0));
            node(g, f, q, xs[i], y0 + (int) Math.round((1.0 - appear) * -7.0), state, shown == i, appear, mx, my, r, y0);
        }
    }

    private void node(GuiGraphics g, Font f, Quest q, int cx, int y, int state, boolean selected, double appear,
                      int mx, int my, RunRecord r, int hitY) {
        int half = NODE / 2;
        int x0 = cx - half;
        boolean over = Ui.in(mx, my, x0 - 1, hitY - 1, NODE + 2, NODE + 2);
        hits.add(new int[] {x0, hitY, NODE, NODE, q.ordinal()});
        if (over) {
            this.hover = "n" + q.ordinal();
            this.tip = tipOf(dossier(r, List.of(), q.ordinal()));
        }

        int ring = selected ? Ui.TEXT
                : state == DONE ? Ui.GOLD
                : state == ACTIVE ? Ui.shade(Fx.BLOOD_BRIGHT, 0.15 * Fx.pulse(1.1))
                : over ? Ui.MUTED : Ui.TRACK;
        int fill = state == DONE ? Ui.alpha(Ui.GOLD, 0.20)
                : state == ACTIVE ? Ui.alpha(Fx.BLOOD, 0.35 + 0.25 * Fx.pulse(1.1))
                : over ? Ui.PANEL_HOVER : Ui.PANEL_HI;
        if (appear < 0.15) return; // le jeu dessinerait ce qui est presque transparent en opaque
        Ui.round(g, x0 - 1, y - 1, NODE + 2, NODE + 2, 5, Ui.alpha(ring, appear));
        Ui.round(g, x0, y, NODE, NODE, 4, Ui.alpha(0xFF0B080C, 0.95 * appear));
        Ui.round(g, x0, y, NODE, NODE, 4, Ui.alpha(fill, appear));
        double dim = state == DONE ? 0.0 : state == ACTIVE ? 0.0 : over || selected ? 0.35 : 0.62;
        Icons.itemDim(g, QuestCatalog.actIcon(q), cx - 8, y + 1, 1.0F, dim);
        if (state == DONE) { // une pastille dorée dans le coin
            Ui.round(g, x0 + NODE - 6, y + NODE - 6, 7, 7, 3, 0xFF0B080C);
            check(g, x0 + NODE - 5, y + NODE - 4, Ui.GOLD);
        }
    }

    private static boolean valid(int id, List<Packets.ExperimentsMsg.Entry> exps) {
        if (id >= EXP_BASE) return id - EXP_BASE < exps.size();
        return id >= 0 && id < Quest.VALUES.length;
    }

    private static int defaultSel(RunRecord r, List<Packets.ExperimentsMsg.Entry> exps) {
        for (int i = 0; i < exps.size(); i++) {
            if (exps.get(i).state() == ACTIVE) return EXP_BASE + i;
        }
        Quest next = Quest.next(r);
        return next != null ? next.ordinal() : Quest.DRAGON.ordinal();
    }

    // ------------------------------------------------------------------ la liste des expériences

    private void drawList(GuiGraphics g, Font f, RunRecord r, boolean live, List<Packets.ExperimentsMsg.Entry> exps,
                          int shown, int mx, int my, double anim) {
        boolean showWatch = live && !exps.isEmpty();
        int watchH = showWatch ? watchHeight() : 0;
        boolean pinned = showWatch && listH >= watchH + 66;
        rowsY = listY;
        rowsH = pinned ? listH - watchH - 5 : listH;
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, listContent - rowsH));

        g.enableScissor(listX, rowsY, listX + listW, rowsY + rowsH);
        int y = rowsY - listScroll;
        y = section(g, f, y, Tr.get("teamrewind.quest.tab.sec.exps"), live ? exps : List.of());
        if (!live || exps.isEmpty()) {
            String note = Tr.get(!live ? "teamrewind.quest.tab.exp_past" : "teamrewind.quest.tab.exp_none");
            for (String line : wrap(f, note, listW - 8)) {
                g.drawString(f, line, listX + 4, y + 2, Ui.MUTED, false);
                y += LINE;
            }
            y += 4;
        } else {
            boolean over = Ui.in(mx, my, listX, rowsY, listW, rowsH);
            for (int i = 0; i < exps.size(); i++) {
                double appear = Ui.ease(Mth.clamp(anim * 1.7 - i * 0.12, 0.0, 1.0));
                row(g, f, y, i, exps.get(i), shown, mx, my, over, appear, r);
                y += ROW;
            }
        }
        if (showWatch && !pinned) {
            drawWatch(g, f, listX, y + 3, listW, mx, my, true, exps);
            y += watchH + 3;
        }
        g.disableScissor();
        listContent = y + listScroll - rowsY;

        if (listContent > rowsH) scrollbar(g, listX + listW - 2, rowsY, rowsH, listScroll, listContent);
        if (pinned) drawWatch(g, f, listX, listY + listH - watchH, listW, mx, my, false, exps);
    }

    private int section(GuiGraphics g, Font f, int y, String label, List<Packets.ExperimentsMsg.Entry> exps) {
        g.drawString(f, label, listX + 3, y + 3, Fx.BLOOD_BRIGHT, false);
        int lw = f.width(label);
        int right = listX + listW - 2;
        if (!exps.isEmpty()) {
            int ok = 0;
            for (Packets.ExperimentsMsg.Entry e : exps) {
                if (e.state() == DONE) ok++;
            }
            String c = ok + "/" + exps.size();
            g.drawString(f, c, right - f.width(c), y + 3, Ui.MUTED, false);
            right -= f.width(c) + 4;
        }
        if (right > listX + lw + 10) g.fill(listX + lw + 8, y + 7, right, y + 8, Ui.alpha(Fx.BLOOD_DARK, 0.9));
        return y + SECTION;
    }

    private void row(GuiGraphics g, Font f, int y, int index, Packets.ExperimentsMsg.Entry e, int shown, int mx, int my,
                     boolean listHover, double appear, RunRecord r) {
        int id = EXP_BASE + index;
        boolean sealed = e.key().isEmpty();
        int rh = ROW - 2;
        boolean visible = y + ROW > rowsY && y < rowsY + rowsH;
        boolean over = listHover && visible && Ui.in(mx, my, listX, y, listW, rh);
        boolean selected = id == shown;
        if (visible) hits.add(new int[] {listX, y, listW, rh, id});
        if (over) {
            this.hover = "q" + id;
            this.tip = tipOf(dossier(r, ClientStats.experiments, id));
        }
        if (selected && reveal && visible) reveal = false;
        if (selected && reveal) { // la sélection au clavier sort de la zone visible : on fait défiler jusqu'à elle
            if (y < rowsY) listScroll = Math.max(0, listScroll - (rowsY - y));
            else if (y + ROW > rowsY + rowsH) listScroll += y + ROW - (rowsY + rowsH);
            reveal = false;
        }
        if (appear < 0.15) return;

        int slide = (int) Math.round((1.0 - appear) * -16.0);
        int x = listX + slide;
        int state = e.state();
        Ui.round(g, x, y, listW, rh, 4, Ui.alpha(selected ? Ui.PANEL_HOVER : over ? Ui.PANEL_HI : Ui.PANEL, appear));
        int accent = state == DONE ? Ui.GOLD
                : state == ACTIVE ? Ui.shade(Fx.BLOOD_BRIGHT, 0.2 * Fx.pulse(1.2))
                : Ui.TRACK;
        g.fill(x, y + 3, x + 2, y + rh - 3, Ui.alpha(accent, appear));
        if (state == ACTIVE) { // un liseré qui bat autour de l'expérience en cours
            Fx.border(g, x, y, x + listW, y + rh, 1, Ui.alpha(Fx.BLOOD_BRIGHT, (0.20 + 0.25 * Fx.pulse(1.2)) * appear));
        }
        if (selected) Fx.border(g, x, y, x + listW, y + rh, 1, Ui.alpha(Ui.TEXT, 0.55 * appear));

        // l'icône (ou un « ? » tant que le dossier est scellé)
        Ui.round(g, x + 4, y + 2, 16, 16, 3, Ui.alpha(Ui.TRACK, appear));
        if (sealed) {
            g.drawCenteredString(f, "?", x + 12, y + 6, Ui.MUTED);
        } else {
            Icons.itemDim(g, QuestCatalog.stackOf(QuestCatalog.expIcon(e.key())), x + 4, y + 2, 1.0F,
                    state == SKIPPED ? 0.6 : state == DONE || state == ACTIVE ? 0.0 : 0.3);
        }

        int tx = x + 25;
        int tw = Math.max(20, listW - 25 - 14);
        String name = sealed ? Tr.get("teamrewind.exp.sealed") : Tr.get("teamrewind.exp." + e.key());
        boolean dim = state == TODO || state == SKIPPED;
        g.drawString(f, fit(f, name, tw), tx, y + 3, Ui.alpha(dim && !selected ? Ui.MUTED : Ui.TEXT, appear), false);
        String sub;
        int subColor;
        switch (state) {
            case ACTIVE -> {
                sub = progressText(e);
                subColor = Fx.BLOOD_BRIGHT;
            }
            case DONE -> {
                sub = e.by().isEmpty() ? Tr.get("teamrewind.quest.tab.st.done") : e.by();
                subColor = Ui.GOLD;
            }
            case SKIPPED -> {
                sub = Tr.get("teamrewind.quest.tab.st.skipped");
                subColor = Ui.MUTED;
            }
            default -> {
                sub = Tr.get("teamrewind.quest.tab.st.sealed");
                subColor = Ui.MUTED;
            }
        }
        g.drawString(f, fit(f, sub, tw), tx, y + 11, Ui.alpha(subColor, appear), false);

        int mark = x + listW - 11;
        switch (state) {
            case DONE -> check(g, mark, y + 7, Ui.GOLD);
            case ACTIVE -> g.fill(mark + 1, y + 7, mark + 6, y + 12, Ui.shade(Fx.BLOOD_BRIGHT, 0.25 * Fx.pulse(1.0)));
            case SKIPPED -> g.fill(mark, y + 9, mark + 7, y + 10, Ui.MUTED);
            default -> { }
        }
    }

    /** « 3 / 10 » pour un compteur, « 2 / 5 » pour une liste (lignes cochées), « En cours » sinon. */
    private static String progressText(Packets.ExperimentsMsg.Entry e) {
        if (e.mask() >= 0) return Integer.bitCount(e.mask()) + " / " + e.target();
        if (e.target() > 1) return e.progress() + " / " + e.target() + (QuestCatalog.timed(e.key()) ? " s" : "");
        return Tr.get("teamrewind.quest.tab.st.active");
    }

    /** Une coche dessinée à la main (7 x 5 pixels, trait de 2 pixels de haut). */
    private static void check(GuiGraphics g, int x, int y, int color) {
        int[][] px = {{0, 2}, {1, 3}, {2, 4}, {3, 3}, {4, 2}, {5, 1}, {6, 0}};
        for (int[] p : px) g.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 2, color);
    }

    // ------------------------------------------------------------------ la surveillance du Directeur

    private static String watchStatus(List<Packets.ExperimentsMsg.Entry> exps) {
        if (ClientStats.activeExperiment() != null) return Tr.get("teamrewind.quest.tab.watch.busy");
        boolean sealedLeft = false;
        for (Packets.ExperimentsMsg.Entry e : exps) {
            if (e.key().isEmpty()) sealedLeft = true;
        }
        if (!sealedLeft) return Tr.get("teamrewind.quest.tab.watch.closed");
        int next = ClientStats.nextInSeconds();
        if (next > 0) return Tr.get("teamrewind.quest.tab.watch.wait", mmss(next));
        return Tr.get("teamrewind.quest.tab.watch.eyes");
    }

    /** Hauteur fixe : titre, trois jauges et une ligne d'état (le détail est dans l'infobulle). */
    private static int watchHeight() {
        return 16 + QuestCatalog.NEEDS * 12 + 3 + LINE + 4;
    }

    /**
     * Les trois jauges de besoin : tant qu'une jauge est pleine, le Directeur est prêt à intervenir (il propose alors
     * une expérience qui répond à ce besoin, si le répit est écoulé).
     */
    private void drawWatch(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean clipped,
                           List<Packets.ExperimentsMsg.Entry> exps) {
        int h = watchHeight();
        boolean visible = !clipped || (y + h > rowsY && y < rowsY + rowsH);
        if (visible && Ui.in(mx, my, x, y, w, h) && (!clipped || Ui.in(mx, my, listX, rowsY, listW, rowsH))) {
            this.hover = "watch";
            this.tip = List.of(
                    Tr.t("teamrewind.quest.tab.watch.title").withStyle(ChatFormatting.BOLD),
                    Component.literal(watchStatus(exps)).withStyle(ChatFormatting.WHITE),
                    Tr.t("teamrewind.quest.tab.watch.tip.1").withStyle(ChatFormatting.GRAY),
                    Tr.t("teamrewind.quest.tab.watch.tip.2").withStyle(ChatFormatting.GRAY));
        }
        Packets.ExperimentsMsg.Watch wt = ClientStats.watch;
        boolean busy = ClientStats.activeExperiment() != null;
        double flick = Fx.flicker(3, 1.1);

        Ui.round(g, x, y, w, h, 5, Ui.PANEL);
        g.fill(x, y + 5, x + 2, y + h - 5, Ui.alpha(Fx.BLOOD, 0.9));
        Icons.item(g, EYE, x + 5, y + 3, 0.6F);
        g.drawString(f, fit(f, Tr.get("teamrewind.quest.tab.watch.title"), w - 24), x + 17, y + 4,
                Ui.alpha(Fx.BLOOD_BRIGHT, 0.55 + 0.45 * flick), false);

        int labelW = 0;
        for (int i = 0; i < QuestCatalog.NEEDS; i++) labelW = Math.max(labelW, f.width(needName(i)));
        labelW = Math.min(labelW, Math.max(24, w / 3));
        int gx = x + 20 + labelW + 4;
        int gw = Math.max(16, x + w - 7 - gx);
        int[] values = {wt.food(), wt.heal(), wt.light()};
        for (int i = 0; i < QuestCatalog.NEEDS; i++) {
            int ry = y + 16 + i * 12;
            Icons.item(g, QuestCatalog.needIcon(i), x + 5, ry - 1, 0.65F);
            g.drawString(f, fit(f, needName(i), labelW), x + 18, ry + 1, busy ? Ui.MUTED : Ui.TEXT, false);
            float frac = Mth.clamp(values[i] / 15.0F, 0.0F, 1.0F);
            boolean full = values[i] >= 15 && !busy;
            Ui.round(g, gx, ry + 1, gw, 6, 3, Ui.TRACK);
            if (frac > 0.0F) {
                int fw = Math.max(3, Math.round(gw * frac));
                int col = busy ? Ui.MUTED : full ? Ui.shade(Fx.BLOOD_BRIGHT, 0.2 * Fx.pulse(0.9)) : Ui.AMBER;
                Ui.round(g, gx, ry + 1, fw, 6, 3, col);
            }
        }

        int ty = y + 16 + QuestCatalog.NEEDS * 12 + 3;
        g.drawString(f, fit(f, watchStatus(exps), w - 12), x + 6, ty, Ui.MUTED, false);
    }

    private static String needName(int need) {
        return Tr.get("teamrewind.quest.tab.need." + (need == QuestCatalog.NEED_FOOD ? "food" : need == QuestCatalog.NEED_HEAL ? "heal" : "light"));
    }

    private static String needWhen(int need) {
        return Tr.get("teamrewind.quest.tab.when." + (need == QuestCatalog.NEED_FOOD ? "food" : need == QuestCatalog.NEED_HEAL ? "heal" : "light"));
    }

    private static String mmss(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    // ------------------------------------------------------------------ le dossier

    /** Ce que le dossier affiche, quel que soit son type. */
    private static final class Dossier {
        ItemStack icon = ItemStack.EMPTY;
        String title = "";
        String tag = "";
        int tagColor = Ui.MUTED;
        /** Texte du tampon (vide = pas de tampon) et sa couleur. */
        String stamp = "";
        int stampColor = Ui.GOLD;
        String meta = "";
        String lore = "";
        String goal = "";
        String[] items = new String[0];
        Item[] itemIcons = new Item[0];
        int mask = -1;
        int progress;
        int target;
        boolean timed;
        boolean active;
        boolean sealed;
        List<ItemStack> prizes = List.of();
        String prizeHint = "";
    }

    private Dossier dossier(RunRecord r, List<Packets.ExperimentsMsg.Entry> exps, int id) {
        Dossier d = new Dossier();
        if (id < EXP_BASE) {
            Quest q = Quest.VALUES[id];
            boolean done = Quest.done(r, q);
            boolean current = q == Quest.next(r);
            d.icon = QuestCatalog.actIcon(q);
            d.title = q.roman() + " — " + Tr.get(q.nameKey());
            d.tag = Tr.get(done ? "teamrewind.quest.tab.st.act_done" : current ? "teamrewind.quest.tab.st.active" : "teamrewind.quest.tab.st.todo");
            d.tagColor = done ? Ui.GOLD : current ? Fx.BLOOD_BRIGHT : Ui.MUTED;
            d.active = current;
            if (done) {
                d.stamp = Tr.get("teamrewind.quest.tab.st.act_done");
                int ticks = Quest.ticksOf(r, q);
                d.meta = Tr.get("teamrewind.quest.row.done", nameOf(r, r.questBy[q.ordinal()])) + " · " + Scoring.time(ticks)
                        + (ticks <= q.parMinutes * 1200 ? "  " + Tr.get("teamrewind.quest.row.onpace") : "");
            } else {
                d.meta = Tr.get("teamrewind.quest.tab.meta.act", q.weight, q.parMinutes);
            }
            d.lore = lookup("teamrewind.lore." + q.key);
            d.goal = Tr.get(q.hintKey());
            d.prizes = QuestCatalog.actPrize(q);
            d.prizeHint = Tr.get(d.prizes.isEmpty() ? "teamrewind.quest.tab.reward.none" : "teamrewind.quest.tab.reward.act");
            return d;
        }

        Packets.ExperimentsMsg.Entry e = exps.get(id - EXP_BASE);
        int number = id - EXP_BASE + 1;
        if (e.key().isEmpty()) { // dossier scellé
            d.sealed = true;
            d.title = Tr.get("teamrewind.exp.sealed") + " — " + Tr.get("teamrewind.quest.tab.meta.exp", number);
            d.tag = Tr.get("teamrewind.quest.tab.st.sealed");
            d.lore = Tr.get("teamrewind.quest.tab.lore.sealed");
            return d;
        }
        d.icon = QuestCatalog.stackOf(QuestCatalog.expIcon(e.key()));
        d.title = Tr.get("teamrewind.exp." + e.key());
        d.meta = Tr.get("teamrewind.quest.tab.meta.exp", number);
        if (e.need() >= 0) d.meta += " · " + needWhen(e.need());
        if (e.tier() > 0) d.meta += " · " + Tr.get("teamrewind.quest.tab.tier", e.tier());
        switch (e.state()) {
            case ACTIVE -> {
                d.tag = Tr.get("teamrewind.quest.tab.st.active");
                d.tagColor = Fx.BLOOD_BRIGHT;
                d.active = true;
            }
            case DONE -> {
                d.tag = Tr.get("teamrewind.quest.tab.st.done");
                d.tagColor = Ui.GOLD;
                d.stamp = Tr.get("teamrewind.quest.tab.st.done");
                if (!e.by().isEmpty()) d.meta += " · " + Tr.get("teamrewind.quest.tab.by", e.by());
            }
            default -> {
                d.tag = Tr.get("teamrewind.quest.tab.st.skipped");
                d.tagColor = Ui.MUTED;
                d.stamp = Tr.get("teamrewind.quest.tab.st.skipped");
                d.stampColor = Fx.BLOOD_BRIGHT;
            }
        }
        d.lore = lookup("teamrewind.lore.exp." + e.key());
        d.goal = Tr.get("teamrewind.exp." + e.key() + ".goal");
        d.prizes = QuestCatalog.expPrize(e.key());
        d.prizeHint = Tr.get("teamrewind.quest.tab.reward.exp");
        d.progress = e.progress();
        d.target = e.target();
        d.mask = e.mask();
        d.timed = QuestCatalog.timed(e.key());
        if (e.mask() >= 0) {
            d.itemIcons = QuestCatalog.expReqs(e.key());
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < 16 && Tr.has("teamrewind.exp." + e.key() + ".req." + i); i++) {
                labels.add(Tr.get("teamrewind.exp." + e.key() + ".req." + i));
            }
            d.items = labels.toArray(new String[0]);
        }
        return d;
    }

    private static String lookup(String key) {
        return Tr.has(key) ? Tr.get(key) : "";
    }

    private static List<Component> tipOf(Dossier d) {
        List<Component> out = new ArrayList<>();
        out.add(Component.literal(d.title).withStyle(ChatFormatting.BOLD));
        if (!d.tag.isEmpty()) {
            int rgb = d.tagColor & 0xFFFFFF;
            out.add(Component.literal(d.tag).withStyle(s -> s.withColor(rgb)));
        }
        if (!d.meta.isEmpty()) out.add(Component.literal(d.meta).withStyle(ChatFormatting.GRAY));
        return out;
    }

    private void drawDetail(GuiGraphics g, Font f, RunRecord r, List<Packets.ExperimentsMsg.Entry> exps, int shown, int mx, int my) {
        Ui.round(g, detailX, detailY, detailW, detailH, 6, Ui.PANEL);
        Dossier d = dossier(r, exps, shown);
        detailScroll = Mth.clamp(detailScroll, 0, Math.max(0, detailContentH - detailH));

        int pad = 9;
        int cx = detailX + pad;
        int cw = detailW - pad * 2 - 3;
        g.enableScissor(detailX, detailY, detailX + detailW, detailY + detailH);
        int cy = detailY + 7 - detailScroll;

        // ---- icône, titre, tampon ou étiquette, infos
        int iconBox = 22;
        Ui.round(g, cx, cy - 1, iconBox, iconBox, 4, d.active ? Ui.alpha(Fx.BLOOD, 0.45) : Ui.TRACK);
        if (d.sealed) {
            g.drawCenteredString(f, "?", cx + iconBox / 2, cy + 6, Ui.MUTED);
        } else {
            Icons.item(g, d.icon, cx + 3, cy + 2, 1.0F);
        }

        boolean useStamp = !d.stamp.isEmpty() && cw >= 200;
        int rightW = 0;
        if (useStamp) {
            rightW = f.width(d.stamp) + 10 + 6;
        } else if (!d.tag.isEmpty()) {
            rightW = f.width(d.tag) + 10 + 4;
        }
        int titleX = cx + iconBox + 6;
        int titleW = Math.max(30, cw - iconBox - 6 - rightW);
        List<String> titleLines = wrap(f, d.title, titleW);
        int titleY = cy + 1;
        for (int i = 0; i < Math.min(2, titleLines.size()); i++) {
            String line = titleLines.get(i);
            if (i == 1 && titleLines.size() > 2) line = fit(f, line + " " + titleLines.get(2), titleW);
            g.drawString(f, line, titleX, titleY, Ui.TEXT, false);
            titleY += LINE + 1;
        }
        int metaY = titleY + 1;
        if (!d.meta.isEmpty()) {
            List<String> metaLines = wrap(f, d.meta, cw - iconBox - 6 - (useStamp ? rightW : 0));
            for (int i = 0; i < Math.min(3, metaLines.size()); i++) {
                g.drawString(f, metaLines.get(i), titleX, metaY, Ui.MUTED, false);
                metaY += LINE;
            }
        }
        if (useStamp) {
            String key = shown + ":" + d.stamp;
            if (!key.equals(stampKey)) {
                stampKey = key;
                stampAt = System.nanoTime();
            }
            double t = Mth.clamp((System.nanoTime() - stampAt) / 240_000_000.0, 0.0, 1.0);
            float scale = 1.0F + (float) (1.1 * (1.0 - t) * (1.0 - t));
            float alpha = (float) (0.35 + 0.6 * t);
            int sx = cx + cw - (f.width(d.stamp) + 10) / 2 - 3;
            Fx.stamp(g, f, d.stamp, sx, cy + 10, scale, -9.0F, d.stampColor, alpha);
        } else if (!d.tag.isEmpty()) {
            int tagW = f.width(d.tag) + 10;
            int tx = cx + cw - tagW;
            Ui.round(g, tx, cy - 3, tagW, 13, 4, Ui.alpha(d.tagColor, 0.22));
            if (d.active) g.fill(tx + 3, cy + 1, tx + 5, cy + 3, Ui.shade(Fx.BLOOD_BRIGHT, 0.3 * Fx.pulse(1.0)));
            g.drawString(f, d.tag, tx + 5, cy, d.tagColor, false);
        }
        cy = Math.max(cy + iconBox + 2, metaY) + 2;
        g.fill(cx, cy, cx + cw, cy + 1, Ui.alpha(Fx.BLOOD_DARK, 0.9));
        cy += 7;

        // ---- le Directeur explique
        cy = director(g, f, d.lore, "q" + shown, cx, cy, cw);
        cy += 6;

        // ---- objectif
        if (!d.goal.isEmpty()) {
            cy = heading(g, f, "teamrewind.quest.tab.goal", cx, cy, cw);
            for (String line : wrap(f, d.goal, cw)) {
                g.drawString(f, line, cx, cy, Ui.TEXT, false);
                cy += LINE;
            }
            cy += 4;
        }

        // ---- avancée : liste à cocher (avec les objets) ou jauge
        if (d.mask >= 0 && d.items.length > 0) {
            int firstMissing = -1;
            for (int i = 0; i < d.items.length; i++) {
                if ((d.mask & (1 << i)) == 0) {
                    firstMissing = i;
                    break;
                }
            }
            for (int i = 0; i < d.items.length; i++) {
                boolean ok = (d.mask & (1 << i)) != 0;
                int rowH = 19;
                boolean nextOne = d.active && i == firstMissing;
                Ui.round(g, cx, cy, cw, rowH - 2, 4, ok ? Ui.alpha(Ui.GREEN, 0.14) : Ui.PANEL_HI);
                if (nextOne) Fx.border(g, cx, cy, cx + cw, cy + rowH - 2, 1, Ui.alpha(Ui.AMBER, 0.35 + 0.4 * Fx.pulse(1.1)));
                Fx.border(g, cx + 4, cy + 4, cx + 13, cy + 13, 1, ok ? Ui.GREEN : Ui.MUTED);
                if (ok) check(g, cx + 5, cy + 5, Ui.GREEN);
                if (i < d.itemIcons.length) {
                    Icons.itemDim(g, QuestCatalog.stackOf(d.itemIcons[i]), cx + 18, cy, 1.0F, ok ? 0.0 : 0.15);
                }
                g.drawString(f, fit(f, d.items[i], cw - 42), cx + 38, cy + 5, ok ? Ui.GREEN : Ui.TEXT, false);
                cy += rowH;
            }
            cy += 3;
        } else if (d.target > 1) {
            String count = d.progress + " / " + d.target + (d.timed ? " s" : "");
            Fx.bloodBar(g, cx, cy + 1, cw - f.width(count) - 8, 7, Mth.clamp(d.progress / (float) d.target, 0.0F, 1.0F),
                    d.progress >= d.target ? Ui.GOLD : Fx.BLOOD);
            g.drawString(f, count, cx + cw - f.width(count), cy, Ui.TEXT, false);
            cy += 15;
        }

        // ---- récompense : les objets eux-mêmes
        if (!d.sealed && (!d.prizes.isEmpty() || !d.prizeHint.isEmpty())) {
            cy = heading(g, f, "teamrewind.quest.tab.reward", cx, cy, cw);
            int sx = cx;
            for (ItemStack prize : d.prizes) {
                boolean over = Ui.in(mx, my, sx, cy, 22, 22) && Ui.in(mx, my, detailX, detailY, detailW, detailH);
                Ui.round(g, sx, cy, 22, 22, 4, over ? Ui.PANEL_HOVER : Ui.TRACK);
                Fx.border(g, sx, cy, sx + 22, cy + 22, 1, Ui.alpha(Ui.GOLD, over ? 0.9 : 0.4));
                Icons.item(g, prize, sx + 3, cy + 3, 1.0F);
                Icons.decorations(g, f, prize, sx + 3, cy + 3);
                if (over) {
                    this.hover = "prize" + sx;
                    this.tip = List.of(prize.getHoverName().copy().withStyle(ChatFormatting.GOLD),
                            Component.literal("x" + prize.getCount()).withStyle(ChatFormatting.GRAY));
                }
                sx += 26;
            }
            int hintW = Math.max(40, cx + cw - sx - 2);
            List<String> hint = wrap(f, d.prizeHint, hintW);
            int hy = cy + (hint.size() > 1 ? 1 : 7);
            for (int i = 0; i < Math.min(2, hint.size()); i++) {
                g.drawString(f, hint.get(i), sx, hy + i * LINE, Ui.MUTED, false);
            }
            cy += 26;
        }
        g.disableScissor();
        detailContentH = cy + detailScroll - detailY + 6;
        if (detailContentH > detailH) scrollbar(g, detailX + detailW - 4, detailY + 3, detailH - 6, detailScroll, detailContentH);
    }

    private static int heading(GuiGraphics g, Font f, String key, int x, int y, int w) {
        String label = Tr.get(key);
        g.drawString(f, label, x, y, Fx.BLOOD_BRIGHT, false);
        int lw = f.width(label);
        g.fill(x + lw + 6, y + 4, x + w, y + 5, Ui.alpha(Fx.BLOOD_DARK, 0.7));
        return y + LINE + 2;
    }

    /** Le portrait du Directeur dans son moniteur et son texte, qui s'écrit lettre par lettre. Rend le y suivant. */
    private int director(GuiGraphics g, Font f, String text, String key, int x, int y, int w) {
        int monW = DirectorArt.W + 4;
        int monH = DirectorArt.H + 4;
        int textX = x + monW + 8;
        int textW = Math.max(40, w - monW - 8);

        List<String> lines = wrap(f, text.isEmpty() ? Tr.get("teamrewind.quest.tab.lore.none") : text, textW);
        int total = Math.max(0, lines.size() - 1);
        for (String s : lines) total += s.length();

        long now = System.nanoTime();
        if (!key.equals(typedKey)) {
            typedKey = key;
            selectedAt = now;
            typedAt = now + 260_000_000L;
            lastBlip = 0;
        }
        long elapsed = Math.max(0L, (now - typedAt) / 1_000_000L);
        int chars = (int) Math.min(total, elapsed * 80L / 1000L);
        typing = chars < total;
        if (typing && chars - lastBlip >= 4) {
            lastBlip = chars;
            UiSound.voice(ModSounds.DIRECTOR_BLIP, 0.3F, 0.88F + (float) Math.random() * 0.25F);
        }

        // moniteur
        g.fill(x, y, x + monW, y + monH, 0xFF050407);
        g.fillGradient(x + 1, y + 1, x + monW - 1, y + monH - 1, 0xFF2A0A10, 0xFF050407);
        int px = x + 2;
        int py = y + 2;
        Fx.paint(g, DirectorArt.BASE, px, py, 1, PAL, null, 1.0);
        int bucket = (int) (Fx.now() * 1.2);
        float r1 = Fx.rnd(bucket * 7 + 1);
        int gx = r1 < 0.33F ? -1 : r1 > 0.66F ? 1 : 0;
        for (int[] c : PUPIL_LEFT) pupil(g, px, py, c[0] + gx, c[1]);
        for (int[] c : PUPIL_RIGHT) pupil(g, px, py, c[0] + gx, c[1]);
        int mouth = typing ? 1 + ((chars / 2) & 1) : 0;
        Fx.paint(g, DirectorArt.MOUTH[Math.min(mouth, DirectorArt.MOUTH.length - 1)], px, py, 1, PAL, null, 1.0);
        for (int yy = y + 1; yy < y + monH - 1; yy += 2) g.fill(x + 1, yy, x + monW - 1, yy + 1, 0x30000000);
        if (!Fx.calm() && now - selectedAt < 280_000_000L) { // parasites quand on change de dossier
            int seed = (int) (now / 40_000_000L);
            for (int k = 0; k < 9; k++) {
                int sy = y + 1 + (int) (Fx.rnd(seed * 13 + k) * (monH - 3));
                int sx = x + 1 + (int) (Fx.rnd(seed * 29 + k) * (monW - 10));
                g.fill(sx, sy, sx + 4 + (k % 4) * 2, sy + 1, 0x70E9E0CC);
            }
        }
        Fx.border(g, x, y, x + monW, y + monH, 1, 0xFF3A3A30);
        if (typing || Fx.calm() || (now / 600_000_000L) % 2 == 0) { // le voyant REC
            g.fill(x + 3, y + 3, x + 5, y + 5, Ui.alpha(Fx.BLOOD_BRIGHT, 0.9));
        }

        // texte
        g.drawString(f, Tr.get("teamrewind.quest.tab.director"), textX, y, Fx.BLOOD_BRIGHT, false);
        int ty = y + LINE + 1;
        int remaining = chars;
        int cursorX = textX;
        int cursorY = ty;
        for (String line : lines) {
            if (remaining > 0) {
                String part = line.substring(0, Math.min(remaining, line.length()));
                g.drawString(f, part, textX, ty, Ui.TEXT, false);
                cursorX = textX + f.width(part);
                cursorY = ty;
            }
            remaining -= line.length() + 1;
            ty += LINE;
        }
        if (typing && (now / 350_000_000L) % 2 == 0) g.fill(cursorX + 1, cursorY, cursorX + 4, cursorY + 8, Ui.alpha(Fx.BLOOD_BRIGHT, 0.85));
        return Math.max(y + monH, ty);
    }

    private static void pupil(GuiGraphics g, int px, int py, int x, int y) {
        if (x < 0 || y < 0 || y >= DirectorArt.H || x >= DirectorArt.W) return;
        if (DirectorArt.BASE[y].charAt(x) != 'W') return;
        g.fill(px + x, py + y, px + x + 1, py + y + 1, 0xFFFF3A3A);
    }

    // ------------------------------------------------------------------ outils

    private static List<String> wrap(Font f, String text, int width) {
        List<String> out = new ArrayList<>();
        for (FormattedText line : f.getSplitter().splitLines(text, Math.max(30, width), Style.EMPTY)) {
            out.add(line.getString());
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    /** Coupe le texte à la largeur donnée en ajoutant « ... » s'il a fallu le raccourcir. */
    private static String fit(Font f, String text, int width) {
        if (f.width(text) <= width) return text;
        String dots = "...";
        return f.plainSubstrByWidth(text, Math.max(0, width - f.width(dots))) + dots;
    }

    private static void scrollbar(GuiGraphics g, int x, int y, int h, int scroll, int content) {
        g.fill(x, y, x + 2, y + h, Ui.alpha(Ui.TRACK, 0.7));
        int thumb = Math.max(10, (int) ((long) h * h / Math.max(h, content)));
        int range = Math.max(1, content - h);
        int ty = y + (int) ((long) (h - thumb) * Mth.clamp(scroll, 0, range) / range);
        g.fill(x, ty, x + 2, ty + thumb, Ui.alpha(Fx.BLOOD_BRIGHT, 0.8));
    }

    private static String nameOf(RunRecord r, String id) {
        if (id == null || id.isEmpty()) return "?";
        for (PlayerStats p : r.players) {
            if (p.id.equals(id)) return p.name;
        }
        return "?";
    }

    // ================================================================== entrées

    private void select(int id) {
        if (sel != id) {
            sel = id;
            detailScroll = 0;
        }
    }

    @Override
    boolean click(double mx, double my) {
        for (int[] h : hits) {
            if (Ui.in(mx, my, h[0], h[1], h[2], h[3])) {
                // une ligne cachée derrière la surveillance ou hors de la zone ne répond pas
                if (h[4] >= EXP_BASE && !Ui.in(mx, my, listX, rowsY, listW, rowsH)) continue;
                select(h[4]);
                reveal = false;
                return true;
            }
        }
        if (Ui.in(mx, my, detailX, detailY, detailW, detailH) && typing) {
            typedAt = System.nanoTime() - 60_000_000_000L; // un clic coupe la parole du Directeur
            return true;
        }
        return false;
    }

    @Override
    boolean scroll(double mx, double my, double delta) {
        int step = (int) (delta * 18);
        if (Ui.in(mx, my, detailX, detailY, detailW, detailH)) {
            detailScroll = Math.max(0, detailScroll - step);
            return true;
        }
        if (listW > 0 && Ui.in(mx, my, listX, listY, listW, listH)) {
            listScroll = Math.max(0, listScroll - step);
            return true;
        }
        return false;
    }

    @Override
    boolean key(int keyCode) {
        int count = ClientStats.experiments.size();
        if (ClientStats.current == null) count = 0;
        int total = Quest.VALUES.length + count;
        int pos = shownNow >= EXP_BASE ? Quest.VALUES.length + (shownNow - EXP_BASE) : shownNow;
        int target;
        switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> target = pos - 1;
            case GLFW.GLFW_KEY_DOWN -> target = pos + 1;
            case GLFW.GLFW_KEY_HOME -> target = 0;
            case GLFW.GLFW_KEY_END -> target = total - 1;
            case GLFW.GLFW_KEY_PAGE_UP -> {
                detailScroll = Math.max(0, detailScroll - Math.max(20, detailH - 24));
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_DOWN -> {
                detailScroll += Math.max(20, detailH - 24);
                return true;
            }
            default -> {
                return false;
            }
        }
        target = Mth.clamp(target, 0, total - 1);
        if (target != pos) {
            select(target < Quest.VALUES.length ? target : EXP_BASE + (target - Quest.VALUES.length));
            reveal = true;
            UiSound.tick();
        }
        return true;
    }
}
