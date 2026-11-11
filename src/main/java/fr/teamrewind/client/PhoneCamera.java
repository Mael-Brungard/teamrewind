package fr.teamrewind.client;

import com.mojang.blaze3d.platform.NativeImage;
import fr.teamrewind.ModSounds;
import fr.teamrewind.TeamRewind;
import java.io.IOException;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * L'appareil photo du telephone : un viseur a l'ecran, on se deplace librement.
 * Clic droit = photo, clic gauche = autoportrait (camera de face), molette = zoom, Echap = quitter.
 * La photo est prise juste avant le dessin de l'interface : on ne voit ni viseur ni barre de vie dessus.
 */
final class PhoneCamera {
    private PhoneCamera() {}

    static boolean active;
    static float zoom = 1.0F;
    static boolean selfie;
    private static boolean shotPending;
    private static CameraType before = CameraType.FIRST_PERSON;
    private static long flashAt;
    private static long savedAt;
    private static long lastShot;
    private static long hintUntil;

    static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        active = true;
        zoom = 1.0F;
        selfie = false;
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        hintUntil = System.nanoTime() + 7_000_000_000L;
    }

    static void stop() {
        if (!active) return;
        active = false;
        shotPending = false;
        zoom = 1.0F;
        Minecraft.getInstance().options.setCameraType(before);
        selfie = false;
    }

    static void toggleSelfie() {
        Minecraft mc = Minecraft.getInstance();
        selfie = !selfie;
        mc.options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        UiSound.play(ModSounds.UI_TICK, 0.7F, 0.9F);
    }

    static void zoomBy(double delta) {
        zoom = (float) Math.max(1.0, Math.min(4.0, zoom + delta * 0.25));
    }

    /** Declenche la prise de vue (la capture a lieu juste avant le dessin de l'interface). */
    static void shoot() {
        long now = System.nanoTime();
        if (now - lastShot < 900_000_000L) return;
        if (ClientPhone.photos.size() >= 1000) return;
        lastShot = now;
        shotPending = true;
    }

    static void onSaved() {
        savedAt = System.nanoTime();
    }

    /** Appele avant le dessin de l'interface : le monde est dans le tampon principal, l'interface pas encore. */
    static void capture() {
        if (!shotPending) return;
        shotPending = false;
        Minecraft mc = Minecraft.getInstance();
        try (NativeImage full = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int max = ClientPhone.photoMaxKb * 1024;
            for (int tw : new int[] {384, 320, 256, 192, 128}) {
                int th = Math.max(16, Math.round(tw * (full.getHeight() / (float) full.getWidth())));
                byte[] png;
                try (NativeImage small = scaled(full, tw, th)) {
                    png = small.asByteArray();
                }
                if (png.length <= max) {
                    flashAt = System.nanoTime();
                    UiSound.play(ModSounds.PHONE_SHUTTER, 1.0F, 1.0F);
                    ClientPhone.uploadPhoto(png, tw, th);
                    return;
                }
            }
            PhoneHud.toast(Tr.get("teamrewind.phone.toast.photo.too_big"), 1);
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : capture impossible : {}", ex.toString());
            PhoneHud.toast(Tr.get("teamrewind.phone.toast.upload.failed"), 1);
        }
    }

    /** Reduction par moyenne de quelques points par pixel (assez bon pour une vignette, aucun appel exotique). */
    private static NativeImage scaled(NativeImage src, int tw, int th) {
        NativeImage out = new NativeImage(tw, th, false);
        int sw = src.getWidth();
        int sh = src.getHeight();
        for (int y = 0; y < th; y++) {
            int y0 = y * sh / th;
            int y1 = Math.max(y0 + 1, (y + 1) * sh / th);
            for (int x = 0; x < tw; x++) {
                int x0 = x * sw / tw;
                int x1 = Math.max(x0 + 1, (x + 1) * sw / tw);
                int r = 0;
                int gr = 0;
                int b = 0;
                int n = 0;
                for (int k = 0; k < 3; k++) {
                    int sy = Math.min(sh - 1, y0 + (y1 - y0) * (2 * k + 1) / 6);
                    for (int l = 0; l < 3; l++) {
                        int sx = Math.min(sw - 1, x0 + (x1 - x0) * (2 * l + 1) / 6);
                        int c = src.getPixelRGBA(sx, sy);
                        r += c & 0xFF;
                        gr += (c >> 8) & 0xFF;
                        b += (c >> 16) & 0xFF;
                        n++;
                    }
                }
                out.setPixelRGBA(x, y, 0xFF000000 | ((b / n) << 16) | ((gr / n) << 8) | (r / n));
            }
        }
        return out;
    }

    static void render(GuiGraphics g, Font f, int w, int h) {
        if (!active) return;
        long now = System.nanoTime();
        int m = 14;
        int len = 16;
        int c = 0xDDF2EDE0;
        // coins du viseur
        for (int i = 0; i < 4; i++) {
            int x = (i & 1) == 0 ? m : w - m;
            int y = (i & 2) == 0 ? m : h - m;
            int dx = (i & 1) == 0 ? 1 : -1;
            int dy = (i & 2) == 0 ? 1 : -1;
            g.fill(Math.min(x, x + dx * len), y, Math.max(x, x + dx * len), y + 1, c);
            g.fill(x, Math.min(y, y + dy * len), x + 1, Math.max(y, y + dy * len), c);
        }
        // centre
        g.fill(w / 2 - 5, h / 2, w / 2 + 6, h / 2 + 1, 0x88F2EDE0);
        g.fill(w / 2, h / 2 - 5, w / 2 + 1, h / 2 + 6, 0x88F2EDE0);
        // voyant d'enregistrement qui bat
        boolean on = ((now / 600_000_000L) & 1L) == 0L;
        if (on) g.fill(m + 4, m + 6, m + 10, m + 12, Fx.BLOOD_BRIGHT);
        g.drawString(f, selfie ? Tr.get("teamrewind.phone.cam.selfie") : Tr.get("teamrewind.phone.cam.rear"), m + 14, m + 5, 0xFFF2EDE0, false);
        String z = "x" + String.format(java.util.Locale.ROOT, "%.1f", zoom);
        g.drawString(f, z, w - m - 4 - f.width(z), m + 5, 0xFFF2EDE0, false);
        if (now - savedAt < 2_000_000_000L) {
            String ok = "✔ " + Tr.get("teamrewind.phone.cam.saved");
            g.drawCenteredString(f, ok, w / 2, h - m - 26, Ui.GREEN);
        }
        if (now < hintUntil || (now - lastShot) < 400_000_000L) {
            String hint = Tr.get("teamrewind.phone.cam.hint");
            g.drawCenteredString(f, hint, w / 2, h - m - 14, 0xCCF2EDE0);
        }
        // flash blanc
        double fl = (now - flashAt) / 260_000_000.0;
        if (fl >= 0.0 && fl < 0.9) g.fill(0, 0, w, h, Ui.alpha(0xFFFFFFFF, 0.7 * (1.0 - fl)));
    }
}
