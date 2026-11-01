package fr.teamrewind.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Boite a outils de l'horreur : gouttes de sang, bruit de camescope, vignette, texte qui glitche, runes,
 * bougies, tampon, tombes, crane en pixel-art... Tout est dessine avec des fill() ou quelques textures generees
 * (tools/gen_textures.py), donc rien de lourd : on peut empiler plusieurs effets par image.
 */
final class Fx {
    private Fx() {}

    // ---- palette horreur (ARGB)
    static final int BLOOD = 0xFFB3121B;
    static final int BLOOD_DARK = 0xFF5C0A11;
    static final int BLOOD_BRIGHT = 0xFFE23842;
    static final int BONE = 0xFFE9E0CC;
    static final int BONE_DIM = 0xFFA79F8C;
    static final int SICK = 0xFF8FB35A;
    static final int CANDLE = 0xFFFFB347;
    static final int VOID = 0xFF050407;

    private static final ResourceLocation NOISE = tex("noise");
    private static final ResourceLocation VIGNETTE = tex("vignette");
    private static final ResourceLocation SPLATS = tex("splats");
    private static final ResourceLocation SCAN = tex("scan");
    static final ResourceLocation ILLAGER = new ResourceLocation("minecraft", "illageralt");

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(TeamRewind.MOD_ID, "textures/gui/" + name + ".png");
    }

    // ------------------------------------------------------------------ temps et hasard

    static double now() {
        return System.nanoTime() / 1.0e9;
    }

    /** Accessibilite : plus de flashs, de clignotements ni de tremblements. */
    static boolean calm() {
        return Config.REDUCE_FLASHING.get();
    }

    static int hash(int x) {
        x = (x ^ 61) ^ (x >>> 16);
        x *= 9;
        x ^= x >>> 4;
        x *= 0x27d4eb2d;
        x ^= x >>> 15;
        return x;
    }

    /** Nombre pseudo-aleatoire stable entre 0 et 1. */
    static float rnd(int seed) {
        return (hash(seed) & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Bruit lisse entre 0 et 1 qui varie dans le temps. */
    static float smoothNoise(double t, int seed) {
        int i = (int) Math.floor(t);
        float f = (float) (t - i);
        f = f * f * (3.0F - 2.0F * f);
        return rnd(seed * 7919 + i) * (1.0F - f) + rnd(seed * 7919 + i + 1) * f;
    }

    /** Lumiere de bougie : entre ~0.6 et 1, avec de rares chutes brutales (ampoule qui fatigue). */
    static float flicker(int seed, double speed) {
        if (calm()) return 1.0F;
        float v = 0.72F + 0.28F * smoothNoise(now() * speed, seed);
        if (rnd((int) (now() * speed * 1.7) * 31 + seed) > 0.965F) v *= 0.35F;
        return v;
    }

    /** Battement 0..1 de periode donnee (secondes), doux. */
    static float pulse(double period) {
        double p = (now() % period) / period;
        return (float) (0.5 - 0.5 * Math.cos(p * Math.PI * 2.0));
    }

    // ------------------------------------------------------------------ superpositions plein ecran

    /** Bords sombres/teintes : (r,g,b) x alpha. */
    static void vignette(GuiGraphics g, int w, int h, float r, float gr, float b, float a) {
        if (a <= 0.01F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(r, gr, b, Math.min(1.0F, a));
        g.blit(VIGNETTE, 0, 0, w, h, 0.0F, 0.0F, 256, 256, 256, 256);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Neige de magnetoscope : la tuile est decalee au hasard a chaque image. */
    static void noise(GuiGraphics g, int w, int h, float alpha) {
        if (alpha <= 0.005F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1.0F, 1.0F, 1.0F, alpha);
        g.blit(NOISE, 0, 0, w, h, (float) (Math.random() * 128.0), (float) (Math.random() * 128.0), w, h, 128, 128);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Lignes de balayage d'un vieux televiseur. */
    static void scanlines(GuiGraphics g, int w, int h, float alpha) {
        if (alpha <= 0.005F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1.0F, 1.0F, 1.0F, alpha);
        g.blit(SCAN, 0, 0, w, h, 0.0F, 0.0F, w, h, 4, 3);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Voile de couleur sur tout l'ecran. */
    static void tint(GuiGraphics g, int w, int h, int rgb, float alpha) {
        if (alpha <= 0.004F) return;
        g.fill(0, 0, w, h, Ui.alpha(0xFF000000 | (rgb & 0xFFFFFF), alpha));
    }

    /**
     * Eclaircit les zones sombres de l'image sans toucher aux claires (melange "ecran" : dst + src * (1 - dst)).
     * C'est un simple calque dessine PAR-DESSUS l'image du monde : il marche donc avec ou sans shaders, contrairement
     * a la potion de vision nocturne que beaucoup de packs de shaders ignorent ou rendent bizarre.
     */
    static void lift(GuiGraphics g, int w, int h, float r, float gr, float b) {
        g.flush(); // ce qui a deja ete dessine passe avant
        Matrix4f m = g.pose().last().pose();
        int ri = Math.max(0, Math.min(255, (int) (r * 255.0F)));
        int gi = Math.max(0, Math.min(255, (int) (gr * 255.0F)));
        int bi = Math.max(0, Math.min(255, (int) (b * 255.0F)));
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buf.vertex(m, 0.0F, (float) h, 0.0F).color(ri, gi, bi, 255).endVertex();
        buf.vertex(m, (float) w, (float) h, 0.0F).color(ri, gi, bi, 255).endVertex();
        buf.vertex(m, (float) w, 0.0F, 0.0F).color(ri, gi, bi, 255).endVertex();
        buf.vertex(m, 0.0F, 0.0F, 0.0F).color(ri, gi, bi, 255).endVertex();
        BufferUploader.drawWithShader(buf.end());
        RenderSystem.defaultBlendFunc();
    }

    /** Bande de "tracking" de cassette qui descend l'ecran, avec decalage et neige. */
    static void tracking(GuiGraphics g, int w, int h, float strength) {
        if (strength <= 0.01F || calm()) return;
        double t = now();
        int bandH = Math.max(6, h / 14);
        int y = (int) (((t * 0.11) % 1.0) * (h + bandH * 2)) - bandH;
        int a = (int) (60 * strength);
        g.fill(0, y, w, y + bandH, (a << 24) | 0xE8E0D0);
        g.fill(0, y + bandH, w, y + bandH + 1, ((int) (110 * strength) << 24) | 0xFFFFFF);
        // rare grosse bande de dechirure
        if (rnd((int) (t * 4) * 13 + 5) > 0.93F) {
            int ty = (int) (rnd((int) (t * 4) * 29) * h);
            g.fill(0, ty, w, ty + 2 + (int) (rnd((int) (t * 4) * 3) * 5), ((int) (80 * strength) << 24) | 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ sang

    /** Eclaboussure (une des 8 de l'atlas), eventuellement tournee ; alpha 0..1. */
    static void splat(GuiGraphics g, int idx, int cx, int cy, int size, float rot, float alpha) {
        if (alpha <= 0.01F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1.0F, 1.0F, 1.0F, Math.min(1.0F, alpha));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(rot));
        g.blit(SPLATS, -size / 2, -size / 2, size, size, (idx & 3) * 128.0F, (idx >> 2) * 128.0F, 128, 128, 512, 256);
        g.pose().popPose();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Gouttes de sang qui pendent d'un bord superieur : elles s'allongent, se detachent et tombent.
     * Chaque goutte a sa periode ; {@code seed} fixe leur disposition.
     */
    static void drips(GuiGraphics g, int x, int y, int w, int seed, int color, int maxLen) {
        double t = now();
        int n = Math.max(1, w / 26);
        for (int i = 0; i < n; i++) {
            int s = seed * 131 + i * 17;
            int px = x + 6 + (int) (rnd(s) * Math.max(1, w - 12));
            double period = 8.0 + rnd(s + 1) * 10.0;
            double phase = ((t + rnd(s + 2) * period) % period) / period;
            int target = (int) (maxLen * (0.35 + 0.65 * rnd(s + 3)));
            if (phase < 0.8) {
                double k = phase / 0.8;
                int len = (int) (target * (0.2 + 0.8 * k * k));
                g.fill(px, y, px + 2, y + len, color);
                g.fill(px - 1, y + len - 1, px + 3, y + len + 2, color);
            } else {
                double k = (phase - 0.8) / 0.2;
                int stem = (int) (target * (1.0 - k) * 0.8);
                if (stem > 0) g.fill(px, y, px + 2, y + stem, color);
                int dy = y + target + (int) (k * k * maxLen * 1.3);
                g.fill(px, dy, px + 2, dy + 3, Ui.alpha(color, 1.0 - k));
            }
        }
    }

    /** Barre de vie / de degats "organique" : fond sombre, remplissage sang, reflet et bout irregulier. */
    static void bloodBar(GuiGraphics g, int x, int y, int w, int h, float frac, int color) {
        Ui.round(g, x, y, w, h, 3, 0xFF1B1216);
        int fw = (int) (w * Math.max(0.0F, Math.min(1.0F, frac)));
        if (fw < 2) return;
        Ui.round(g, x, y, fw, h, 3, color);
        g.fill(x + 2, y + 1, Math.max(x + 2, x + fw - 2), y + 2, Ui.alpha(0xFFFFFFFF, 0.18));
        g.fill(x + fw - 2, y + h - 1, x + fw, y + h + 1, color); // petite goutte au bout
    }

    /** Fissure qui part de (x,y) : marche aleatoire fixe selon {@code seed}. */
    static void crack(GuiGraphics g, int x, int y, int seed, int len, int color) {
        int cx = x;
        int cy = y;
        int dirX = rnd(seed) > 0.5F ? 1 : -1;
        for (int i = 0; i < len; i++) {
            float r = rnd(seed * 31 + i);
            if (r < 0.45F) cx += dirX;
            else if (r < 0.9F) cy += 1;
            else dirX = -dirX;
            g.fill(cx, cy, cx + 1, cy + 1, color);
            if (r > 0.97F) crack(g, cx, cy, seed * 17 + i, len / 3, color);
        }
    }

    // ------------------------------------------------------------------ texte

    /** Texte qui glitche : copies rouge/cyan decalees et, par saccades, une bande horizontale deplacee. */
    static void glitch(GuiGraphics g, Font f, String s, int x, int y, float scale, int color, float intensity) {
        if (calm() || intensity <= 0.0F) {
            Ui.text(g, f, s, x, y, scale, color);
            return;
        }
        int frame = (int) (now() * 18.0);
        boolean burst = rnd(frame * 7 + s.length()) < intensity * 0.30F;
        int dx = burst ? (int) ((rnd(frame * 3 + 1) - 0.5F) * 8.0F * Math.max(1.0F, scale)) : 0;
        int split = Math.max(1, (int) (scale * 0.8F));
        Ui.text(g, f, s, x - split + dx / 2, y, scale, Ui.alpha(0xFFFF2A3A, 0.55 * Math.min(1.0F, intensity + 0.2F)));
        Ui.text(g, f, s, x + split + dx / 2, y, scale, Ui.alpha(0xFF2AD6FF, 0.35 * Math.min(1.0F, intensity + 0.2F)));
        Ui.text(g, f, s, x + dx, y, scale, color);
        if (burst) {
            int th = (int) (8 * scale);
            int by = y + (int) (rnd(frame * 5 + 2) * th * 0.7F);
            int bh = Math.max(2, th / 4);
            int tw = (int) (f.width(s) * scale);
            g.enableScissor(x - 20, by, x + tw + 20, by + bh);
            Ui.text(g, f, s, x + dx * 3 + (rnd(frame) > 0.5F ? 6 : -6), y, scale, color);
            g.disableScissor();
        }
    }

    static void glitchCentered(GuiGraphics g, Font f, String s, int cx, int y, float scale, int color, float intensity) {
        glitch(g, f, s, cx - (int) (f.width(s) * scale / 2.0F), y, scale, color, intensity);
    }

    /** Titre "qui saigne" : ombre sang decalee + texte. */
    static void bleeding(GuiGraphics g, Font f, String s, int cx, int y, float scale, int color) {
        int x = cx - (int) (f.width(s) * scale / 2.0F);
        Ui.text(g, f, s, x + 1, y + Math.max(1, (int) scale), scale, BLOOD_DARK);
        Ui.text(g, f, s, x, y, scale, color);
    }

    /** Bandeau de glyphes occultes (police des illageois) qui defile lentement. */
    static void runes(GuiGraphics g, Font f, int x, int y, int w, int seed, int color, double charsPerSecond) {
        int count = w / 5 + 6;
        int first = (int) (now() * charsPerSecond);
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append((char) ('a' + ((hash(seed * 97 + first + i) >>> 5) % 26)));
        }
        g.enableScissor(x, y - 1, x + w, y + 10);
        g.drawString(f, Component.literal(sb.toString()).withStyle(st -> st.withFont(ILLAGER)), x, y, color, false);
        g.disableScissor();
    }

    /** Tampon rouge incline, comme sur un dossier d'autopsie. */
    static void stamp(GuiGraphics g, Font f, String text, int cx, int cy, float scale, float angle, int color, float alpha) {
        int c = Ui.alpha(color, alpha);
        int tw = (int) (f.width(text) * scale);
        int th = (int) (8 * scale);
        int pad = (int) (3 * scale) + 2;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        int x0 = -tw / 2 - pad;
        int y0 = -th / 2 - pad;
        int x1 = tw / 2 + pad;
        int y1 = th / 2 + pad;
        border(g, x0, y0, x1, y1, 2, c);
        border(g, x0 + 4, y0 + 4, x1 - 4, y1 - 4, 1, c);
        Ui.text(g, f, text, -tw / 2, -th / 2, scale, c);
        g.pose().popPose();
    }

    static void border(GuiGraphics g, int x0, int y0, int x1, int y1, int t, int color) {
        g.fill(x0, y0, x1, y0 + t, color);
        g.fill(x0, y1 - t, x1, y1, color);
        g.fill(x0, y0, x0 + t, y1, color);
        g.fill(x1 - t, y0, x1, y1, color);
    }

    // ------------------------------------------------------------------ decors

    /** Cadre de panneau sombre avec liseré sang, coins entailles et gouttes sur le bord superieur. */
    static void frame(GuiGraphics g, int x, int y, int w, int h, int seed) {
        Ui.round(g, x, y, w, h, 8, 0xF2090709);
        int edge = Ui.alpha(BLOOD_DARK, 0.9);
        g.fill(x + 8, y, x + w - 8, y + 1, edge);
        g.fill(x + 8, y + h - 1, x + w - 8, y + h, edge);
        g.fill(x, y + 8, x + 1, y + h - 8, edge);
        g.fill(x + w - 1, y + 8, x + w, y + h - 8, edge);
        crack(g, x + 3, y + 3, seed, 14, Ui.alpha(BLOOD_DARK, 0.8));
        crack(g, x + w - 4, y + h - 4, seed + 9, 12, Ui.alpha(BLOOD_DARK, 0.8));
        drips(g, x + 12, y + 1, w - 24, seed, Ui.alpha(BLOOD, 0.9), 11);
    }

    /** Pierre tombale : rectangle surmonte d'un arrondi, avec une croix gravee. */
    static void tomb(GuiGraphics g, int x, int y, int w, int h, int color, int shade, boolean cross) {
        int r = w / 2;
        for (int i = 0; i < r; i++) {
            int half = (int) Math.round(Math.sqrt((double) r * r - (double) (r - i - 0.5) * (r - i - 0.5)));
            g.fill(x + r - half, y + i, x + r + half, y + i + 1, color);
        }
        g.fill(x, y + r, x + w, y + h, color);
        g.fill(x + w - 2, y + r, x + w, y + h, shade);
        g.fill(x, y + h - 2, x + w, y + h, shade);
        if (cross && w >= 12) {
            int cx = x + w / 2;
            int cy = y + r - 1;
            g.fill(cx, cy, cx + 1, cy + 6, shade);
            g.fill(cx - 2, cy + 2, cx + 3, cy + 3, shade);
        }
    }

    /** Bougie en pixel-art : cire, meche et, si allumee, flamme qui vacille avec halo. Taille 5 x 15 (+ flamme). */
    static void candle(GuiGraphics g, int x, int y, boolean lit, int seed) {
        g.fill(x + 1, y + 7, x + 4, y + 14, 0xFFE3D8BE);
        g.fill(x + 3, y + 7, x + 4, y + 14, 0xFFB5A98E);
        g.fill(x, y + 14, x + 5, y + 15, 0xFF3B3238);
        if (!lit && rnd(seed) > 0.55F) g.fill(x + 1, y + 6, x + 4, y + 7, 0xFFE3D8BE); // cire fondue
        g.fill(x + 2, y + 5, x + 3, y + 7, 0xFF1A1414);
        double t = now();
        if (lit) {
            float fl = flicker(seed, 8.0);
            int hgt = 3 + (int) (fl * 3.0F);
            int sway = calm() ? 0 : (int) Math.round(Math.sin(t * 5.0 + seed) * 0.6);
            int glow = Ui.alpha(CANDLE, 0.10 * fl);
            Ui.round(g, x - 5, y - 8, 15, 16, 7, glow);
            Ui.round(g, x - 2, y - 4, 9, 10, 4, Ui.alpha(CANDLE, 0.16 * fl));
            g.fill(x + 1 + sway, y + 5 - hgt, x + 4 + sway, y + 5, 0xFFFF9A2E);
            g.fill(x + 2 + sway, y + 4 - hgt, x + 3 + sway, y + 4, 0xFFFF9A2E);
            g.fill(x + 2, y + 5 - hgt + 2, x + 3, y + 5, 0xFFFFE08A);
        } else {
            for (int i = 0; i < 6; i++) {
                int sx = x + 2 + (int) Math.round(Math.sin(t * 1.7 + i * 0.9 + seed) * (0.8 + i * 0.25));
                g.fill(sx, y + 3 - i * 2, sx + 1, y + 4 - i * 2, Ui.alpha(0xFFB8B0B8, 0.45 * (1.0 - i / 6.0)));
            }
        }
    }

    // ------------------------------------------------------------------ pixel-art

    /** 'X' = couleur 1, 'o' = couleur 2, 'h' = couleur 3, le reste = transparent. */
    static void pixels(GuiGraphics g, String[] rows, int x, int y, int px, int c1, int c2, int c3) {
        for (int j = 0; j < rows.length; j++) {
            String row = rows[j];
            int i = 0;
            while (i < row.length()) {
                char ch = row.charAt(i);
                if (ch != 'X' && ch != 'o' && ch != 'h') {
                    i++;
                    continue;
                }
                int k = i;
                while (k < row.length() && row.charAt(k) == ch) k++;
                int c = ch == 'X' ? c1 : ch == 'o' ? c2 : c3;
                g.fill(x + i * px, y + j * px, x + k * px, y + (j + 1) * px, c);
                i = k;
            }
        }
    }

    /**
     * Pixel-art multicolore : une lettre = une couleur donnee par {@code palette} (0 = transparent, '.' toujours transparent).
     * {@code shear} (facultatif) decale chaque rangee d'un nombre de cases : effet de dechirure du signal.
     * {@code alpha} : opacite globale 0..1.
     */
    static void paint(GuiGraphics g, String[] rows, int x, int y, int px, IntUnaryOperator palette,
                      IntUnaryOperator shear, double alpha) {
        if (alpha < 0.05) return; // trop transparent : le jeu le dessinerait opaque
        for (int j = 0; j < rows.length; j++) {
            String row = rows[j];
            int dx = shear == null ? 0 : shear.applyAsInt(j) * px;
            int i = 0;
            while (i < row.length()) {
                char ch = row.charAt(i);
                int c = ch == '.' ? 0 : palette.applyAsInt(ch);
                if (c == 0) {
                    i++;
                    continue;
                }
                int k = i + 1;
                while (k < row.length() && row.charAt(k) == ch) k++;
                g.fill(x + dx + i * px, y + j * px, x + dx + k * px, y + (j + 1) * px,
                        alpha >= 0.999 ? c : Ui.alpha(c, alpha));
                i = k;
            }
        }
    }

    static final String[] SKULL = {
            "...XXXXX...",
            "..XXXXXXX..",
            ".XXXXXXXXX.",
            ".XXXXXXXXX.",
            ".XooXXXooX.",
            ".XooXXXooX.",
            ".XXXXoXXXX.",
            "..XXXoXXX..",
            "...XXXXX...",
            "...XoXoX...",
            "...XXXXX...",
    };

    static final String[] COFFIN = {
            "..XXX..",
            ".XXXXX.",
            "XXXXXXX",
            "XXXhXXX",
            "XXhhhXX",
            "XXXhXXX",
            "XXXhXXX",
            ".XXXXX.",
            "..XXX..",
    };

    static final String[] CROSS = {
            "...X...",
            "...X...",
            "XXXXXXX",
            "XXXXXXX",
            "...X...",
            "...X...",
            "...X...",
            "...X...",
            "...X...",
    };

    static final String[] BAT = {
            "XX.....XX",
            "XXX.X.XXX",
            ".XXXXXXX.",
            "..XXXXX..",
            "...X.X...",
    };

    static final String[] EYE = {
            "...XXXXX...",
            ".XXXXXXXXX.",
            "XXXXhhhXXXX",
            "XXXhhooohXX",
            "XXXXhhhXXXX",
            ".XXXXXXXXX.",
            "...XXXXX...",
    };

    static final String[] DAGGER = {
            "......X",
            ".....XX",
            "....XX.",
            "...XX..",
            "..XX...",
            "hXX....",
            ".hX....",
            "o.h....",
    };
}
