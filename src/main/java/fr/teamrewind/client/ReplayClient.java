package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.replay.ReplayData;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Cote client du replay partage : reassemble les morceaux envoyes par le serveur, puis suit l'horloge
 * commune (position, lecture/pause, vitesse). Toutes les actions de l'utilisateur passent par le serveur,
 * qui les diffuse a tout le monde ; on applique aussi l'effet en local tout de suite pour que ca reste reactif.
 */
public final class ReplayClient {
    private ReplayClient() {}

    private static final double TICK_NANOS = 50_000_000.0;
    private static final long SEND_INTERVAL_NANOS = 80_000_000L;

    // ---- reception
    private static byte[][] parts = new byte[0][];
    private static int received;
    private static boolean loading;
    private static boolean ready;
    private static boolean failed;
    private static boolean noReplay;

    // ---- horloge
    private static int length;
    private static boolean haveState;
    private static boolean playing;
    private static double speed = 1.0;
    private static double basePos;
    private static long baseNanos;
    private static boolean jump;

    // ---- glissement sur la timeline
    private static boolean scrubbing;
    private static double scrubPos;
    private static long lastSend;

    // ---- notification "X a mis en pause..."
    private static Component toast;
    private static long toastUntil;

    // ================================================================== etat

    public static boolean isLoading() {
        return loading;
    }

    public static boolean isReady() {
        return ready;
    }

    public static boolean noReplay() {
        return noReplay || failed;
    }

    public static int loadPercent() {
        return parts.length == 0 ? 0 : received * 100 / parts.length;
    }

    /** Duree du replay en ticks. */
    public static int length() {
        return length;
    }

    public static boolean isPlaying() {
        return playing;
    }

    public static double speed() {
        return speed;
    }

    /** Position courante sur la timeline commune (ticks), 0..length. */
    public static double position() {
        if (!ready || !haveState) return 0.0;
        if (scrubbing) return scrubPos;
        double p = basePos;
        if (playing) p += (System.nanoTime() - baseNanos) / TICK_NANOS * speed;
        return Mth.clamp(p, 0.0, length);
    }

    /** Vrai (une seule fois) si la position a saute depuis le dernier appel : les fantomes doivent etre replaces. */
    public static boolean consumeJump() {
        boolean j = jump;
        jump = false;
        return j;
    }

    public static Component toast() {
        return System.nanoTime() < toastUntil ? toast : null;
    }

    public static void reset() {
        parts = new byte[0][];
        received = 0;
        loading = false;
        ready = false;
        failed = false;
        noReplay = false;
        length = 0;
        haveState = false;
        playing = false;
        speed = 1.0;
        basePos = 0.0;
        jump = false;
        scrubbing = false;
        toast = null;
        toastUntil = 0L;
    }

    // ================================================================== reception

    public static void begin(Packets.TeamDeathMsg msg) {
        reset();
        if (msg.chunks() <= 0) {
            noReplay = true;
            return;
        }
        parts = new byte[msg.chunks()][];
        loading = true;
    }

    public static void onChunk(Packets.ReplayChunkMsg msg) {
        if (!loading || msg.index() < 0 || msg.index() >= parts.length || parts[msg.index()] != null) return;
        parts[msg.index()] = msg.data();
        if (++received < parts.length) return;

        loading = false;
        try {
            int total = 0;
            for (byte[] p : parts) total += p.length;
            byte[] all = new byte[total];
            int off = 0;
            for (byte[] p : parts) {
                System.arraycopy(p, 0, all, off, p.length);
                off += p.length;
            }
            List<ReplayData.Frame> frames = ReplayData.decode(all);
            if (frames.size() < 2) {
                noReplay = true;
                return;
            }
            length = frames.size() - 1;
            ready = true;
            ReplayPlayer.start(frames);
        } catch (IOException | RuntimeException ex) {
            failed = true;
            TeamRewind.LOGGER.error("[Team Rewind] Replay illisible : {}", ex.toString());
        } finally {
            parts = new byte[0][];
            received = 0;
        }
    }

