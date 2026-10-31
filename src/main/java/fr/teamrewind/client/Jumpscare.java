package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Une image-choc de 0,5 s : un crane en pixel-art enorme qui tremble, un cri, de la neige.
 * Declenche tres rarement dans les menus, ou par le Directeur de la Peur (serveur).
 * Coupe par l'option d'accessibilite {@code reduceFlashing} et par {@code jumpscares = false}.
 */
final class Jumpscare {
    private Jumpscare() {}

    private static final long DURATION = 560_000_000L;
    private static final long COOLDOWN = 15L * 60L * 1_000_000_000L;

    private static long start;
    private static long lastAt;

    private static final String[] HEAD = {
            "...XXXXX...",
            "..XXXXXXX..",
            ".XXXXXXXXX.",
            "XXXXXXXXXXX",
            "XXooXXXooXX",
            "XohhoXohhoX",
            "XooooXooooX",
            "XXooXXXooXX",
            ".XXXXoXXXX.",
    };

    private static final String[] JAW = {
            ".XXXXXXXXX.",
            ".XoXoXoXoX.",
            "..XXXXXXX..",
    };

    static boolean enabled() {
        return !Fx.calm() && Config.JUMPSCARES.get();
    }

    static boolean active() {
        return start != 0L && System.nanoTime() - start < DURATION;
    }

    /** Declenche l'image (ignore le delai de repos : c'est l'appelant qui decide). */
    static void trigger() {
        if (!enabled()) return;
        start = System.nanoTime();
        lastAt = start;
        UiSound.play(ModSounds.SCARE_STINGER, 0.8F, UiSound.jitter(0.05F));
        UiSound.play(ModSounds.SCARE_SCREAM, 0.85F, UiSound.jitter(0.08F));
    }

    /** Une chance sur {@code oneIn} de se declencher, au plus une fois par quart d'heure. */
    static boolean maybe(int oneIn) {
        if (!enabled() || active()) return false;
        long now = System.nanoTime();
        if (lastAt != 0L && now - lastAt < COOLDOWN) return false;
        if ((int) (Math.random() * oneIn) != 0) return false;
        trigger();
        return true;
    }

    static void render(GuiGraphics g, Font f, int w, int h) {
        if (!active()) return;
        long now = System.nanoTime();
        double e = (now - start) / (double) DURATION; // 0..1
        float fade = e < 0.72 ? 1.0F : (float) (1.0 - (e - 0.72) / 0.28);

        g.fill(0, 0, w, h, Ui.alpha(0xFF000000, 0.96 * fade));

        int px = Math.max(4, (int) (Math.min(w, h) * (0.55 + 0.35 * e) / 11.0));
        int sw = 11 * px;
        int frame = (int) (Fx.now() * 40);
        int jx = (int) ((Fx.rnd(frame * 3 + 1) - 0.5F) * px * 1.6F);
        int jy = (int) ((Fx.rnd(frame * 5 + 2) - 0.5F) * px * 1.2F);
        int x = (w - sw) / 2 + jx;
        int y = (h - 12 * px) / 2 + jy;
        int bone = Ui.alpha(0xFFEDE4D0, fade);
        int cavity = Ui.alpha(0xFF0B0000, fade);
        int glow = Ui.alpha(Fx.BLOOD_BRIGHT, fade);

        // copies decalees rouge/cyan : aberration chromatique
        Fx.pixels(g, HEAD, x - px / 2, y, px, Ui.alpha(0xFFFF2A3A, 0.35 * fade), 0, 0);
        Fx.pixels(g, HEAD, x + px / 2, y, px, Ui.alpha(0xFF2AD6FF, 0.25 * fade), 0, 0);
        Fx.pixels(g, HEAD, x, y, px, bone, cavity, glow);
        int open = (int) (px * (0.4 + 1.1 * Math.abs(Math.sin(e * Math.PI * 7.0))));
        Fx.pixels(g, JAW, x, y + HEAD.length * px + open, px, bone, cavity, glow);

        Fx.vignette(g, w, h, 0.8F, 0.0F, 0.0F, 0.95F * fade);
        Fx.noise(g, w, h, 0.45F * fade);
        Fx.tracking(g, w, h, fade);
    }
}
