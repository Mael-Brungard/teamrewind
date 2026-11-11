package fr.teamrewind.client;

import com.mojang.blaze3d.platform.NativeImage;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.phone.PhoneProto;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Les photos du telephone : telechargees a la demande depuis le serveur, gardees en memoire sous forme de textures. */
final class PhoneTex {
    private PhoneTex() {}

    private static final int MAX_TEXTURES = 40;
    private static final long TIMEOUT_NANOS = 12_000_000_000L;

    private static final class Tex {
        ResourceLocation rl;
        int w;
        int h;
    }

    private static final class Download {
        byte[] buf;
        int got;
        final long since = System.nanoTime();
    }

    /** Ordre d'acces : la plus ancienne en tete (LinkedHashMap en mode "acces"). */
    private static final Map<Long, Tex> CACHE = new LinkedHashMap<>(64, 0.75F, true);
    private static final Map<Long, Download> DOWN = new HashMap<>();
    private static final Map<Long, Long> FAILED = new HashMap<>();

    /** La texture de la photo, ou null tant qu'elle n'est pas arrivee (la demande part toute seule). */
    @Nullable
    static ResourceLocation get(long id) {
        Tex t = CACHE.get(id);
        if (t != null) return t.rl;
        if (!DOWN.containsKey(id)) {
            Long failed = FAILED.get(id);
            if (failed == null || System.nanoTime() - failed > 30_000_000_000L) {
                FAILED.remove(id);
                DOWN.put(id, new Download());
                ClientPhone.send(PhoneProto.C_PHOTO_GET, b -> b.writeLong(id));
            }
        }
        return null;
    }

    static boolean failed(long id) {
        return FAILED.containsKey(id);
    }

    /** Dimensions connues de la photo (0 si pas encore chargee). */
    static int[] size(long id) {
        Tex t = CACHE.get(id);
        return t == null ? new int[] {0, 0} : new int[] {t.w, t.h};
    }

    static void onData(FriendlyByteBuf in) {
        long id = in.readLong();
        in.readVarInt();
        in.readVarInt();
        int total = in.readVarInt();
        int off = in.readVarInt();
        byte[] part = in.readByteArray(70_000);
        Download d = DOWN.get(id);
        if (d == null || total <= 0 || total > 2_000_000) return;
        if (d.buf == null) d.buf = new byte[total];
        if (off < 0 || off + part.length > d.buf.length) return;
        System.arraycopy(part, 0, d.buf, off, part.length);
        d.got += part.length;
        if (d.got >= d.buf.length) {
            DOWN.remove(id);
            decode(id, d.buf);
        }
    }

    private static void decode(long id, byte[] png) {
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
            Tex t = new Tex();
            t.w = img.getWidth();
            t.h = img.getHeight();
            t.rl = Minecraft.getInstance().getTextureManager().register("teamrewind_phone/p" + id, new DynamicTexture(img));
            CACHE.put(id, t);
            evict();
            PhoneScreen.refresh();
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : photo {} illisible : {}", id, ex.toString());
            FAILED.put(id, System.nanoTime());
        }
    }

    private static void evict() {
        Iterator<Map.Entry<Long, Tex>> it = CACHE.entrySet().iterator();
        while (CACHE.size() > MAX_TEXTURES && it.hasNext()) {
            Map.Entry<Long, Tex> e = it.next();
            Minecraft.getInstance().getTextureManager().release(e.getValue().rl);
            it.remove();
        }
    }

    /** Une photo disparait (supprimee) : on libere sa texture. */
    static void forget(long id) {
        Tex t = CACHE.remove(id);
        if (t != null) Minecraft.getInstance().getTextureManager().release(t.rl);
    }

    /** Appele a chaque tick : abandonne les telechargements qui ne reviennent pas. */
    static void tick() {
        if (DOWN.isEmpty()) return;
        long now = System.nanoTime();
        Iterator<Map.Entry<Long, Download>> it = DOWN.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Download> e = it.next();
            if (now - e.getValue().since > TIMEOUT_NANOS) {
                FAILED.put(e.getKey(), now);
                it.remove();
            }
        }
    }

    static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Tex t : CACHE.values()) mc.getTextureManager().release(t.rl);
        CACHE.clear();
        DOWN.clear();
        FAILED.clear();
    }
}
