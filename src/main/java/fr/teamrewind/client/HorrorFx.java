package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.RunRecord;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Les effets d'ambiance pendant la partie : sang qui gicle a chaque coup, vignette et battements de coeur
 * quand la vie de l'equipe est basse, tremblements de camera, et les frayeurs envoyees par le serveur
 * (lumiere qui vacille, neige, yeux dans le noir, chuchotements, jumpscare).
 * Tout est desactivable : options dans config/teamrewind-client.toml, section [fx].
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HorrorFx {
    private HorrorFx() {}

    private record Splat(int idx, float nx, float ny, int size, float rot, long born, long life) {}

    private static final List<Splat> SPLATS = new ArrayList<>();
    private static final int WHISPERS = 10;

    /**
     * Les effets de vie basse (battements, vignette qui pulse, souffle) ne durent pas : la vie ne remonte qu'avec des
     * pommes dorees ou des potions, donc elle peut rester basse longtemps. Ils se rallument a pleine force quand la vie
     * passe sous le seuil ou apres un coup, restent {@code lowHealthEffectSeconds} secondes, puis s'estompent
     * en {@link #LOW_FADE_SECONDS} secondes. Il ne reste alors qu'un filet rouge discret et muet.
     */
    private static final double LOW_FADE_SECONDS = 2.5;
    private static final float LOW_RESIDUAL = 0.14F;

    private static float shake;
    private static float low;
    private static float lastTarget;
    private static boolean hitPending;
    private static long arousedAt;
    private static long nextBeatAt;
    private static long lastBeatAt;
    private static long nextBreathAt;

    private static long flickerAt;
    private static long staticAt;
    private static long eyesAt;
    private static long whisperAt;
    private static float eyesX;
    private static float eyesY;
    private static int whisperIndex;

    public static void reset() {
        SPLATS.clear();
        shake = 0.0F;
        low = 0.0F;
        lastTarget = 0.0F;
        hitPending = false;
        arousedAt = 0L;
        flickerAt = 0L;
        staticAt = 0L;
        eyesAt = 0L;
        whisperAt = 0L;
    }

    // ------------------------------------------------------------------ declencheurs

    /** L'equipe vient d'encaisser {@code amount} PV : sang a l'ecran, secousse, petit "thump". */
    static void onDamage(float amount) {
        if (ClientState.phase != RewindPhase.PLAYING || Fx.calm()) return;
        long now = System.nanoTime();
        if (Config.BLOOD_OVERLAY.get()) {
            int n = amount >= 5.0F ? 3 : amount >= 2.0F ? 2 : 1;
            for (int i = 0; i < n; i++) {
                float nx = (float) Math.random();
                float ny = (float) Math.random();
                if (Math.random() < 0.6) { // plutot vers les bords
                    nx = nx < 0.5F ? nx * 0.35F : 1.0F - (1.0F - nx) * 0.35F;
                }
                SPLATS.add(new Splat((int) (Math.random() * 8), nx, ny, 80 + (int) (Math.random() * 120),
                        (float) (Math.random() * 360.0), now, 5_500_000_000L + (long) (Math.random() * 2_500_000_000L)));
            }
            while (SPLATS.size() > 14) SPLATS.remove(0);
        }
        if (Config.SCREEN_SHAKE.get()) shake = Math.min(1.0F, shake + 0.22F + amount / 9.0F);
        UiSound.play(ModSounds.AMB_HEARTBEAT, 0.45F, 1.5F);
        hitPending = true; // si la vie est basse apres ce coup, les effets de vie basse se rallument (voir onClientTick)
    }

    /** Petite secousse de camera (le Directeur qui s'enerve). Respecte les options d'accessibilite. */
    static void bump(float amount) {
        if (Fx.calm() || !Config.SCREEN_SHAKE.get()) return;
        shake = Math.min(1.0F, shake + amount);
    }

    /** Frayeur envoyee par le serveur. */
    public static void scare(Packets.ScareMsg msg) {
        long now = System.nanoTime();
        switch (msg.type()) {
            case Packets.ScareMsg.FLICKER -> {
                flickerAt = now;
                UiSound.play(ModSounds.UI_GLITCH, 0.5F, UiSound.jitter(0.1F));
            }
            case Packets.ScareMsg.STATIC -> {
                staticAt = now;
                UiSound.play(ModSounds.UI_STATIC, 0.7F, UiSound.jitter(0.05F));
            }
            case Packets.ScareMsg.EYES -> {
                eyesAt = now;
                eyesX = Math.random() < 0.5 ? 0.12F + (float) Math.random() * 0.14F : 0.74F + (float) Math.random() * 0.14F;
                eyesY = 0.30F + (float) Math.random() * 0.4F;
                UiSound.play(ModSounds.AMB_WHISPER, 0.35F, UiSound.jitter(0.1F));
            }
            case Packets.ScareMsg.JUMP -> Jumpscare.trigger();
            case Packets.ScareMsg.WHISPER -> {
                whisperAt = now;
                whisperIndex = Math.floorMod(msg.param(), WHISPERS);
                UiSound.play(ModSounds.AMB_WHISPER, 0.6F, UiSound.jitter(0.05F));
            }
            case Packets.ScareMsg.SHAKE -> {
                if (!Fx.calm() && Config.SCREEN_SHAKE.get()) shake = 1.0F;
                UiSound.play(ModSounds.WORLD_RUMBLE, 0.45F, 1.0F);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ tick : vie basse et battements

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        shake *= 0.9F;
        if (shake < 0.01F) shake = 0.0F;

        float target = 0.0F;
        RunRecord r = ClientStats.current;
        if (mc.player != null && mc.level != null && ClientState.phase == RewindPhase.PLAYING
                && r != null && r.hpMax > 0.0F && mc.player.isAlive() && !mc.player.isSpectator()) {
            float frac = r.hp / r.hpMax;
            target = Math.max(0.0F, Math.min(1.0F, (0.45F - frac) / 0.30F));
        }
        long now = System.nanoTime();
        // Rallumage : la vie vient de passer sous le seuil, ou l'equipe vient de prendre un coup alors qu'elle est basse.
        if (target > 0.05F && (lastTarget <= 0.05F || hitPending)) arousedAt = now;
        hitPending = false;
        lastTarget = target;

        low += (target - low) * 0.08F;
        if (low < 0.01F) {
            low = 0.0F;
            return;
        }

        float k = lowFxStrength(now);
        if (!Config.LOW_HEALTH_FX.get() || k <= 0.02F) return;
        if (now >= nextBeatAt) {
            UiSound.play(ModSounds.AMB_HEARTBEAT, (float) (Config.HEARTBEAT_VOLUME.get() * (0.4 + 0.6 * low) * k),
                    0.9F + 0.2F * low * k);
            lastBeatAt = now;
            // le coeur se calme en meme temps que les effets : battements de plus en plus espaces
            nextBeatAt = now + (long) ((1.30 - 0.75 * low * k + 1.4 * (1.0F - k)) * 1.0e9);
        }
        if (low > 0.6F && k > 0.6F && now >= nextBreathAt) {
            UiSound.play(ModSounds.AMB_BREATH, (float) (Config.HEARTBEAT_VOLUME.get() * 0.7 * k), 1.0F);
            nextBreathAt = now + 7_000_000_000L;
        }
    }

    /** 1 = pleine intensite (juste apres un coup / le passage sous le seuil), 0 = calme complet. Les sons suivent cette valeur. */
    private static float lowFxStrength(long now) {
        if (arousedAt == 0L) return 0.0F;
        double hold = Config.LOW_HEALTH_FX_SECONDS.get();
        double since = (now - arousedAt) / 1.0e9;
        if (since <= hold) return 1.0F;
        double f = (since - hold) / LOW_FADE_SECONDS;
        if (f >= 1.0) return 0.0F;
        return (float) (1.0 - f * f * (3.0 - 2.0 * f)); // descente douce
    }

    /** Secousse de camera. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (shake <= 0.01F || Fx.calm() || !Config.SCREEN_SHAKE.get() || ClientState.phase != RewindPhase.PLAYING) return;
        double t = Fx.now();
        e.setRoll(e.getRoll() + (float) (Math.sin(t * 43.0) * shake * 2.4));
        e.setPitch(e.getPitch() + (float) (Math.sin(t * 57.0 + 1.0) * shake * 0.8));
        e.setYaw(e.getYaw() + (float) (Math.sin(t * 51.0 + 2.0) * shake * 0.8));
    }

    // ------------------------------------------------------------------ rendu (appele par HudOverlay)

    static void render(GuiGraphics g, Font f, int w, int h) {
        long now = System.nanoTime();
        renderSplats(g, w, h, now);
        renderLowHealth(g, w, h, now);
        renderScares(g, f, w, h, now);
        Jumpscare.render(g, f, w, h);
    }

    private static void renderSplats(GuiGraphics g, int w, int h, long now) {
        if (SPLATS.isEmpty()) return;
        SPLATS.removeIf(s -> now - s.born() > s.life());
        for (Splat s : SPLATS) {
            double age = (now - s.born()) / (double) s.life();
            double a = age < 0.06 ? age / 0.06 : age > 0.55 ? 1.0 - (age - 0.55) / 0.45 : 1.0;
            int slide = (int) (age * age * 46.0); // le sang coule lentement vers le bas
            Fx.splat(g, s.idx(), (int) (s.nx() * w), (int) (s.ny() * h) + slide, s.size(), s.rot(), (float) (0.88 * a));
        }
    }

    private static void renderLowHealth(GuiGraphics g, int w, int h, long now) {
        if (low <= 0.02F || !Config.LOW_HEALTH_FX.get()) return;
        float k = lowFxStrength(now);
        float vis = LOW_RESIDUAL + (1.0F - LOW_RESIDUAL) * k; // jamais tout a fait nul : un filet rouge rappelle que la vie est basse
        double since = (now - lastBeatAt) / 1.0e9;
        float beat = 0.5F;
        if (!Fx.calm()) {
            double b1 = Math.exp(-since / 0.13);
            double b2 = since > 0.3 ? 0.75 * Math.exp(-(since - 0.3) / 0.13) : 0.0;
            beat = (float) Math.max(b1, b2);
        }
        float a = low * vis * (0.30F + 0.55F * beat * k);
        Fx.vignette(g, w, h, 0.55F, 0.0F, 0.02F, Math.min(0.95F, a * 1.7F));
        Fx.tint(g, w, h, 0x2A2A34, 0.16F * low * k);
    }

    private static void renderScares(GuiGraphics g, Font f, int w, int h, long now) {
        // lumiere qui vacille
        long e = (now - flickerAt) / 1_000_000L;
        if (flickerAt != 0L && e < 900L) {
            float fade = 1.0F - (float) (e * e) / (900.0F * 900.0F);
            float a = Fx.calm() ? 0.35F * fade : (Fx.rnd((int) (e / 45) * 13 + 7) > 0.45F ? 0.92F * fade : 0.0F);
            Fx.tint(g, w, h, 0x000000, a);
        }
        // neige
        e = (now - staticAt) / 1_000_000L;
        if (staticAt != 0L && e < 1100L && !Fx.calm()) {
            float fade = 1.0F - e / 1100.0F;
            Fx.tint(g, w, h, 0x0A0A0A, 0.5F * fade);
            Fx.noise(g, w, h, 0.6F * fade);
            Fx.tracking(g, w, h, fade);
            Fx.scanlines(g, w, h, 0.25F * fade);
        }
        // yeux dans le noir
        e = (now - eyesAt) / 1_000_000L;
        if (eyesAt != 0L && e < 2400L && !Fx.calm()) {
            float a = e < 500L ? e / 500.0F : e > 2000L ? (2400L - e) / 400.0F : 1.0F;
            if (e > 1400L && e < 1520L) a = 0.0F; // un clignement
            drawEyes(g, (int) (eyesX * w), (int) (eyesY * h), a);
        }
        // chuchotement
        e = (now - whisperAt) / 1_000_000L;
        if (whisperAt != 0L && e < 4000L) {
            double a = e < 400L ? e / 400.0 : e > 3300L ? (4000L - e) / 700.0 : 1.0;
            if (a > 0.04) {
                int y = (int) (h * 0.70);
                Component line = Component.translatable("teamrewind.whisper." + whisperIndex);
                Fx.runes(g, f, w / 2 - 110, y - 14, 220, whisperIndex + 3, Ui.alpha(Fx.BLOOD, a * 0.7), 6.0);
                Fx.glitchCentered(g, f, line.getString(), w / 2, y, 1.3F, Ui.alpha(0xFFC9C0D0, a), 0.5F);
            }
        }
    }

    /** Deux fentes rouges qui brillent dans le noir. */
    private static void drawEyes(GuiGraphics g, int cx, int cy, float a) {
        if (a <= 0.02F) return;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        g.pose().scale(2.0F, 2.0F, 1.0F);
        for (int side = -1; side <= 1; side += 2) {
            int x = side * 11 - 4;
            Ui.round(g, x - 6, -8, 20, 16, 7, Ui.alpha(0xFFFF1A1A, 0.10 * a));
            g.fill(x + 1, -2, x + 7, -1, Ui.alpha(0xFFFF2A2A, a));
            g.fill(x, -1, x + 8, 1, Ui.alpha(0xFFFF2A2A, a));
            g.fill(x + 1, 1, x + 7, 2, Ui.alpha(0xFFFF2A2A, a));
            g.fill(x + 3, -1, x + 5, 1, Ui.alpha(0xFFFFE0A0, a));
        }
        g.pose().popPose();
    }
}
