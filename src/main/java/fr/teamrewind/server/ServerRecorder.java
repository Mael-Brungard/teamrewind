package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.replay.ReplayData;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Enregistreur "etat" cote serveur : a chaque tick, il photographie les entites autour des joueurs
 * (position, rotation, donnees synchronisees, equipement, animations) dans un buffer circulaire.
 *
 * Comme c'est le serveur qui enregistre, TOUS les joueurs recoivent exactement la meme video,
 * quelle que soit leur distance au lieu de la mort.
 */
public final class ServerRecorder {
    private ServerRecorder() {}

    /** Garde-fou : nombre maximum d'entites photographiees par tick. */
    private static final int MAX_ENTITIES = 600;

    private static final ArrayDeque<ReplayData.Frame> BUFFER = new ArrayDeque<>();
    private static final Int2ObjectOpenHashMap<ReplayData.Meta> LIVE = new Int2ObjectOpenHashMap<>();
    private static ReplayData.Frame previous;

    public static void tick(MinecraftServer server) {
        double radius = Config.RECORD_RADIUS.get();

        // id -> entite : un meme mob proche de deux joueurs n'est photographie qu'une fois.
        Int2ObjectOpenHashMap<Entity> seen = new Int2ObjectOpenHashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer || p.isSpectator()) continue;
            ServerLevel level = p.serverLevel();
            AABB box = p.getBoundingBox().inflate(radius);
            for (Entity e : level.getEntities((Entity) null, box, x -> true)) {
                if (seen.size() >= MAX_ENTITIES) break;
                if (shouldRecord(e)) seen.put(e.getId(), e);
            }
        }

        ReplayData.Frame frame = new ReplayData.Frame();
        for (Entity e : seen.values()) {
            ReplayData.Meta meta = LIVE.get(e.getId());
            if (meta == null || !meta.uuid.equals(e.getUUID())) {
                meta = metaOf(e);
                LIVE.put(e.getId(), meta);
            }
            ReplayData.EntityFrame prev = previous != null ? previous.entities.get(e.getId()) : null;
            if (prev != null && prev.meta != meta) prev = null;
            frame.entities.put(e.getId(), capture(e, meta, prev));
        }

        // On oublie les entites qui ne sont plus la (les frames deja stockees gardent leurs references).
        ObjectIterator<Int2ObjectMap.Entry<ReplayData.Meta>> it = LIVE.int2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            if (!frame.entities.containsKey(it.next().getIntKey())) it.remove();
        }

        BUFFER.addLast(frame);
        previous = frame;

        int max = Math.max(20, Config.REPLAY_SECONDS.get() * 20);
        while (BUFFER.size() > max) BUFFER.pollFirst();
    }

    private static boolean shouldRecord(Entity e) {
        if (e.isRemoved() || e.isSpectator()) return false;
        if (e instanceof FakePlayer) return false;
        return !(e instanceof HangingEntity
                || e instanceof FallingBlockEntity // le bloc n'est pas dans les donnees synchronisees
                || e instanceof FishingHook
                || e instanceof LightningBolt
                || e instanceof Display
                || e instanceof Interaction);
    }

    private static ReplayData.Meta metaOf(Entity e) {
        boolean isPlayer = e instanceof Player;
        String name = isPlayer ? ((Player) e).getGameProfile().getName() : "";
        ReplayData.Meta meta = new ReplayData.Meta(e.getId(), e.getUUID(), e.getType(), name, isPlayer);
        meta.dim = e.level().dimension().location().toString();
        return meta;
    }

    private static ReplayData.EntityFrame capture(Entity e, ReplayData.Meta meta, ReplayData.EntityFrame prev) {
        ReplayData.EntityFrame f = new ReplayData.EntityFrame(meta);
        f.x = e.getX();
        f.y = e.getY();
        f.z = e.getZ();
        f.yRot = e.getYRot();
        f.xRot = e.getXRot();
        f.headRot = e.getYRot();

        if (e instanceof LivingEntity le) {
            f.living = true;
            f.headRot = le.getYHeadRot();
            f.swinging = le.swinging;
            f.swingTime = le.swingTime;
            f.hurtTime = le.hurtTime;

            ItemStack[] eq = new ItemStack[ReplayData.SLOTS.length];
            boolean same = prev != null && prev.equip != null;
            for (int i = 0; i < eq.length; i++) {
                ItemStack cur = le.getItemBySlot(ReplayData.SLOTS[i]);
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
            data = prev.data; // meme reference => l'encodeur ne reecrit rien
        }
        f.data = data;
        return f;
    }

    /** Copie du buffer actuel (du plus ancien au plus recent). */
    public static List<ReplayData.Frame> snapshot() {
        return new ArrayList<>(BUFFER);
    }

    public static void clear() {
        BUFFER.clear();
        LIVE.clear();
        previous = null;
    }
}
