package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Le bandeau qui barre l'écran quand l'équipe franchit un acte de la quête du Dragon : numéro, nom, qui, quand,
 * et la rangée des neuf actes. Il dure quelques secondes, ne bloque rien et respecte l'option « moins de flashs ».
 */
final class QuestBanner {
    private QuestBanner() {}

    private static final long LIFE_NANOS = 6_200_000_000L;

    private static Quest step;
    private static String who = "";
    private static int ticks;
    private static boolean victory;
    private static long at;

    static void show(Packets.QuestMsg msg) {
        if (msg.step() < 0 || msg.step() >= Quest.VALUES.length) return;
        step = Quest.VALUES[msg.step()];
        who = msg.player();
        ticks = msg.ticks();
        victory = msg.victory();
        at = System.nanoTime();
        UiSound.play(ModSounds.UI_QUEST, 1.0F, victory ? 0.9F : 1.0F);
        HorrorFx.bump(victory ? 0.7F : 0.35F);
    }

    static void clear() {
        at = 0L;
    }

    static void render(GuiGraphics g, Font f, int w, int h) {
        if (at == 0L || step == null) return;
        double age = (System.nanoTime() - at) / (double) LIFE_NANOS;
        if (age >= 1.0) {
            at = 0L;
            return;
        }
        double a = age < 0.07 ? age / 0.07 : age > 0.80 ? (1.0 - age) / 0.20 : 1.0;
        if (a < 0.06) return; // le jeu dessine un texte presque transparent en opaque
        int accent = victory ? Ui.GOLD : Fx.BLOOD_BRIGHT;
        int y0 = Math.max(24, h / 5 - 10);
        int band = 66;

        // bande sombre aux bords de sang, qui s'ouvre depuis le centre
        int half = (int) (w * 0.5 * Ui.ease(Math.min(1.0, age / 0.10)));
        g.fill(w / 2 - half, y0, w / 2 + half, y0 + band, Ui.alpha(0xFF000000, 0.62 * a));
        g.fill(w / 2 - half, y0, w / 2 + half, y0 + 1, Ui.alpha(accent, 0.9 * a));
        g.fill(w / 2 - half, y0 + band - 1, w / 2 + half, y0 + band, Ui.alpha(accent, 0.9 * a));
        Fx.drips(g, w / 2 - half, y0 + 1, half * 2, 3 + step.ordinal(), Ui.alpha(Fx.BLOOD, 0.85 * a), 9);

        int cx = w / 2;
        String act = Component.translatable(victory ? "teamrewind.quest.banner.victory" : "teamrewind.quest.banner.act",
                step.roman(), Integer.toString(Quest.VALUES.length)).getString();
        g.drawCenteredString(f, act, cx, y0 + 7, Ui.alpha(accent, a));

        String name = Component.translatable(step.nameKey()).getString().toUpperCase(java.util.Locale.ROOT);
        float scale = Math.min(2.0F, (w - 30) / (float) Math.max(1, f.width(name)));
        Fx.glitchCentered(g, f, name, cx, y0 + 19, Math.max(1.0F, scale), Ui.alpha(victory ? Ui.GOLD : Ui.TEXT, a),
                Fx.calm() ? 0.0F : 0.35F);

        String line = who.isEmpty()
                ? Component.translatable("teamrewind.quest.banner.time", Scoring.time(ticks)).getString()
                : Component.translatable("teamrewind.quest.banner.by", who, Scoring.time(ticks)).getString();
        g.drawCenteredString(f, line, cx, y0 + 42, Ui.alpha(Ui.MUTED, a));

        // les neuf actes
        RunRecord r = ClientStats.current;
        int pip = 9;
        int gap = 4;
        int total = Quest.VALUES.length * pip + (Quest.VALUES.length - 1) * gap;
        int px = cx - total / 2;
        for (Quest q : Quest.VALUES) {
            boolean done = q == step || (r != null && Quest.done(r, q));
            int x = px + q.ordinal() * (pip + gap);
            g.fill(x, y0 + band - 12, x + pip, y0 + band - 8, Ui.alpha(done ? accent : Ui.TRACK, a));
        }
        if (!Fx.calm()) Fx.scanlines(g, w, h, (float) (0.05 * a));
    }
}
