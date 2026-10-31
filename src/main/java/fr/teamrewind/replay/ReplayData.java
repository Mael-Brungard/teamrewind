package fr.teamrewind.replay;

import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Donnees d'un replay (enregistre cote serveur, rejoue cote client) et leur format reseau.
 *
 * Format : [nb frames][table des entites][frames...], le tout compresse (Deflater).
 * Une frame = un tick de jeu. Equipement et donnees synchronisees ne sont ecrits que lorsqu'ils changent.
 */
public final class ReplayData {
    private ReplayData() {}

    public static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    /** Garde-fou contre un paquet corrompu (taille apres decompression). */
    private static final int MAX_RAW_BYTES = 128 * 1024 * 1024;
    private static final float ANGLE_SCALE = 65536.0F / 360.0F;

    // ------------------------------------------------------------------ donnees

    /** Informations constantes d'une entite. */
    public static final class Meta {
        public final int id;
        public final UUID uuid;
        public final EntityType<?> type;
        public final String name;
        public final boolean player;
        /** Dimension (cote serveur uniquement, jamais transmise). */
        public String dim = "";

        public Meta(int id, UUID uuid, EntityType<?> type, String name, boolean player) {
            this.id = id;
            this.uuid = uuid;
            this.type = type;
            this.name = name;
            this.player = player;
        }
    }

    /** Etat d'une entite a un tick donne. */
    public static final class EntityFrame {
        public final Meta meta;
        public double x;
        public double y;
        public double z;
        public float yRot;
        public float xRot;
        public float headRot;
        public boolean living;
        public boolean swinging;
        public int swingTime;
        public int hurtTime;
        /** Donnees synchronisees non-par-defaut. Meme reference d'une frame a l'autre tant que rien ne change. Peut etre null. */
        public List<SynchedEntityData.DataValue<?>> data;
        /** Equipement (6 slots, ordre de EquipmentSlot.values()). Meme reference tant que rien ne change. Null si pas vivant. */
        public ItemStack[] equip;

        public EntityFrame(Meta meta) {
            this.meta = meta;
        }
    }

    /** Un tick complet : id d'entite -> etat. */
    public static final class Frame {
        public final Int2ObjectOpenHashMap<EntityFrame> entities = new Int2ObjectOpenHashMap<>();
    }

    // ------------------------------------------------------------------ encodage

    private static final int F_SWINGING = 1;
    private static final int F_LIVING = 2;
    private static final int F_EQUIP = 4;
    private static final int F_DATA = 8;

    private static short angle(float degrees) {
        return (short) Math.round(degrees * ANGLE_SCALE);
    }

    private static float unangle(short value) {
        return value / ANGLE_SCALE;
    }

    /** Encode les frames (seulement les entites de la dimension {@code dim}) et compresse. */
    public static byte[] encode(List<Frame> frames, String dim) throws IOException {
        Map<Meta, Integer> index = new LinkedHashMap<>(); // Meta n'a pas d'equals : comparaison par identite
        for (Frame f : frames) {
            for (EntityFrame ef : f.entities.values()) {
                if (dim.equals(ef.meta.dim) && !index.containsKey(ef.meta)) index.put(ef.meta, index.size());
            }
        }

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(1 << 16));
        buf.writeVarInt(frames.size());
        buf.writeVarInt(index.size());
        for (Meta m : index.keySet()) {
            buf.writeVarInt(m.id);
            buf.writeUUID(m.uuid);
            buf.writeResourceLocation(BuiltInRegistries.ENTITY_TYPE.getKey(m.type));
            buf.writeBoolean(m.player);
            buf.writeUtf(m.name, 64);
        }

        Map<Meta, ItemStack[]> lastEquip = new IdentityHashMap<>();
        Map<Meta, List<SynchedEntityData.DataValue<?>>> lastData = new IdentityHashMap<>();

        for (Frame f : frames) {
            int count = 0;
            for (EntityFrame ef : f.entities.values()) {
                if (dim.equals(ef.meta.dim)) count++;
            }
            buf.writeVarInt(count);

            for (EntityFrame ef : f.entities.values()) {
                if (!dim.equals(ef.meta.dim)) continue;

                boolean writeEquip = ef.equip != null && ef.equip != lastEquip.get(ef.meta);
                byte[] dataBytes = null;
                if (ef.data != null && ef.data != lastData.get(ef.meta)) {
                    dataBytes = encodeData(ef.data);
                    lastData.put(ef.meta, ef.data); // en cas d'echec on n'insiste pas a chaque frame
                }

                int flags = 0;
                if (ef.swinging) flags |= F_SWINGING;
                if (ef.living) flags |= F_LIVING;
                if (writeEquip) flags |= F_EQUIP;
                if (dataBytes != null) flags |= F_DATA;

                buf.writeVarInt(index.get(ef.meta));
                buf.writeByte(flags);
                buf.writeDouble(ef.x);
                buf.writeDouble(ef.y);
                buf.writeDouble(ef.z);
                buf.writeShort(angle(ef.yRot));
                buf.writeShort(angle(ef.xRot));
                if (ef.living) {
                    buf.writeShort(angle(ef.headRot));
                    buf.writeVarInt(ef.swingTime);
                    buf.writeVarInt(Math.max(0, ef.hurtTime));
                }
                if (writeEquip) {
                    for (int i = 0; i < SLOTS.length; i++) buf.writeItem(ef.equip[i]);
                    lastEquip.put(ef.meta, ef.equip);
                }
                if (dataBytes != null) buf.writeBytes(dataBytes);
            }
        }

