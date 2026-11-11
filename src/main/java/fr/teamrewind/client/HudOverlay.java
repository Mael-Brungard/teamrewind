package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * Affichages hors des écrans : suivi de la run en haut à gauche pendant la partie
 * (temps, PV perdus, note de chacun, bulles de dégâts) et attente des joueurs dans le nouveau monde.
 * Le replay, le vote et le compte à rebours sont dans {@link ReplayScreen}.
 */
public final class HudOverlay {
    private HudOverlay() {}

    private static final int WIDTH = 124;
    private static final long POPUP_NANOS = 1_800_000_000L;
    private static final ItemStack DRAGON_HEAD = new ItemStack(Items.DRAGON_HEAD);

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.hideGui) {
            HorrorFx.render(g, mc.font, w, h);
            QuestBanner.render(g, mc.font, w, h);
            ExpToast.render(g, mc.font, w, h);
            if (!(mc.screen instanceof PhoneScreen)) PhoneHud.render(g, mc.font, w, h);
            PhoneCamera.render(g, mc.font, w, h);
            if (ClientState.phase == RewindPhase.PLAYING) CompassHud.render(g, partialTick, w, h);
        }
        if (ClientState.phase == RewindPhase.WAITING) {
            renderWaiting(g, mc.font, w, h);
        } else if (ClientState.phase == RewindPhase.PLAYING) {
            renderRun(g, mc, mc.font);
        }
        // Le Directeur : les ecrans de replay et de statistiques le dessinent eux-memes, par-dessus leur fond.
        if (!mc.options.hideGui && !mc.options.renderDebug
                && !(mc.screen instanceof ReplayScreen) && !(mc.screen instanceof StatsScreen)) {
            // petite bulle en haut a droite, sous les icones d'effets de potion s'il y en a
            int top = mc.player != null && !mc.player.getActiveEffects().isEmpty() ? 56 : 8;
            DirectorPopup.render(g, mc.font, w, h, 8, top, w - 6, h - 64, true, true);
        }
    }

    // ------------------------------------------------------------------ suivi de run

    private static void renderRun(GuiGraphics g, Minecraft mc, Font font) {
        RunRecord r = ClientStats.current;
        if (r == null || !Config.SHOW_HUD.get() || mc.options.hideGui || mc.options.renderDebug) return;
        if (!"full".equalsIgnoreCase(Config.HUD_STYLE.get())) {
            renderMinimal(g, font, r);
            return;
        }

        List<PlayerStats> ranking = ClientStats.ranking();
        int rows = Math.min(ranking.size(), 8);
        int x = 6;
        int y = 6;
        int height = 24 + rows * 11 + 3;

        Ui.round(g, x, y, WIDTH, height, 5, Ui.PANEL);
        g.fill(x, y + 5, x + 2, y + height - 5, Fx.BLOOD);
        Fx.drips(g, x + 4, y + 1, WIDTH - 8, 11, Ui.alpha(Fx.BLOOD, 0.85), 9);

        // Ligne 1 : crane + numéro de run + temps
        Fx.pixels(g, Fx.SKULL, x + 8, y + 4, 1, 0xFFD8CFC0, 0xFF1A0E10, 0);
        g.drawString(font, Tr.t("teamrewind.stats.run", r.number).withStyle(ChatFormatting.BOLD),
                x + 22, y + 5, Ui.TEXT, false);
        String time = Scoring.time((int) ClientStats.liveTicks());
        g.drawString(font, time, x + WIDTH - 6 - font.width(time), y + 5, Ui.MUTED, false);

        // Ligne 2 : PV perdus + barre de vie restante de l'équipe
        Ui.heart(g, x + 8, y + 15, 2);
        String lostText = Scoring.lost(r.totalTaken());
        g.drawString(font, lostText, x + 20, y + 16, r.totalTaken() < 0.05F ? Ui.MUTED : Fx.BLOOD_BRIGHT, false);
        int barX = x + 24 + font.width(lostText) + 4;
        int barW = x + WIDTH - 8 - barX;
        if (r.hpMax > 0.0F && barW >= 16) {
            float frac = Math.max(0.0F, Math.min(1.0F, r.hp / r.hpMax));
            int color = frac < 0.3F ? Ui.shade(Fx.BLOOD_BRIGHT, 0.25 * Fx.pulse(0.8)) : Fx.BLOOD;
            Fx.bloodBar(g, barX, y + 17, barW, 5, frac, color);
        }

        // Une ligne par joueur : tête, nom, PV perdus, note. Le nom prend la place que laissent les chiffres.
        for (int i = 0; i < rows; i++) {
            PlayerStats p = ranking.get(i);
            int ry = y + 27 + i * 11;
            Ui.face(g, p.id, x + 8, ry, 8);
            int tint = CompassHud.colorOf(p.id);
            if (tint != 0) CompassHud.dot(g, x + 4, ry + 3, 2, tint, 1.0); // la couleur du joueur sur la boussole
            String lost = Scoring.amount(p.taken);
            int lostX = x + WIDTH - 22 - font.width(lost);
            g.drawString(font, font.plainSubstrByWidth(p.name, Math.max(16, lostX - (x + 19) - 4)), x + 19, ry, Ui.TEXT, false);
            g.drawString(font, lost, lostX, ry, Ui.MUTED, false);
            String grade = Scoring.liveGrade(r, p.score);
            g.drawString(font, grade, x + WIDTH - 12, ry, Scoring.color(grade), false);
        }

        int questH = renderQuest(g, font, x, y + height + 4, r);
        if (Config.SHOW_QUEST.get()) ExpTracker.render(g, font, x, y + height + 4 + (questH > 0 ? questH + 4 : 0));
        renderPopups(g, font, x + WIDTH + 6, y);
    }

    /**
     * Le suivi de run par defaut : discret. Une ligne (temps, PV perdus, note) et, dessous, l'acte de la quete en cours.
     * Texte reduit, fond leger, aucune decoration. Le detail par joueur est dans les statistiques (touche H) ;
     * l'ancien panneau complet reste disponible avec {@code hudStyle = "full"}.
     */
    private static void renderMinimal(GuiGraphics g, Font font, RunRecord r) {
        final float s = 0.75F;
        final int x = 4;
        final int y = 4;

        String time = Scoring.time((int) ClientStats.liveTicks());
        String lost = Scoring.lost(r.totalTaken());
        String grade = Scoring.liveGrade(r, r.score);
        boolean hurt = r.totalTaken() >= 0.05F;

        // ligne 1, en unites "virtuelles" (avant reduction) : temps · coeur + PV perdus · note
        int tW = font.width(time);
        int lW = font.width(lost);
        int gW = font.width(grade);
        int line1 = tW + 8 + 9 + 2 + lW + 8 + gW;

        // ligne 2 : l'acte en cours (si la quete est suivie)
        String quest = null;
        String count = "";
        if (Config.SHOW_QUEST.get() && Quest.tracked(r)) {
            Quest next = Quest.next(r);
            quest = next == null
                    ? Tr.t("teamrewind.quest.hud.complete").getString()
                    : next.roman() + " · " + Tr.t(next.nameKey()).getString();
            count = Quest.doneCount(r) + "/" + Quest.VALUES.length;
            quest = font.plainSubstrByWidth(quest, 120);
        }
        int line2 = quest == null ? 0 : font.width(quest) + 8 + font.width(count);
        int boxW = Math.max(line1, line2) + 10;
        int boxH = quest == null ? 13 : 24;

        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.scale(s, s, 1.0F);
        Ui.round(g, 0, 0, boxW, boxH, 3, 0x66000000);
        int cx = 5;
        g.drawString(font, time, cx, 3, 0xFFD8CFC0, false);
        cx += tW + 8;
        Ui.heart(g, cx, 2, 2);
        cx += 11;
        g.drawString(font, lost, cx, 3, hurt ? Fx.BLOOD_BRIGHT : Ui.MUTED, false);
        cx += lW + 8;
        g.drawString(font, grade, cx, 3, Scoring.color(grade), false);
        if (quest != null) {
            g.drawString(font, quest, 5, 14, Ui.MUTED, false);
            g.drawString(font, count, boxW - 5 - font.width(count), 14, 0xFFB8963A, false);
        }
        pose.popPose();

        if (Config.SHOW_QUEST.get()) {
            int trackerY = y + (int) (boxH * s) + 3;
            pose.pushPose();
            pose.translate(x, trackerY, 0.0F);
            pose.scale(s, s, 1.0F);
            ExpTracker.render(g, font, 0, 0);
            pose.popPose();
        }
        renderPopups(g, font, x + (int) (boxW * s) + 6, y);
    }

    /**
     * L'objectif en cours (la quete du Dragon) : l'acte a accomplir, comment, et les neuf actes en pastilles.
     * C'est ce que le Directeur appelle « le seul but » : la note de la run en depend.
     */
    private static int renderQuest(GuiGraphics g, Font font, int x, int y, RunRecord r) {
        if (!Config.SHOW_QUEST.get() || !Quest.tracked(r)) return 0;
        Quest next = Quest.next(r);
        int done = Quest.doneCount(r);
        List<FormattedCharSequence> hint = next == null
                ? List.of() : font.split(Tr.t(next.hintKey()), WIDTH - 12);
        int lines = Math.min(2, hint.size());
        int height = 38 + lines * 10;

        Ui.round(g, x, y, WIDTH, height, 5, Ui.PANEL);
        g.fill(x, y + 5, x + 2, y + height - 5, r.victory ? Ui.GOLD : Fx.BLOOD_BRIGHT);

        Icons.item(g, DRAGON_HEAD, x + 5, y + 3, 0.6F);
        g.drawString(font, Tr.t("teamrewind.quest.hud.title"), x + 18, y + 5, Ui.GOLD, false);
        String count = done + "/" + Quest.VALUES.length;
        g.drawString(font, count, x + WIDTH - 6 - font.width(count), y + 5, Ui.MUTED, false);

        String name = next == null
                ? Tr.t("teamrewind.quest.hud.complete").getString()
                : next.roman() + " · " + Tr.t(next.nameKey()).getString();
        g.drawString(font, font.plainSubstrByWidth(name, WIDTH - 12), x + 6, y + 17, Ui.TEXT, false);
        for (int i = 0; i < lines; i++) {
            g.drawString(font, hint.get(i), x + 6, y + 28 + i * 10, Ui.MUTED, false);
        }

        int pip = 9;
        int gap = 3;
        int py = y + height - 9;
        for (Quest q : Quest.VALUES) {
            int color;
            if (Quest.done(r, q)) color = Ui.GOLD;
            else if (q == next) color = Ui.shade(Fx.BLOOD_BRIGHT, 0.25 * Fx.pulse(1.0));
            else color = Ui.TRACK;
            int px = x + 6 + q.ordinal() * (pip + gap);
            g.fill(px, py, px + pip, py + 4, color);
        }
        return height;
    }

    /** Bulles "-3.5 PV Alex" qui montent et s'effacent. */
    private static void renderPopups(GuiGraphics g, Font font, int x, int y) {
        long now = System.nanoTime();
        while (!ClientStats.POPUPS.isEmpty() && now - ClientStats.POPUPS.peekFirst().at() > POPUP_NANOS) {
            ClientStats.POPUPS.pollFirst();
        }
        for (ClientStats.Popup p : ClientStats.POPUPS) {
            double age = (now - p.at()) / (double) POPUP_NANOS;
            double a = age < 0.15 ? age / 0.15 : 1.0 - Math.max(0.0, (age - 0.55) / 0.45);
            int color = Ui.alpha(Fx.BLOOD_BRIGHT, a);
            if (((color >>> 24) & 0xFF) < 12) continue; // trop transparent : le jeu le dessinerait opaque
            int py = y + 4 + (int) (Ui.ease(age) * -6.0);
            Ui.heart(g, x, py - 1, 2);
            g.drawString(font, Scoring.lost(p.amount()) + "  " + p.name(), x + 11, py, color, false);
            y += 12;
        }
    }

    // ------------------------------------------------------------------ attente des joueurs

    private static void renderWaiting(GuiGraphics g, Font font, int w, int h) {
        int cardW = Math.min(w - 24, 300);
        int cardH = 84;
        int x = (w - cardW) / 2;
        int y = h / 2 - cardH / 2;

        Fx.vignette(g, w, h, 0.0F, 0.0F, 0.0F, 0.55F);
        Fx.frame(g, x, y, cardW, cardH, 5);

        // un oeil qui s'ouvre et se ferme, de part et d'autre du titre
        int lid = Fx.calm() ? 0 : (int) (Fx.smoothNoise(Fx.now() * 0.7, 4) * 2.0F);
        Fx.pixels(g, Fx.EYE, x + 12, y + 13 + lid, 1, 0xFF2A1014, 0xFFFF3A3A, 0xFFE8C65A);
        Fx.pixels(g, Fx.EYE, x + cardW - 23, y + 13 + lid, 1, 0xFF2A1014, 0xFFFF3A3A, 0xFFE8C65A);
        Fx.glitchCentered(g, font, Tr.t("teamrewind.hud.waiting").getString(),
                w / 2, y + 12, 1.2F, Ui.GOLD, 0.35F);

        // une bougie par joueur attendu, allumée à mesure qu'ils arrivent
        int n = Math.max(0, Math.min(ClientState.needed, 12));
        int pitch = 14;
        int cx = x + (cardW - (n * pitch - 4)) / 2;
        for (int i = 0; i < n; i++) {
            Fx.candle(g, cx + i * pitch, y + 32, i < ClientState.votes, i * 5 + 1);
        }

        g.drawCenteredString(font,
                Tr.t("teamrewind.hud.players", ClientState.votes, ClientState.needed),
                w / 2, y + cardH - 16, Ui.MUTED);
    }
}
