package fr.teamrewind.stats;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** JSON compressé (gzip) : format des messages réseau et des fichiers de l'historique. */
public final class StatsCodec {
    private StatsCodec() {}

    private static final Gson GSON = new Gson();
    private static final int MAX_BYTES = 16 * 1024 * 1024;

    public static String toJson(Object o) {
        return GSON.toJson(o);
    }

    public static <T> T fromJson(String json, Class<T> type) throws IOException {
        try {
            T value = GSON.fromJson(json, type);
            if (value == null) throw new IOException("JSON vide");
            return value;
        } catch (JsonParseException ex) {
            throw new IOException("JSON invalide : " + ex.getMessage(), ex);
        }
    }

    public static byte[] encode(StatsPayload payload) throws IOException {
        byte[] json = GSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream(json.length / 4 + 32);
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(json);
        }
        return out.toByteArray();
    }

    public static StatsPayload decode(byte[] data) throws IOException {
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
            byte[] raw = in.readNBytes(MAX_BYTES + 1);
            if (raw.length > MAX_BYTES) throw new IOException("stats trop volumineuses");
            return fromJson(new String(raw, StandardCharsets.UTF_8), StatsPayload.class);
        }
    }
}