        byte[] raw = new byte[buf.readableBytes()];
        buf.readBytes(raw);
        buf.release();
        return deflate(raw);
    }

    /** Valeurs + octet terminateur 255, comme ClientboundSetEntityDataPacket. Null si un serialiseur est inconnu. */
    private static byte[] encodeData(List<SynchedEntityData.DataValue<?>> values) {
        FriendlyByteBuf tmp = new FriendlyByteBuf(Unpooled.buffer(64));
        try {
            for (SynchedEntityData.DataValue<?> v : values) v.write(tmp);
            tmp.writeByte(255);
            byte[] out = new byte[tmp.readableBytes()];
            tmp.readBytes(out);
            return out;
        } catch (RuntimeException ex) {
            return null;
        } finally {
            tmp.release();
        }
    }

    // ------------------------------------------------------------------ decodage

    public static List<Frame> decode(byte[] compressed) throws IOException {
        byte[] raw = inflate(compressed);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(raw));
        try {
            int frameCount = buf.readVarInt();
            int metaCount = buf.readVarInt();
            if (frameCount < 0 || frameCount > 100_000 || metaCount < 0 || metaCount > 1_000_000) {
                throw new IOException("replay corrompu");
            }

            Meta[] metas = new Meta[metaCount];
            for (int i = 0; i < metaCount; i++) {
                int id = buf.readVarInt();
                UUID uuid = buf.readUUID();
                ResourceLocation typeId = buf.readResourceLocation();
                boolean player = buf.readBoolean();
                String name = buf.readUtf(64);
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId).orElse(null);
                metas[i] = type == null ? null : new Meta(id, uuid, type, name, player);
            }

            ItemStack[][] lastEquip = new ItemStack[metaCount][];
            List<List<SynchedEntityData.DataValue<?>>> lastData = new ArrayList<>(Collections.nCopies(metaCount, null));

            List<Frame> frames = new ArrayList<>(frameCount);
            for (int fi = 0; fi < frameCount; fi++) {
                Frame frame = new Frame();
                int count = buf.readVarInt();
                for (int j = 0; j < count; j++) {
                    int idx = buf.readVarInt();
                    int flags = buf.readUnsignedByte();
                    Meta meta = metas[idx]; // peut etre null (type inconnu) : on lit quand meme pour rester aligne

                    EntityFrame ef = new EntityFrame(meta);
                    ef.swinging = (flags & F_SWINGING) != 0;
                    ef.living = (flags & F_LIVING) != 0;
                    ef.x = buf.readDouble();
                    ef.y = buf.readDouble();
                    ef.z = buf.readDouble();
                    ef.yRot = unangle(buf.readShort());
                    ef.xRot = unangle(buf.readShort());
                    ef.headRot = ef.yRot;
                    if (ef.living) {
                        ef.headRot = unangle(buf.readShort());
                        ef.swingTime = buf.readVarInt();
                        ef.hurtTime = buf.readVarInt();
                    }
                    if ((flags & F_EQUIP) != 0) {
                        ItemStack[] eq = new ItemStack[SLOTS.length];
                        for (int i = 0; i < SLOTS.length; i++) eq[i] = buf.readItem();
                        lastEquip[idx] = eq;
                    }
                    if ((flags & F_DATA) != 0) {
                        List<SynchedEntityData.DataValue<?>> list = new ArrayList<>();
                        int id;
                        while ((id = buf.readUnsignedByte()) != 255) {
                            list.add(SynchedEntityData.DataValue.read(buf, id));
                        }
                        lastData.set(idx, list);
                    }
                    ef.equip = ef.living ? lastEquip[idx] : null;
                    ef.data = lastData.get(idx);

                    if (meta != null) frame.entities.put(meta.id, ef);
                }
                frames.add(frame);
            }
            return frames;
        } catch (RuntimeException ex) { // IndexOutOfBounds, DecoderException...
            throw new IOException("replay illisible : " + ex, ex);
        } finally {
            buf.release();
        }
    }

    // ------------------------------------------------------------------ compression

    private static byte[] deflate(byte[] raw) throws IOException {
        Deflater deflater = new Deflater(4);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 3 + 64);
            try (DeflaterOutputStream dos = new DeflaterOutputStream(out, deflater)) {
                dos.write(raw);
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] inflate(byte[] data) throws IOException {
        try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(data))) {
            byte[] raw = in.readNBytes(MAX_RAW_BYTES + 1);
            if (raw.length > MAX_RAW_BYTES) throw new IOException("replay trop volumineux");
            return raw;
        }
    }
}
