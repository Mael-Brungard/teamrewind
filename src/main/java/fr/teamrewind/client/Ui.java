package fr.teamrewind.client;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Petits outils de dessin pour l'interface (rectangles arrondis, icones, tetes de joueurs, temps). */
final class Ui {
    private Ui() {}

    static final double[] SPEEDS = {0.25, 0.5, 1.0, 2.0};

    // Palette horreur (ARGB) : noirs teintes de violet, sang, os, bougie, vert malade
    static final int PANEL = 0xD40B080C;
    static final int PANEL_HI = 0xD4181118;
    static final int PANEL_HOVER = 0xE02B151C;
    static final int TRACK = 0xFF2A2026;
    static final int ACCENT = 0xFFD92D38;
    static final int GREEN = 0xFF8FB35A;
    static final int AMBER = 0xFFE39A3A;
    static final int GOLD = 0xFFD9B95B;
    static final int TEXT = 0xFFEDE4D0;
    static final int MUTED = 0xFF9C93A0;

    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    /** Décalage horizontal des coins pour chaque rayon : calculé une seule fois (le rendu en appelle des centaines par image). */
    private static final int[][] INSETS = new int[9][];

    static {
        for (int r = 0; r < INSETS.length; r++) {
            int[] row = new int[r];
            for (int i = 0; i < r; i++) {
                double d = r - i - 0.5;
                row[i] = (int) Math.round(r - Math.sqrt(r * r - d * d));
            }
            INSETS[r] = row;
        }
    }

    /** Rectangle arrondi (rayon en pixels GUI, 8 au maximum) dessiné uniquement avec des fill(). */
    static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(Math.min(r, INSETS.length - 1), Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x, y + r, x + w, y + h - r, color);
        int[] inset = INSETS[r];
        for (int i = 0; i < r; i++) {
            g.fill(x + inset[i], y + i, x + w - inset[i], y + i + 1, color);
            g.fill(x + inset[i], y + h - 1 - i, x + w - inset[i], y + h - i, color);
        }
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** 1:23.4 */
    static String time(double ticks) {
        double s = Math.max(0.0, ticks) / 20.0;
        int m = (int) (s / 60.0);
        return String.format(Locale.ROOT, "%d:%04.1f", m, s - m * 60.0);
    }

    /** 0.25 -> "0.25", 1.0 -> "1" */
    static String speed(double s) {
        return s == Math.rint(s) ? String.valueOf((int) s) : String.valueOf(s);
    }

    /** Courbe d'arrivée douce, 0..1 -> 0..1. */
    static double ease(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return 1.0 - Math.pow(1.0 - c, 3.0);
    }

    static int alpha(int color, double a) {
        int al = (int) Math.round(((color >>> 24) & 0xFF) * Math.max(0.0, Math.min(1.0, a)));
        return (al << 24) | (color & 0xFFFFFF);
    }

    /** Éclaircit (f > 0) ou assombrit (f < 0) une couleur. */
    static int shade(int color, double f) {
        int r = (color >> 16) & 0xFF;
        int gr = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        if (f >= 0) {
            r += (255 - r) * f;
            gr += (255 - gr) * f;
            b += (255 - b) * f;
        } else {
            r *= 1 + f;
            gr *= 1 + f;
            b *= 1 + f;
        }
        return (color & 0xFF000000) | (Math.min(255, r) << 16) | (Math.min(255, gr) << 8) | Math.min(255, b);
    }

    // ---- texte

    /** Texte agrandi, centré sur cx. */
    static void big(GuiGraphics g, Font f, String s, int cx, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(f, s, -f.width(s) / 2, 0, color, false);
        g.pose().popPose();
    }

    /** Texte agrandi, aligné à gauche sur x. */
    static void text(GuiGraphics g, Font f, String s, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(f, s, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Pastille de note : lettre colorée sur fond sombre. */
    static void badge(GuiGraphics g, Font f, int x, int y, int size, String grade) {
        int c = fr.teamrewind.stats.Scoring.color(grade);
        round(g, x, y, size, size, 4, shade(c, -0.55));
        round(g, x + 1, y + 1, size - 2, size - 2, 3, alpha(c, 0.28));
        float scale = size >= 40 ? 3.0F : size >= 26 ? 1.8F : size >= 18 ? 1.2F : 1.0F;
        int ty = y + (int) ((size - 8 * scale) / 2.0F) + (scale > 1.5F ? 1 : 0);
        big(g, f, grade, x + size / 2, ty, scale, c);
    }

    // ---- icones

    static void iconPlay(GuiGraphics g, int cx, int cy, int size, int color) {
        int tw = Math.max(2, size * 4 / 5);
        int x0 = cx - tw / 2;
        for (int col = 0; col < tw; col++) {
            int half = (int) Math.round((size / 2.0) * (1.0 - col / (double) tw));
            g.fill(x0 + col, cy - half, x0 + col + 1, cy + half + 1, color);
        }
    }

    static void iconPause(GuiGraphics g, int cx, int cy, int size, int color) {
        int bar = Math.max(2, size / 3);
        g.fill(cx - bar - 1, cy - size / 2, cx - 1, cy + size / 2 + 1, color);
        g.fill(cx + 1, cy - size / 2, cx + bar + 1, cy + size / 2 + 1, color);
    }

    /** Barre + triangle vers la gauche : "revenir au debut". */
    static void iconRestart(GuiGraphics g, int cx, int cy, int size, int color) {
        int tw = Math.max(2, size * 3 / 5);
        int left = cx - (tw + 3) / 2;
        g.fill(left, cy - size / 2, left + 2, cy + size / 2 + 1, color);
        int x0 = left + 3;
        for (int col = 0; col < tw; col++) {
            int half = (int) Math.round((size / 2.0) * (col / (double) tw));
            g.fill(x0 + col, cy - half, x0 + col + 1, cy + half + 1, color);
        }
    }

    /** Un coeur de la barre de vie vanilla (9x9). */
    static void heart(GuiGraphics g, int x, int y, int kind) { // 0 = vide, 1 = demi, 2 = plein
        g.blit(ICONS, x, y, 16, 0, 9, 9);
        if (kind == 2) g.blit(ICONS, x, y, 52, 0, 9, 9);
        else if (kind == 1) g.blit(ICONS, x, y, 61, 0, 9, 9);
    }

    /** Barre de vie : 10 coeurs représentant hp / max. */
    static void hearts(GuiGraphics g, int x, int y, float hp, float max) {
        float halves = max <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, hp / max)) * 20.0F;
        int full = (int) Math.ceil(halves - 0.001F);
        for (int i = 0; i < 10; i++) {
            int rest = full - i * 2;
            heart(g, x + i * 8, y, rest >= 2 ? 2 : rest == 1 ? 1 : 0);
        }
    }

    // ---- tetes de joueurs

    static ResourceLocation skinOf(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(uuid) : null;
        return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(uuid);
    }

    static void face(GuiGraphics g, UUID uuid, int x, int y, int size) {
        ResourceLocation skin = skinOf(uuid);
        g.blit(skin, x, y, size, size, 8.0F, 8.0F, 8, 8, 64, 64);   // visage
        g.blit(skin, x, y, size, size, 40.0F, 8.0F, 8, 8, 64, 64);  // couche exterieure (chapeau)
    }

    /** Tête d'un joueur connu par son id texte (UUID) ; skin par défaut si l'id est invalide. */
    static void face(GuiGraphics g, String id, int x, int y, int size) {
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException ex) {
            uuid = new UUID(0L, 0L);
        }
        face(g, uuid, x, y, size);
    }
}
