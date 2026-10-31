package fr.teamrewind.client;

import com.mojang.authlib.GameProfile;
import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Lecteur de replay : rejoue les frames du {@link Recorder} avec des entites "fantomes" ajoutees
 * dans le monde client (jamais envoyees au serveur).
 *
 * - interpolation entre frames => ralenti fluide
 * - boucle automatique avec une pause sur la derniere image
 * - cameras : point de vue de chaque joueur enregistre (la victime d'abord), ou camera libre
 */
public final class ReplayPlayer {
    private ReplayPlayer() {}

    /** Les fantomes ont l'id (GHOST_BASE + id d'origine) pour ne jamais entrer en conflit avec le vrai monde. */
    public static final int GHOST_BASE = 1_000_000_000;

    private static final double[] SPEEDS = {1.0, 0.5, 0.25};
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private static final class Ghost {
        final Recorder.EntityMeta meta;
        final Entity entity;
        List<SynchedEntityData.DataValue<?>> lastData;
        ItemStack[] lastEquip;
        /** Derniere position/rotation que NOUS avons imposee (le tick de l'entite peut l'avoir deplacee depuis). */
        double px;
        double py;
        double pz;
        float pYRot;
        float pXRot;

        Ghost(Recorder.EntityMeta meta, Entity entity) {
            this.meta = meta;
            this.entity = entity;
        }
    }

    private static final Map<Integer, Ghost> GHOSTS = new HashMap<>();

    private static List<Recorder.Frame> frames = List.of();
    private static ClientLevel playLevel;
    private static boolean active;
    private static boolean snap;
    private static double cursor;
    private static int speedIndex;
    private static int holdTicks;
    private static Entity cameraEntity; // null = camera libre (le joueur spectateur)
    private static boolean dataErrorLogged;

    // ================================================================== API publique

    public static boolean isActive() {
        return active;
    }

    public static boolean isGhost(Entity e) {
        return e.getId() >= GHOST_BASE;
    }

    public static float progress() {
        return frames.size() <= 1 ? 0.0F : (float) (cursor / (frames.size() - 1));
    }

    public static double speed() {
        return SPEEDS[speedIndex];
    }

    public static Component cameraLabel() {
        if (cameraEntity == null) return Component.translatable("teamrewind.hud.camera_free");
        return cameraEntity.getName();
    }

    public static void start(List<Recorder.Frame> recorded) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || recorded.size() < 2) return;

        frames = recorded;
        playLevel = mc.level;
        active = true;
        speedIndex = 0;
        restart();
        apply(mc, 0.0);
        chooseInitialCamera(mc);
    }

    public static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getCameraEntity() != mc.player) {
            mc.setCameraEntity(mc.player);
        }
        cameraEntity = null;

        ClientLevel level = mc.level;
        if (level != null && level == playLevel) {
            for (Ghost g : GHOSTS.values()) {
                level.removeEntity(g.entity.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        GHOSTS.clear();
        frames = List.of();
        playLevel = null;
        active = false;
        holdTicks = 0;
        cursor = 0.0;
    }

    /** Revient au debut du replay. */
    public static void restart() {
        if (!active) return;
        cursor = 0.0;
        holdTicks = 0;
        snap = true; // pas d'interpolation entre la fin et le debut
    }

    public static void cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.length;
    }

    /** Camera suivante : joueur 1 -> joueur 2 -> ... -> camera libre -> joueur 1. */
    public static void cycleCamera() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        List<Ghost> players = playerGhosts();

        int idx = -1;
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).entity == cameraEntity) idx = i;
        }

        Entity next;
        if (cameraEntity == null) {
            next = players.isEmpty() ? null : players.get(0).entity;
        } else if (idx < 0 || idx + 1 >= players.size()) {
            next = null;
        } else {
            next = players.get(idx + 1).entity;
        }
        setCamera(mc, next);
    }

    // ================================================================== boucle

    public static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != playLevel) { // changement de dimension / deconnexion
            stop();
            return;
        }

        if (cameraEntity != null && cameraEntity.isRemoved()) setCamera(mc, null);

        if (holdTicks > 0) {
            if (--holdTicks == 0) restart();
            return; // on garde la derniere image affichee
        }

        cursor += speed();
        double max = frames.size() - 1;
        if (cursor >= max) {
            cursor = max;
            apply(mc, cursor);
            holdTicks = Config.END_HOLD_TICKS.get();
            if (holdTicks == 0) restart();
            return;
        }
        apply(mc, cursor);
    }

    // ================================================================== application d'une frame

    private static void apply(Minecraft mc, double pos) {
        ClientLevel level = mc.level;
        if (level == null || frames.isEmpty()) return;

        int last = frames.size() - 1;
        int i = Mth.clamp((int) Math.floor(pos), 0, last);
        double t = Mth.clamp(pos - i, 0.0, 1.0);
        Recorder.Frame a = frames.get(i);
        Recorder.Frame b = frames.get(Math.min(i + 1, last));

        // 0) retour au debut : on recree les fantomes de zero, sinon un etat de fin de replay (en feu,
        //    accroupi...) resterait applique car les donnees "par defaut" ne sont jamais reappliquees.
        UUID keepCamera = null;
        if (snap && !GHOSTS.isEmpty()) {
            keepCamera = cameraUuid();
            for (Ghost g : GHOSTS.values()) removeGhost(mc, level, g);
            GHOSTS.clear();
        }

        // 1) retire les fantomes dont l'entite n'existe plus dans cette frame
        Iterator<Map.Entry<Integer, Ghost>> it = GHOSTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Ghost> en = it.next();
            Recorder.EntityFrame fa = a.entities.get(en.getKey().intValue());
            Ghost g = en.getValue();
            if (fa == null || !fa.meta.uuid.equals(g.meta.uuid) || g.entity.isRemoved()) {
                removeGhost(mc, level, g);
                it.remove();
            }
        }

        // 2) cree / met a jour les fantomes
        for (Int2ObjectMap.Entry<Recorder.EntityFrame> en : a.entities.int2ObjectEntrySet()) {
            int id = en.getIntKey();
            Recorder.EntityFrame fa = en.getValue();
            Recorder.EntityFrame fb = b.entities.get(id);
            if (fb == null || !fb.meta.uuid.equals(fa.meta.uuid)) fb = fa;

            Ghost g = GHOSTS.get(id);
            boolean first = snap;
            if (g == null) {
                g = spawn(level, fa);
                if (g == null) continue;
                GHOSTS.put(id, g);
                first = true;
            }
            update(g, fa, fb, t, first);
        }
        snap = false;

        if (keepCamera != null) {
            for (Ghost g : GHOSTS.values()) {
                if (g.meta.player && g.meta.uuid.equals(keepCamera)) {
                    setCamera(mc, g.entity);
                    break;
                }
            }
        }
    }

    /** UUID (d'origine) du joueur dont on regarde la vue, ou null en camera libre. */
    @Nullable
    private static UUID cameraUuid() {
        if (cameraEntity == null) return null;
        for (Ghost g : GHOSTS.values()) {
            if (g.entity == cameraEntity) return g.meta.uuid;
        }
        return null;
    }

    @Nullable
    private static Ghost spawn(ClientLevel level, Recorder.EntityFrame f) {
        Recorder.EntityMeta m = f.meta;
        Entity e;
        try {
            if (m.player) {
                e = new GhostPlayer(level, new GameProfile(UUID.randomUUID(), m.name), m.uuid);
            } else {
                e = m.type.create(level);
            }
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.debug("[Team Rewind] Impossible de creer le fantome {} : {}", m.type, ex.toString());
            return null;
        }
        if (e == null) return null;

        e.setId(GHOST_BASE + m.id);
        e.noPhysics = true;
        e.setNoGravity(true);
        e.setPos(f.x, f.y, f.z);
        level.putNonPlayerEntity(e.getId(), e);
        return new Ghost(m, e);
    }

    private static void update(Ghost g, Recorder.EntityFrame a, Recorder.EntityFrame b, double t, boolean first) {
        Entity e = g.entity;
        float ft = (float) t;
        double x = Mth.lerp(t, a.x, b.x);
        double y = Mth.lerp(t, a.y, b.y);
        double z = Mth.lerp(t, a.z, b.z);
        float yRot = Mth.rotLerp(ft, a.yRot, b.yRot);
        float xRot = Mth.lerp(ft, a.xRot, b.xRot);

        if (first) { // placement direct, sans interpolation depuis l'ancienne position
            e.setPos(x, y, z);
            e.xo = x;
            e.yo = y;
            e.zo = z;
            e.xOld = x;
            e.yOld = y;
            e.zOld = z;
            e.setYRot(yRot);
            e.setXRot(xRot);
            e.yRotO = yRot;
            e.xRotO = xRot;
        }

        if (e instanceof LivingEntity le) {
            float head = Mth.rotLerp(ft, a.headRot, b.headRot);
            if (first) {
                le.yHeadRot = head;
                le.yHeadRotO = head;
                le.yBodyRot = yRot;
                le.yBodyRotO = yRot;
            }
            // Meme mecanisme que les paquets de mouvement vanilla : l'entite se deplace dans son propre tick,
            // ce qui donne gratuitement l'animation de marche et le suivi du corps.
            le.lerpTo(x, y, z, yRot, xRot, 1, false);
            le.lerpHeadTo(head, 1);

            le.swinging = a.swinging;
            le.swingTime = a.swingTime;
            le.hurtDuration = 10;
            le.hurtTime = a.hurtTime;

            if (a.equip != null && a.equip != g.lastEquip) {
                for (int i = 0; i < SLOTS.length; i++) {
                    le.setItemSlot(SLOTS[i], a.equip[i].copy());
                }
                g.lastEquip = a.equip;
            }
        } else {
            if (!first) {
                // L'entite s'est deplacee dans son propre tick : on interpole depuis la derniere position
                // imposee par nous, sinon l'ancienne et la nouvelle position se confondent (saccades a 20 Hz).
                e.xo = g.px;
                e.yo = g.py;
                e.zo = g.pz;
                e.xOld = g.px;
                e.yOld = g.py;
                e.zOld = g.pz;
                e.yRotO = g.pYRot;
                e.xRotO = g.pXRot;
                e.setPos(x, y, z);
                e.setYRot(yRot);
                e.setXRot(xRot);
            }
            // Vitesse reelle (par tick de jeu) : oriente les projectiles dans le bon sens.
            e.setDeltaMovement(new Vec3(b.x - a.x, b.y - a.y, b.z - a.z));
        }
        g.px = x;
        g.py = y;
        g.pz = z;
        g.pYRot = yRot;
        g.pXRot = xRot;

        if (a.data != null && a.data != g.lastData) {
            try {
                e.getEntityData().assignValues(a.data);
            } catch (RuntimeException ex) {
                if (!dataErrorLogged) {
                    dataErrorLogged = true;
                    TeamRewind.LOGGER.warn("[Team Rewind] Donnees d'entite ignorees pour {} : {}", a.meta.type, ex.toString());
                }
            }
            g.lastData = a.data;
        }
    }

    private static void removeGhost(Minecraft mc, ClientLevel level, Ghost g) {
        if (g.entity == cameraEntity) setCamera(mc, null);
        level.removeEntity(g.entity.getId(), Entity.RemovalReason.DISCARDED);
    }

    // ================================================================== cameras

    private static List<Ghost> playerGhosts() {
        List<Ghost> list = new ArrayList<>();
        for (Ghost g : GHOSTS.values()) {
            if (g.meta.player) list.add(g);
        }
        list.sort((x, y) -> {
            boolean vx = x.meta.uuid.equals(ClientState.victim);
            boolean vy = y.meta.uuid.equals(ClientState.victim);
            if (vx != vy) return vx ? -1 : 1;
            return x.meta.name.compareToIgnoreCase(y.meta.name);
        });
        return list;
    }

    private static void chooseInitialCamera(Minecraft mc) {
        Entity chosen = null;
        for (Ghost g : playerGhosts()) {
            if (g.meta.uuid.equals(ClientState.victim)) {
                chosen = g.entity;
                break;
            }
        }
        if (chosen == null && mc.player != null) {
            for (Ghost g : playerGhosts()) {
                if (g.meta.uuid.equals(mc.player.getUUID())) {
                    chosen = g.entity;
                    break;
                }
            }
        }
        setCamera(mc, chosen);
    }

    private static void setCamera(Minecraft mc, @Nullable Entity e) {
        cameraEntity = e;
        if (mc.player != null) {
            mc.setCameraEntity(e != null ? e : mc.player);
        }
    }
}
