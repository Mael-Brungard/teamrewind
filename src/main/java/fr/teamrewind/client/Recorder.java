package fr.teamrewind.client;

import fr.teamrewind.Config;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Enregistreur "etat" cote client : a chaque tick, il photographie les entites autour du joueur
 * (position, rotation, donnees synchronisees, equipement, animations) dans un buffer circulaire.
 * Ce n'est pas un enregistrement de paquets (comme ReplayMod) : le replay est rejoue avec des
 * entites fantomes (voir ReplayPlayer).
 */
public final class Recorder {
    private Recorder() {}

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private static final ArrayDeque<Frame> BUFFER = new ArrayDeque<>();
    private static final Int2ObjectOpenHashMap<EntityMeta> LIVE = new Int2ObjectOpenHashMap<>();
    private static Frame previous;
    private static Level lastLevel;

    // ------------------------------------------------------------------ donnees

    /** Informations constantes d'une entite (creees une seule fois par entite suivie). */
    public static final class EntityMeta {
        public final int id;
        public final UUID uuid;
        public final EntityType<?> type;
        public final String name;
        public final boolean player;

        EntityMeta(int id, UUID uuid, EntityType<?> type, String name, boolean player) {
            this.id = id;
            this.uuid = uuid;
            this.type = type;
            this.name = name;
            this.player = player;
        }

        static EntityMeta of(Entity e) {
            boolean isPlayer = e instanceof Player;
            String name = isPlayer ? ((Player) e).getGameProfile().getName() : "";
            return new EntityMeta(e.getId(), e.getUUID(), e.getType(), name, isPlayer);
        }
    }

    /** Etat d'une entite a un tick donne. */
    public static final class EntityFrame {
        public final EntityMeta meta;
        public double x;
        public double y;
        public double z;
        public float yRot;
        public float xRot;
        public float headRot;
        public boolean swinging;
        public int swingTime;
        public int hurtTime;
        /** Donnees synchronisees non-par-defaut (pose, flags, sante, objet au sol...). Peut etre null. */
        public List<SynchedEntityData.DataValue<?>> data;
        /** Equipement (6 slots, dans l'ordre de EquipmentSlot.values()). Null si pas une entite vivante. */
        public ItemStack[] equip;

        EntityFrame(EntityMeta meta) {
            this.meta = meta;
        }

        static EntityFrame capture(Entity e, EntityMeta meta, EntityFrame prev) {
            EntityFrame f = new EntityFrame(meta);
            f.x = e.getX();
            f.y = e.getY();
            f.z = e.getZ();
            f.yRot = e.getYRot();
            f.xRot = e.getXRot();
            f.headRot = e.getYRot();

            if (e instanceof LivingEntity le) {
                f.headRot = le.getYHeadRot();
                f.swinging = le.swinging;
                f.swingTime = le.swingTime;
                f.hurtTime = le.hurtTime;

                ItemStack[] eq = new ItemStack[SLOTS.length];
                boolean same = prev != null && prev.equip != null;
                for (int i = 0; i < SLOTS.length; i++) {
                    ItemStack cur = le.getItemBySlot(SLOTS[i]);
                    ItemStack old = (prev != null && prev.equip != null) ? prev.equip[i] : null;
                    if (old != null && ItemStack.matches(old, cur)) {
                        eq[i] = old;
                    } else {
                        eq[i] = cur.copy();
                        same = false;
                    }
                }
                f.equip = same ? prev.equip : eq; // partage le tableau si rien n'a change
            }

            List<SynchedEntityData.DataValue<?>> data = e.getEntityData().getNonDefaultValues();
            if (data != null && prev != null && data.equals(prev.data)) {
                data = prev.data; // meme reference => le lecteur saura qu'il n'y a rien a reappliquer
            }
            f.data = data;
            return f;
        }
    }

    /** Un tick complet : id d'entite -> etat. */
    public static final class Frame {
        public final Int2ObjectOpenHashMap<EntityFrame> entities = new Int2ObjectOpenHashMap<>();
    }

    // ------------------------------------------------------------------ enregistrement

    public static void tick(Minecraft mc) {
        Level level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;

        if (level != lastLevel) { // changement de dimension / nouvelle connexion
            clear();
            lastLevel = level;
        }

        double radius = Config.RECORD_RADIUS.get();
        AABB box = mc.player.getBoundingBox().inflate(radius);
        List<Entity> nearby = level.getEntities((Entity) null, box, e -> true);

        Frame frame = new Frame();
        for (Entity e : nearby) {
            if (!shouldRecord(e)) continue;

            EntityMeta meta = LIVE.get(e.getId());
            if (meta == null || !meta.uuid.equals(e.getUUID())) {
                meta = EntityMeta.of(e);
                LIVE.put(e.getId(), meta);
            }
            EntityFrame prev = previous != null ? previous.entities.get(e.getId()) : null;
            frame.entities.put(e.getId(), EntityFrame.capture(e, meta, prev));
        }

        // On oublie les entites qui ne sont plus la (les frames deja stockees gardent leurs references).
        ObjectIterator<Int2ObjectMap.Entry<EntityMeta>> it = LIVE.int2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            if (!frame.entities.containsKey(it.next().getIntKey())) it.remove();
        }

        BUFFER.addLast(frame);
        previous = frame;

        int max = Math.max(20, Config.BUFFER_SECONDS.get() * 20);
        while (BUFFER.size() > max) BUFFER.pollFirst();
    }

    private static boolean shouldRecord(Entity e) {
        if (e.isRemoved()) return false;
        if (e.getId() >= ReplayPlayer.GHOST_BASE) return false;
        return !(e instanceof HangingEntity
                || e instanceof FallingBlockEntity // le bloc n'est pas dans les donnees synchronisees
                || e instanceof FishingHook
                || e instanceof LightningBolt
                || e instanceof Display
                || e instanceof Interaction);
    }

    /** Copie du buffer actuel (du plus ancien au plus recent). */
    public static List<Frame> snapshot() {
        return new ArrayList<>(BUFFER);
    }

    public static void clear() {
        BUFFER.clear();
        LIVE.clear();
        previous = null;
        lastLevel = null;
    }
}
