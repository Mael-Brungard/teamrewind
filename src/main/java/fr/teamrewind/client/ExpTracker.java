package fr.teamrewind.client;

import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.QuestCatalog;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Le suivi de l'expérience en cours, sous le suivi de run : son icône, son nom et où on en est (les objets à réunir,
 * cochés au fur et à mesure, ou une jauge). Rien n'est affiché quand le Directeur n'a rien demandé.
 */
final class ExpTracker {
    private ExpTracker() {}

    static final int WIDTH = 124;

    /** Dessine le suivi à (x, y) ; rend la hauteur occupée (0 s'il n'y a pas d'expérience en cours). */
    static int render(GuiGraphics g, Font f, int x, int y) {
        List<Packets.ExperimentsMsg.Entry> all = ClientStats.experiments;
        int index = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).state() == 1 && !all.get(i).key().isEmpty()) {
                index = i;
                break;
            }
        }
        if (index < 0) return 0;
        Packets.ExperimentsMsg.Entry e = all.get(index);

        boolean list = e.mask() >= 0;
        Item[] reqs = list ? QuestCatalog.expReqs(e.key()) : new Item[0];
        int height = list && reqs.length > 0 ? 44 : 40;

        Ui.round(g, x, y, WIDTH, height, 5, Ui.PANEL);
        g.fill(x, y + 5, x + 2, y + height - 5, Ui.shade(Fx.BLOOD_BRIGHT, 0.2 * Fx.pulse(1.2)));

        Icons.item(g, QuestCatalog.stackOf(QuestCatalog.expIcon(e.key())), x + 5, y + 3, 0.75F);
        g.drawString(f, f.plainSubstrByWidth(Tr.get("teamrewind.hud.exp", index + 1), WIDTH - 40), x + 20, y + 5, Ui.GOLD, false);
        String count = QuestCatalog.timed(e.key())
                ? e.progress() + "/" + e.target() + " s"
                : e.progress() + "/" + e.target();
        if (e.target() > 1) g.drawString(f, count, x + WIDTH - 6 - f.width(count), y + 5, Ui.MUTED, false);
        g.drawString(f, f.plainSubstrByWidth(Tr.get("teamrewind.exp." + e.key()), WIDTH - 12), x + 6, y + 17, Ui.TEXT, false);

        int by = y + 29;
        if (list && reqs.length > 0) {
            int slot = Math.min(16, (WIDTH - 12) / reqs.length);
            for (int i = 0; i < reqs.length; i++) {
                boolean ok = (e.mask() & (1 << i)) != 0;
                int ix = x + 6 + i * slot;
                Icons.itemDim(g, QuestCatalog.stackOf(reqs[i]), ix, by, 0.75F, ok ? 0.0 : 0.62);
                g.fill(ix, by + 12, ix + 12, by + 13, ok ? Ui.GREEN : Ui.TRACK);
            }
        } else if (e.target() > 1) {
            Fx.bloodBar(g, x + 6, by + 2, WIDTH - 12, 6, Mth.clamp(e.progress() / (float) e.target(), 0.0F, 1.0F), Fx.BLOOD);
        } else {
            g.drawString(f, f.plainSubstrByWidth(Tr.get("teamrewind.exp." + e.key() + ".goal"), WIDTH - 12), x + 6, by, Ui.MUTED, false);
        }
        return height;
    }
}
