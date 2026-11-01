package fr.teamrewind.client;

import com.mojang.authlib.GameProfile;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.replay.ReplayData;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Lecteur de replay : rejoue les images recues du serveur avec des entites "fantomes" ajoutees dans le
 * monde client (jamais envoyees au serveur). La position de lecture vient de l'horloge PARTAGEE
 * ({@link ReplayClient#position()}), donc tous les joueurs voient la meme image au meme moment.
 *
 * La camera (3e personne, orbite autour d'un joueur) est geree par {@link OrbitCamera}.
 */
public final class ReplayPlayer {
    private ReplayPlayer() {}

    /** Les fantomes ont l'id (GHOST_BASE + id d'origine) pour ne jamais entrer en conflit avec le vrai monde. */
    public static final int GHOST_BASE = 1_000_000_000;

    /** Un joueur filme, que l'on peut suivre avec la camera. */
    public record Target(UUID uuid, String name) {}

    /** Un coup recu par un joueur : numero d'image (1 image = 1 tick), joueur. */
    public record Hit(int frame, UUID uuid, String name) {}

    private static final class Ghost {
        final ReplayData.Meta meta;
        final Entity entity;
        List<SynchedEntityData.DataValue<?>> lastData;
        ItemStack[] lastEquip;
        /** Derniere position/rotation que NOUS avons imposee (le tick de l'entite peut l'avoir deplacee depuis). */
        double px;
        double py;
        double pz;
        float pYRot;
        float pXRot;
        /** Le filtre "Menaces" fait briller ce fantome. */
        boolean glow;

        Ghost(ReplayData.Meta meta, Entity entity) {
            this.meta = meta;
            this.entity = entity;
        }
    }

    private static final Map<Integer, Ghost> GHOSTS = new HashMap<>();
    private static final List<Target> TARGETS = new ArrayList<>();
    private static final List<Hit> HITS = new ArrayList<>();
    /** On a donne la vision nocturne au joueur local (pour le filtre "Nuit") : c'est a nous de la retirer. */
    private static boolean nightVisionOwned;

    private static List<ReplayData.Frame> frames = List.of();
    private static ClientLevel playLevel;
    private static boolean active;
    private static boolean snap;
    private static UUID targetUuid;
    private static Vec3 lastFocus = Vec3.ZERO;
    private static float lastYaw;
    private static boolean dataErrorLogged;

    // ================================================================== API publique

    public static boolean isActive() {
        return active;
    }

    public static boolean isGhost(Entity e) {
        return e.getId() >= GHOST_BASE;
    }

    public static List<Target> targets() {
        return TARGETS;
    }

    /** Les coups recus par les joueurs pendant le replay, du plus ancien au plus recent. */
    public static List<Hit> hits() {
        return HITS;
    }

    /**
     * Nombre de monstres hostiles a moins de {@code radius} blocs du joueur suivi, a l'image en cours
     * (filtre "Menaces").
     */
    public static int threatCount(double radius) {
        Ghost target = targetGhost();
        if (target == null) return 0;
        Vec3 c = target.entity.position();
        double r2 = radius * radius;
        int n = 0;
        for (Ghost g : GHOSTS.values()) {
            if (g.entity instanceof Enemy && !g.entity.isRemoved() && g.entity.position().distanceToSqr(c) <= r2) n++;
        }
        return n;
    }

    /** Le filtre a change : on reconstruit les fantomes (noms, contours...) a l'image en cours. */
    public static void refreshFilter() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != null && level == playLevel) {
            for (Ghost g : GHOSTS.values()) removeGhost(level, g);
        }
        GHOSTS.clear();
        snap = true;
        syncNightVision(mc);
    }

    @Nullable
    public static UUID target() {
        return targetUuid;
    }

    public static void setTarget(UUID uuid) {
        targetUuid = uuid;
    }

    /** Joueur suivant (dir = 1) ou precedent (dir = -1). */
    public static void cycleTarget(int dir) {
        if (TARGETS.isEmpty()) return;
        int idx = -1;
        for (int i = 0; i < TARGETS.size(); i++) {
            if (TARGETS.get(i).uuid().equals(targetUuid)) idx = i;
        }
        targetUuid = TARGETS.get(Math.floorMod(idx + dir, TARGETS.size())).uuid();
    }

    /** Point que la camera regarde (centre du joueur suivi, interpole pour l'image en cours). */
    public static Vec3 focus(float partial) {
        Ghost g = targetGhost();
        if (g != null && !g.entity.isRemoved()) {
            Vec3 p = g.entity.getPosition(partial);
            lastFocus = new Vec3(p.x, p.y + g.entity.getBbHeight() * 0.7, p.z);
            lastYaw = g.entity.getYRot();
        }
        return lastFocus;
    }

    /** Direction dans laquelle regardait le joueur suivi : la camera demarre derriere lui. */
    public static float targetYaw() {
        return lastYaw;
    }

    @Nullable
    private static Ghost targetGhost() {
        if (targetUuid == null) return null;
        for (Ghost g : GHOSTS.values()) {
            if (g.meta.player && g.meta.uuid.equals(targetUuid)) return g;
        }
        return null;
    }

    public static void start(List<ReplayData.Frame> recorded) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || recorded.size() < 2) return;

        frames = recorded;
        playLevel = mc.level;
        active = true;
        snap = true;
        lastFocus = new Vec3(ClientState.deathX, ClientState.deathY + 1.0, ClientState.deathZ);
        buildTargets();
        buildHits();
        syncNightVision(mc);
        chooseInitialTarget(mc);

        apply(mc, ReplayClient.position());
        focus(1.0F); // lit la position et la direction du joueur suivi
        OrbitCamera.start(lastYaw);
    }

    public static void stop() {
        OrbitCamera.stop();
        Minecraft mc = Minecraft.getInstance();
        active = false;
        syncNightVision(mc);
        ClientLevel level = mc.level;
        if (level != null && level == playLevel) {
            for (Ghost g : GHOSTS.values()) {
                level.removeEntity(g.entity.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        GHOSTS.clear();
        TARGETS.clear();
        HITS.clear();
        frames = List.of();
        playLevel = null;
        active = false;
        targetUuid = null;
    }

    // ================================================================== boucle

    public static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != playLevel) { // changement de dimension : les anciens fantomes ont disparu avec l'ancien monde
            GHOSTS.clear();
            playLevel = mc.level;
            snap = true;
        }
        if (ReplayClient.consumeJump()) snap = true;
        syncNightVision(mc);
        apply(mc, ReplayClient.position());
    }

    // ================================================================== application d'une image

    private static void apply(Minecraft mc, double pos) {
        ClientLevel level = mc.level;
        if (level == null || frames.isEmpty()) return;

        int last = frames.size() - 1;
        int i = Mth.clamp((int) Math.floor(pos), 0, last);
        double t = Mth.clamp(pos - i, 0.0, 1.0);
        ReplayData.Frame a = frames.get(i);
        ReplayData.Frame b = frames.get(Math.min(i + 1, last));

        // 1) retire les fantomes dont l'entite n'existe plus dans cette image, ou dont un etat est revenu a sa
        //    valeur par defaut (accroupi -> debout...) : les valeurs par defaut ne sont jamais reappliquees,
        //    on recree donc le fantome.
        Iterator<Map.Entry<Integer, Ghost>> it = GHOSTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Ghost> en = it.next();
            ReplayData.EntityFrame fa = a.entities.get(en.getKey().intValue());
            Ghost g = en.getValue();
            if (fa == null || !fa.meta.uuid.equals(g.meta.uuid) || g.entity.isRemoved() || dropsData(g.lastData, fa.data)) {
                removeGhost(level, g);
                it.remove();
            }
        }

        // 2) cree / met a jour les fantomes
        for (Int2ObjectMap.Entry<ReplayData.EntityFrame> en : a.entities.int2ObjectEntrySet()) {
            int id = en.getIntKey();
            ReplayData.EntityFrame fa = en.getValue();
            ReplayData.EntityFrame fb = b.entities.get(id);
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
    }

    /** Vrai si une valeur presente avant a disparu (= est revenue a sa valeur par defaut). */
    private static boolean dropsData(@Nullable List<SynchedEntityData.DataValue<?>> old,
                                     @Nullable List<SynchedEntityData.DataValue<?>> now) {
        if (old == null || old.isEmpty() || old == now) return false;
        if (now == null || now.isEmpty()) return true;
        for (SynchedEntityData.DataValue<?> o : old) {
            boolean found = false;
            for (SynchedEntityData.DataValue<?> n : now) {
                if (n.id() == o.id()) {
                    found = true;
                    break;
                }
            }
            if (!found) return true;
        }
        return false;
    }

    @Nullable
    private static Ghost spawn(ClientLevel level, ReplayData.EntityFrame f) {
        ReplayData.Meta m = f.meta;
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

        if (ReplayFilter.current.highlightsThreats() && e instanceof Enemy) {
            e.setCustomName(m.type.getDescription()); // filtre "Menaces" : on lit ce que c'est, meme a travers un mur
            e.setCustomNameVisible(true);
        }
        e.setId(GHOST_BASE + m.id);
        e.noPhysics = true;
        e.setNoGravity(true);
        e.setPos(f.x, f.y, f.z);
        level.putNonPlayerEntity(e.getId(), e);
        return new Ghost(m, e);
    }

    private static void update(Ghost g, ReplayData.EntityFrame a, ReplayData.EntityFrame b, double t, boolean first) {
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
                for (int i = 0; i < ReplayData.SLOTS.length; i++) {
                    le.setItemSlot(ReplayData.SLOTS[i], a.equip[i].copy());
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

        boolean reassigned = false;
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
            reassigned = true;
        }

        // Filtre "Menaces" : les monstres hostiles brillent (contour visible a travers les murs).
        boolean wantGlow = ReplayFilter.current.highlightsThreats() && e instanceof Enemy;
        if (wantGlow != g.glow || (reassigned && wantGlow)) setGlow(g, wantGlow);
    }

    /**
     * Allume ou eteint le contour lumineux d'un fantome. Cote client, le drapeau "brille" est le bit 6 de l'octet d'etat
     * (donnee synchronisee numero 0) : on le fusionne avec les autres bits enregistres (feu, accroupi...).
     */
    private static void setGlow(Ghost g, boolean on) {
        byte flags = 0;
        if (g.lastData != null) {
            for (SynchedEntityData.DataValue<?> v : g.lastData) {
                if (v.id() == 0 && v.value() instanceof Byte b) flags = b;
            }
        }
        byte out = on ? (byte) (flags | 0x40) : flags;
        try {
            List<SynchedEntityData.DataValue<?>> one = new ArrayList<>();
            one.add(new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, out));
            g.entity.getEntityData().assignValues(one);
        } catch (RuntimeException ex) {
            if (!dataErrorLogged) {
                dataErrorLogged = true;
                TeamRewind.LOGGER.warn("[Team Rewind] Contour des menaces impossible : {}", ex.toString());
            }
        }
        g.glow = on;
    }

    /** Filtre "Nuit" : une vraie vision nocturne locale (jamais envoyee au serveur) tant que le replay est a l'ecran. */
    private static void syncNightVision(Minecraft mc) {
        if (mc.player == null) {
            nightVisionOwned = false;
            return;
        }
        boolean want = active && ReplayFilter.current.brightens();
        if (want && !nightVisionOwned && !mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            nightVisionOwned = true;
        } else if (!want && nightVisionOwned) {
            mc.player.removeEffect(MobEffects.NIGHT_VISION);
            nightVisionOwned = false;
        }
    }

    private static void removeGhost(ClientLevel level, Ghost g) {
        level.removeEntity(g.entity.getId(), Entity.RemovalReason.DISCARDED);
    }

    // ================================================================== joueurs suivables

    private static void buildTargets() {
        TARGETS.clear();
        Map<UUID, String> seen = new LinkedHashMap<>();
        for (ReplayData.Frame f : frames) {
            for (ReplayData.EntityFrame ef : f.entities.values()) {
                if (ef.meta.player) seen.putIfAbsent(ef.meta.uuid, ef.meta.name);
            }
        }
        for (Map.Entry<UUID, String> en : seen.entrySet()) {
            TARGETS.add(new Target(en.getKey(), en.getValue()));
        }
        TARGETS.sort((x, y) -> {
            boolean vx = x.uuid().equals(ClientState.victim);
            boolean vy = y.uuid().equals(ClientState.victim);
            if (vx != vy) return vx ? -1 : 1;
            return x.name().compareToIgnoreCase(y.name());
        });
    }

    /** Repere les coups recus : le compteur "vient d'etre blesse" d'un joueur remonte d'une image a l'autre. */
    private static void buildHits() {
        HITS.clear();
        Map<Integer, Integer> hurt = new HashMap<>();
        Map<UUID, Integer> lastHit = new HashMap<>();
        for (int i = 0; i < frames.size(); i++) {
            for (ReplayData.EntityFrame ef : frames.get(i).entities.values()) {
                if (!ef.meta.player) continue;
                int before = hurt.getOrDefault(ef.meta.id, 0);
                hurt.put(ef.meta.id, ef.hurtTime);
                if (ef.hurtTime <= before || ef.hurtTime < 8) continue;
                Integer last = lastHit.get(ef.meta.uuid);
                if (last != null && i - last < 12) continue; // une rafale de coups = un seul repere
                lastHit.put(ef.meta.uuid, i);
                HITS.add(new Hit(i, ef.meta.uuid, ef.meta.name));
            }
        }
    }

    private static void chooseInitialTarget(Minecraft mc) {
        targetUuid = null;
        for (Target t : TARGETS) {
            if (t.uuid().equals(ClientState.victim)) targetUuid = t.uuid();
        }
        if (targetUuid == null && mc.player != null) {
            for (Target t : TARGETS) {
                if (t.uuid().equals(mc.player.getUUID())) targetUuid = t.uuid();
            }
        }
        if (targetUuid == null && !TARGETS.isEmpty()) targetUuid = TARGETS.get(0).uuid();
    }
}
