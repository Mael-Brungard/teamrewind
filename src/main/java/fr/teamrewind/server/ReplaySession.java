package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.replay.ReplayData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Le replay partage : le serveur encode l'enregistrement une fois, l'envoie a tous les joueurs,
 * puis tient l'HORLOGE UNIQUE (position, lecture/pause, vitesse). Chaque client rejoue la meme video
 * a la meme position ; n'importe quel joueur peut agir sur l'horloge, tout le monde suit.
 *
 * L'horloge est exprimee en ticks de replay (1 tick = 1 tick de jeu enregistre = 50 ms a vitesse 1).
 * Les clients extrapolent entre deux messages ; le serveur renvoie l'etat a chaque action et toutes les 2 s.
 */
public final class ReplaySession {
    private ReplaySession() {}

    private static final int CHUNK_SIZE = 30_000;
    private static final int MIN_FRAMES = 2;
    /** Delai avant le debut de la lecture, pour laisser le temps a tous les clients de decoder le replay. */
    private static final int START_DELAY_TICKS = 100;
    private static final long TICK_NANOS = 50_000_000L;

    private static boolean active;
    private static Packets.TeamDeathMsg header;
    private static List<byte[]> chunks = List.of();
    private static int length; // nombre de ticks du replay = frames - 1

    private static boolean playing;
    private static double speed = 1.0;
    private static double anchorPos;
    private static long anchorNanos;
    private static long endedAtNanos;
    private static int pendingStart;
    private static int tickCounter;

    public static boolean isActive() {
        return active;
    }

    public static void clear() {
        active = false;
        header = null;
        chunks = List.of();
        length = 0;
        playing = false;
        speed = 1.0;
        anchorPos = 0.0;
        endedAtNanos = 0L;
        pendingStart = 0;
        tickCounter = 0;
    }

    // ------------------------------------------------------------------ creation

    /** Encode le replay, l'envoie a tous les joueurs (avec l'annonce de la mort) et arme l'horloge. */
    public static void start(MinecraftServer server, ServerPlayer victim, Component message, List<ReplayData.Frame> recorded,
                             boolean victory) {
        clear();

        String dim = victim.level().dimension().location().toString();
        List<ReplayData.Frame> frames = recorded;
        byte[] data = null;
        if (frames.size() >= MIN_FRAMES) {
            try {
                int cap = Config.MAX_REPLAY_KILOBYTES.get() * 1024;
                data = ReplayData.encode(frames, dim);
                while (data.length > cap && frames.size() > 40) {
                    frames = frames.subList(frames.size() / 4, frames.size()); // on raccourcit le debut
                    data = ReplayData.encode(frames, dim);
                }
                TeamRewind.LOGGER.info("[Team Rewind] Replay : {} images, {} Ko.", frames.size(), data.length / 1024);
            } catch (IOException | RuntimeException ex) {
                TeamRewind.LOGGER.error("[Team Rewind] Encodage du replay impossible : {}", ex.toString());
                data = null;
            }
        }

        List<byte[]> parts = new ArrayList<>();
        if (data != null) {
            for (int off = 0; off < data.length; off += CHUNK_SIZE) {
                parts.add(Arrays.copyOfRange(data, off, Math.min(data.length, off + CHUNK_SIZE)));
            }
        }
        chunks = parts;
        header = new Packets.TeamDeathMsg(victim.getUUID(), victim.getGameProfile().getName(), message,
                victim.getX(), victim.getY(), victim.getZ(),
                data == null ? 0 : frames.size(), parts.size(), data == null ? 0 : data.length, victory);

        if (data != null) {
            active = true;
            length = frames.size() - 1;
            playing = false;
            speed = 1.0;
            anchorPos = 0.0;
            anchorNanos = System.nanoTime();
            pendingStart = START_DELAY_TICKS;
        }

        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTo(p);
    }

    /** Annonce + morceaux + etat courant : aussi utilise pour un joueur qui arrive en plein replay. */
    public static void sendTo(ServerPlayer p) {
        if (header == null) return;
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), header);
        for (int i = 0; i < chunks.size(); i++) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.ReplayChunkMsg(i, chunks.get(i)));
        }
        if (active) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), stateMsg(System.nanoTime(), ""));
        }
    }

    // ------------------------------------------------------------------ horloge

    private static double position(long now) {
        double p = anchorPos;
        if (playing) p += (now - anchorNanos) / (double) TICK_NANOS * speed;
        return Math.max(0.0, Math.min(p, length));
    }

    private static Packets.ReplayStateMsg stateMsg(long now, String by) {
        return new Packets.ReplayStateMsg((float) position(now), playing, (float) speed, by);
    }

    private static void broadcast(String by) {
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), stateMsg(System.nanoTime(), by));
    }

    /** A appeler a chaque tick serveur pendant DEAD et RESTARTING. */
    public static void tick() {
        if (!active) return;
        long now = System.nanoTime();

        if (pendingStart > 0 && --pendingStart == 0) {
            anchorPos = position(now);
            anchorNanos = now;
            playing = true;
            broadcast("");
            return;
        }

        if (playing && position(now) >= length) {
            if (endedAtNanos == 0L) {
                endedAtNanos = now;
            } else if (now - endedAtNanos >= Config.END_HOLD_SECONDS.get() * 1_000_000_000L) {
                anchorPos = 0.0; // le replay reboucle tout seul
                anchorNanos = now;
                endedAtNanos = 0L;
                broadcast("");
            }
        } else {
            endedAtNanos = 0L;
        }

        if (playing && ++tickCounter % 40 == 0) broadcast(""); // corrige la derive des clients
    }

    /** Action d'un joueur sur l'horloge partagee. */
    public static void handle(ServerPlayer sender, int action, float value) {
        RewindPhase phase = RewindServer.phase();
        if (!active || (phase != RewindPhase.DEAD && phase != RewindPhase.RESTARTING)) return;
        if (Float.isNaN(value) || Float.isInfinite(value)) return;

        long now = System.nanoTime();
        double pos = position(now);
        switch (action) {
            case Packets.ReplayControlMsg.PLAY_PAUSE -> {
                boolean play = value >= 0.5F;
                if (play && pos >= length) pos = 0.0;
                anchorPos = pos;
                anchorNanos = now;
                playing = play;
            }
            case Packets.ReplayControlMsg.SEEK -> {
                anchorPos = Math.max(0.0, Math.min(value, length));
                anchorNanos = now;
            }
            case Packets.ReplayControlMsg.SPEED -> {
                anchorPos = pos;
                anchorNanos = now;
                speed = Math.max(0.1, Math.min(value, 4.0));
            }
            case Packets.ReplayControlMsg.RESTART -> {
                anchorPos = 0.0;
                anchorNanos = now;
                playing = true;
            }
            default -> {
                return;
            }
        }
        pendingStart = 0;
        endedAtNanos = 0L;
        broadcast(sender.getGameProfile().getName());
    }
}
