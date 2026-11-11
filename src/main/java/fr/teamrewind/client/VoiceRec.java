package fr.teamrewind.client;

import fr.teamrewind.TeamRewind;
import fr.teamrewind.phone.PhoneProto;
import java.io.ByteArrayOutputStream;
import java.nio.ShortBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;

/**
 * Messages vocaux : enregistrement au micro (capture OpenAL, 8 kHz mono 16 bits) et lecture locale. Les messages sont
 * envoyes bruts au serveur, qui les range ; les destinataires les telechargent au moment de les ecouter.
 */
final class VoiceRec {
    private VoiceRec() {}

    static final int RATE = 8000;

    // ---- enregistrement
    private static long device;
    private static boolean recording;
    private static ByteArrayOutputStream pcm = new ByteArrayOutputStream();
    private static float level;
    private static boolean full;

    // ---- lecture
    private static final Map<Long, short[]> CACHE = new HashMap<>();
    private static final Map<Long, byte[]> DOWN = new HashMap<>();
    private static final Map<Long, Integer> GOT = new HashMap<>();
    private static long wantPlay;
    private static long playingId;
    private static int source;
    private static int buffer;
    private static int playingSamples;

    static boolean isRecording() {
        return recording;
    }

    static double seconds() {
        return pcm.size() / (RATE * 2.0);
    }

    static float level() {
        return level;
    }

    /** Le plafond de duree a ete atteint : l'ecran doit envoyer le message. */
    static boolean isFull() {
        return full;
    }

    static boolean start() {
        if (recording) return true;
        try {
            device = ALC11.alcCaptureOpenDevice((CharSequence) null, RATE, AL10.AL_FORMAT_MONO16, RATE);
            if (device == 0L) return false;
            ALC11.alcCaptureStart(device);
            pcm = new ByteArrayOutputStream();
            recording = true;
            full = false;
            level = 0.0F;
            return true;
        } catch (RuntimeException | LinkageError ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Micro indisponible pour le vocal : {}", ex.toString());
            closeDevice();
            return false;
        }
    }

    /** Arrete et rend les octets enregistres (16 bits little-endian). */
    static byte[] stop() {
        if (!recording) return new byte[0];
        drain();
        recording = false;
        closeDevice();
        return pcm.toByteArray();
    }

    static void cancel() {
        if (!recording) return;
        recording = false;
        closeDevice();
        pcm = new ByteArrayOutputStream();
    }

    private static void closeDevice() {
        try {
            if (device != 0L) {
                ALC11.alcCaptureStop(device);
                ALC11.alcCaptureCloseDevice(device);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // rien de plus a faire
        }
        device = 0L;
    }

    private static void drain() {
        if (device == 0L) return;
        int avail = ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES);
        if (avail <= 0) return;
        int maxBytes = ClientPhone.voiceMax * RATE * 2;
        int take = Math.min(avail, Math.max(0, (maxBytes - pcm.size()) / 2));
        if (take > 0) {
            ShortBuffer buf = BufferUtils.createShortBuffer(take);
            ALC11.alcCaptureSamples(device, buf, take);
            int peak = 0;
            for (int i = 0; i < take; i++) {
                short s = buf.get(i);
                pcm.write(s & 0xFF);
                pcm.write((s >> 8) & 0xFF);
                peak = Math.max(peak, Math.abs((int) s));
            }
            level = Math.min(1.0F, peak / 20000.0F);
        }
        if (take < avail || pcm.size() >= maxBytes) full = true;
    }

    // ------------------------------------------------------------------ lecture

    static boolean isPlaying(long id) {
        return playingId == id && source != 0;
    }

    /** Position de lecture en secondes (0 si ce vocal ne joue pas). */
    static float position(long id) {
        if (!isPlaying(id)) return 0.0F;
        try {
            return AL10.alGetSourcef(source, AL11.AL_SEC_OFFSET);
        } catch (RuntimeException ex) {
            return 0.0F;
        }
    }

    static boolean isLoading(long id) {
        return wantPlay == id && !CACHE.containsKey(id);
    }

    static void toggle(long id) {
        if (isPlaying(id)) {
            stopPlayback();
            return;
        }
        stopPlayback();
        short[] data = CACHE.get(id);
        if (data != null) {
            startPlayback(id, data);
        } else {
            wantPlay = id;
            if (!DOWN.containsKey(id)) ClientPhone.send(PhoneProto.C_VOICE_GET, b -> b.writeLong(id));
        }
    }

    static void onData(FriendlyByteBuf in) {
        long id = in.readLong();
        in.readVarInt();
        in.readVarInt();
        int total = in.readVarInt();
        int off = in.readVarInt();
        byte[] part = in.readByteArray(70_000);
        if (total <= 0 || total > 4_000_000) return;
        byte[] buf = DOWN.computeIfAbsent(id, k -> new byte[total]);
        if (off < 0 || off + part.length > buf.length) return;
        System.arraycopy(part, 0, buf, off, part.length);
        int got = GOT.merge(id, part.length, Integer::sum);
        if (got >= buf.length) {
            DOWN.remove(id);
            GOT.remove(id);
            short[] samples = new short[buf.length / 2];
            for (int i = 0; i < samples.length; i++) samples[i] = (short) ((buf[2 * i] & 0xFF) | (buf[2 * i + 1] << 8));
            CACHE.put(id, samples);
            if (wantPlay == id) {
                wantPlay = 0;
                startPlayback(id, samples);
            }
            PhoneScreen.refresh();
        }
    }

    private static void startPlayback(long id, short[] data) {
        try {
            ShortBuffer sb = BufferUtils.createShortBuffer(data.length);
            sb.put(data).flip();
            buffer = AL10.alGenBuffers();
            AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, sb, RATE);
            source = AL10.alGenSources();
            AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSourcef(source, AL10.AL_GAIN, 1.0F);
            AL10.alSourcePlay(source);
            playingId = id;
            playingSamples = data.length;
        } catch (RuntimeException | LinkageError ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Lecture du vocal impossible : {}", ex.toString());
            stopPlayback();
        }
    }

    static void stopPlayback() {
        try {
            if (source != 0) {
                AL10.alSourceStop(source);
                AL10.alDeleteSources(source);
            }
            if (buffer != 0) AL10.alDeleteBuffers(buffer);
        } catch (RuntimeException | LinkageError ignored) {
            // rien de plus a faire
        }
        source = 0;
        buffer = 0;
        playingId = 0;
        playingSamples = 0;
    }

    /** A chaque tick : vide la capture, ferme la lecture terminee. */
    static void tick() {
        if (recording) drain();
        if (source != 0) {
            try {
                if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                    stopPlayback();
                    PhoneScreen.refresh();
                }
            } catch (RuntimeException ex) {
                stopPlayback();
            }
        }
    }

    static void reset() {
        cancel();
        stopPlayback();
        CACHE.clear();
        DOWN.clear();
        GOT.clear();
        wantPlay = 0;
    }
}
