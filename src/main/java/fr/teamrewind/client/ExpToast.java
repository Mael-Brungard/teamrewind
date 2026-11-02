package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.QuestCatalog;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Le bandeau qui descend en haut de l'écran quand une expérience du Directeur change d'état : proposée, réussie (et par
 * qui), abandonnée. Discret : une carte de quelques secondes, sans flash, qui ne bloque rien. Le Directeur parle aussi
 * (bulle et chat) ; ceci sert à voir d'un coup d'œil de quoi il s'agit.
 */
final class ExpToast {
    private ExpToast() {}

    static final int NEW = 0;
    static final int DONE = 1;
    static final int SKIPPED = 2;

    private static final long LIFE_NANOS = 6_000_000_000L;
    private static final long SLIDE_NANOS = 420_000_000L;

    private static int kind;
    private static String key = "";
    private static int number;
    private static String who = "";
    private static long at;

    /** Compare l'ancien et le nouvel état des expériences : une transition nette donne un bandeau. */
    static void detect(List<Packets.ExperimentsMsg.Entry> before, List<Packets.ExperimentsMsg.Entry> after) {
        if (before.isEmpty() || before.size() != after.size()) return; // connexion, nouvelle run : rien à annoncer
        for (int i = 0; i < after.size(); i++) {
            Packets.ExperimentsMsg.Entry a = before.get(i);
            Packets.ExperimentsMsg.Entry b = after.get(i);
            if (b.key().isEmpty()) continue;
            if (a.key().isEmpty() && b.state() == 1) {
                show(NEW, b.key(), i + 1, "");
                return;
            }
            if (a.key().equals(b.key()) && a.state() == 1 && b.state() == 2) {
                show(DONE, b.key(), i + 1, b.by());
                return;
            }
            if (a.key().equals(b.key()) && a.state() == 1 && b.state() == 3) {
                show(SKIPPED, b.key(), i + 1, "");
                return;
            }
        }
    }

    private static void show(int k, String experiment, int n, String player) {
        kind = k;
        key = experiment;
        number = n;
        who = player;
        at = System.nanoTime();
        UiSound.play(k == DONE ? ModSounds.UI_TOAST : ModSounds.UI_QUEST, 0.8F, k == SKIPPED ? 0.7F : 1.0F);
    }

    static void clear() {
        at = 0L;
    }

    static void render(GuiGraphics g, Font f, int w, int h) {
        if (at == 0L || key.isEmpty()) return;
        long age = System.nanoTime() - at;
        if (age >= LIFE_NANOS) {
            at = 0L;
            return;
        }
        double in = Ui.ease(age / (double) SLIDE_NANOS);
        double out = Ui.ease((LIFE_NANOS - age) / (double) SLIDE_NANOS);
        double slide = Math.min(in, out);
        int cardW = Mth.clamp(w - 24, 150, 250);
        int cardH = 38;
        int x = (w - cardW) / 2;
        int y = (int) Math.round(-cardH + (cardH + 6) * slide);

        int accent = kind == DONE ? Ui.GOLD : kind == SKIPPED ? Ui.MUTED : Fx.BLOOD_BRIGHT;
        Ui.round(g, x, y, cardW, cardH, 5, 0xE00B080C);
        g.fill(x, y + 5, x + 2, y + cardH - 5, accent);
        Fx.drips(g, x + 4, y + 1, cardW - 8, 7 + number, Ui.alpha(Fx.BLOOD, 0.8), 6);

        // l'icône de l'expérience dans un cadre
        Ui.round(g, x + 7, y + 8, 22, 22, 4, Ui.TRACK);
        Icons.item(g, QuestCatalog.stackOf(QuestCatalog.expIcon(key)), x + 10, y + 11, 1.0F);

        String head = Tr.get(kind == NEW ? "teamrewind.toast.exp.new" : kind == DONE ? "teamrewind.toast.exp.done"
                : "teamrewind.toast.exp.skipped", number);
        g.drawString(f, f.plainSubstrByWidth(head, cardW - 40), x + 36, y + 7, accent, false);
        g.drawString(f, f.plainSubstrByWidth(Tr.get("teamrewind.exp." + key), cardW - 40), x + 36, y + 18, Ui.TEXT, false);
        String sub;
        if (kind == DONE && !who.isEmpty()) {
            sub = Tr.get("teamrewind.toast.exp.by", who);
        } else if (kind == NEW) {
            sub = Tr.get("teamrewind.exp." + key + ".goal");
        } else {
            sub = "";
        }
        if (!sub.isEmpty()) g.drawString(f, f.plainSubstrByWidth(sub, cardW - 40), x + 36, y + 28, Ui.MUTED, false);
    }
}