    public static void onState(Packets.ReplayStateMsg msg) {
        if (!ready) return;
        double predicted = position();
        boolean wasPlaying = playing;
        double wasSpeed = speed;

        playing = msg.playing();
        speed = msg.speed();
        if (!scrubbing) { // pendant qu'on glisse nous-memes, on garde notre position (le serveur nous la rendra apres)
            basePos = Mth.clamp(msg.position(), 0.0F, length);
            baseNanos = System.nanoTime();
            if (Math.abs(predicted - basePos) > 3.0) jump = true;
        }
        haveState = true;

        Minecraft mc = Minecraft.getInstance();
        String by = msg.by();
        if (by.isEmpty() || (mc.player != null && by.equals(mc.player.getGameProfile().getName()))) return;
        if (playing != wasPlaying) {
            say(Component.translatable(playing ? "teamrewind.toast.play" : "teamrewind.toast.pause", by));
        } else if (Math.abs(speed - wasSpeed) > 0.001) {
            say(Component.translatable("teamrewind.toast.speed", by, Ui.speed(speed)));
        } else if (Math.abs(predicted - basePos) > 3.0) {
            say(Component.translatable("teamrewind.toast.seek", by, Ui.time(basePos)));
        }
    }

    private static void say(Component c) {
        toast = c;
        toastUntil = System.nanoTime() + 3_000_000_000L;
    }

    // ================================================================== actions de l'utilisateur

    private static void send(int action, float value) {
        Net.CHANNEL.sendToServer(new Packets.ReplayControlMsg(action, value));
    }

    private static void rebase(double pos) {
        basePos = Mth.clamp(pos, 0.0, length);
        baseNanos = System.nanoTime();
        jump = true;
    }

    public static void togglePlay() {
        if (!ready) return;
        boolean play = !playing;
        double pos = position();
        if (play && pos >= length) { // fin atteinte : on repart du debut
            pos = 0.0;
            jump = true;
        }
        basePos = pos;
        baseNanos = System.nanoTime();
        playing = play;
        send(Packets.ReplayControlMsg.PLAY_PAUSE, play ? 1.0F : 0.0F);
    }

    public static void restart() {
        if (!ready) return;
        rebase(0.0);
        playing = true;
        send(Packets.ReplayControlMsg.RESTART, 0.0F);
    }

    public static void setSpeed(double s) {
        if (!ready) return;
        basePos = position();
        baseNanos = System.nanoTime();
        speed = s;
        send(Packets.ReplayControlMsg.SPEED, (float) s);
    }

    public static void cycleSpeed() {
        double[] all = Ui.SPEEDS;
        int next = 0;
        for (int i = 0; i < all.length; i++) {
            if (Math.abs(all[i] - speed) < 0.01) next = (i + 1) % all.length;
        }
        setSpeed(all[next]);
    }

    public static void seekBy(double ticks) {
        if (!ready) return;
        double pos = Mth.clamp(position() + ticks, 0.0, length);
        rebase(pos);
        send(Packets.ReplayControlMsg.SEEK, (float) pos);
    }

    public static void beginScrub(double pos) {
        if (!ready) return;
        scrubPos = position(); // point de depart : le saut vers la souris force le replacement des fantomes
        scrubbing = true;
        lastSend = 0L;
        scrubTo(pos);
    }

    public static void scrubTo(double pos) {
        if (!scrubbing) return;
        double p = Mth.clamp(pos, 0.0, length);
        if (Math.abs(p - scrubPos) > 0.01) jump = true;
        scrubPos = p;
        sendScrub();
    }

    public static void endScrub(double pos) {
        if (!scrubbing) return;
        double p = Mth.clamp(pos, 0.0, length);
        scrubbing = false;
        rebase(p);
        send(Packets.ReplayControlMsg.SEEK, (float) p);
    }

    /** Ecran ferme en plein glissement : on rend la main a l'horloge. */
    public static void cancelScrub() {
        if (!scrubbing) return;
        scrubbing = false;
        rebase(scrubPos);
        send(Packets.ReplayControlMsg.SEEK, (float) scrubPos);
    }

    private static void sendScrub() {
        long now = System.nanoTime();
        if (now - lastSend < SEND_INTERVAL_NANOS) return;
        lastSend = now;
        send(Packets.ReplayControlMsg.SEEK, (float) scrubPos);
    }

    public static boolean isScrubbing() {
        return scrubbing;
    }

    /** Vote pour recommencer (touche ou bouton). */
    public static void vote() {
        if (ClientState.phase == RewindPhase.DEAD && !ClientState.voted) {
            ClientState.voted = true;
            Net.CHANNEL.sendToServer(new Packets.VoteMsg());
        }
    }
}
