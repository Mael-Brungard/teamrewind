package fr.teamrewind.client;

import javax.annotation.Nullable;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Camera a la 3e personne qui tourne autour du joueur suivi. Pas de camera libre.
 *
 * Un entite invisible (Marker) sert de "camera" : a chaque image on la place a la position voulue et le jeu
 * regarde par ses yeux. Tout est lisse en fonction du temps reel (pas du tick), donc fluide meme a 144 images/s :
 * le point regarde glisse vers le joueur, l'orbite et le zoom s'adoucissent, et la camera recule d'un coup
 * quand un mur se met entre elle et le joueur puis revient doucement.
 */
public final class OrbitCamera {
    private OrbitCamera() {}

    private static final double FOCUS_RATE = 9.0;   // plus grand = suit de plus pres
    private static final double ROTATE_RATE = 14.0;
    private static final double ZOOM_RATE = 10.0;
    private static final double RECOVER_RATE = 5.0; // retour de la camera apres une collision
    private static final float DEG = (float) (Math.PI / 180.0);

    private static boolean active;
    @Nullable
    private static Marker pivot;
    @Nullable
    private static CameraType previousType;
    private static long lastNanos;

    private static boolean focusInit;
    private static Vec3 focus = Vec3.ZERO;
    private static float yaw;
    private static float pitch;
    private static float targetYaw;
    private static float targetPitch;
    private static double dist;
    private static double targetDist;
    private static double clippedDist;

    public static boolean isActive() {
        return active;
    }

    public static void start(float initialYaw) {
        Minecraft mc = Minecraft.getInstance();
        if (!active) previousType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON); // sinon le jeu recule encore de 4 blocs derriere notre camera
        active = true;
        pivot = null;
        focusInit = false;
        yaw = targetYaw = initialYaw;
        pitch = targetPitch = 22.0F;
        dist = targetDist = clippedDist = 6.0;
        lastNanos = 0L;
    }

    public static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (active && previousType != null) mc.options.setCameraType(previousType);
        previousType = null;
        active = false;
        pivot = null;
        if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
    }

    /** Glisser la souris : tourner autour du joueur. */
    public static void drag(double dx, double dy) {
        targetYaw += (float) dx * 0.4F;
        targetPitch = Mth.clamp(targetPitch + (float) dy * 0.4F, -60.0F, 85.0F);
    }

    /** Molette : rapprocher / eloigner. */
    public static void zoom(double scroll) {
        targetDist = Mth.clamp(targetDist - scroll * 0.9, 1.5, 24.0);
    }

    /** A appeler a chaque image (debut du rendu). */
    public static void render(Minecraft mc, float partial) {
        if (!active || mc.level == null || mc.player == null) return;

        long now = System.nanoTime();
        double dt = lastNanos == 0L ? 0.016 : Mth.clamp((now - lastNanos) / 1.0e9, 0.0, 0.1);
        lastNanos = now;

        // Point regarde : glisse vers le joueur, d'autant plus vite qu'il est loin (chute, elytres...).
        Vec3 want = ReplayPlayer.focus(partial);
        if (!focusInit) {
            focus = want;
            focusInit = true;
        } else {
            double gap = want.distanceTo(focus);
            double k = 1.0 - Math.exp(-dt * (FOCUS_RATE + gap * 1.5));
            focus = focus.add(want.subtract(focus).scale(k));
        }

        double rot = 1.0 - Math.exp(-dt * ROTATE_RATE);
        yaw += Mth.wrapDegrees(targetYaw - yaw) * (float) rot;
        pitch += (targetPitch - pitch) * (float) rot;
        dist += (targetDist - dist) * (1.0 - Math.exp(-dt * ZOOM_RATE));

        // Direction du regard (meme formule que Entity#calculateViewVector).
        float fp = pitch * DEG;
        float fy = -yaw * DEG;
        Vec3 look = new Vec3(Mth.sin(fy) * Mth.cos(fp), -Mth.sin(fp), Mth.cos(fy) * Mth.cos(fp));

        if (pivot == null || pivot.level() != mc.level) {
            pivot = new Marker(EntityType.MARKER, mc.level);
        }
        if (mc.getCameraEntity() != pivot) mc.setCameraEntity(pivot);

        // Collision : si un bloc est entre le joueur et la camera, on se rapproche (d'un coup), puis on revient doucement.
        double limit = dist;
        BlockHitResult hit = mc.level.clip(new ClipContext(focus, focus.subtract(look.scale(dist)),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, pivot));
        if (hit.getType() != HitResult.Type.MISS) {
            limit = Math.max(0.4, focus.distanceTo(hit.getLocation()) - 0.35);
        }
        if (limit < clippedDist) {
            clippedDist = limit;
        } else {
            clippedDist += (limit - clippedDist) * (1.0 - Math.exp(-dt * RECOVER_RATE));
        }
        Vec3 pos = focus.subtract(look.scale(Math.min(clippedDist, dist)));

        // xo/yo/zo = position : le jeu n'interpole rien, on a deja fait le lissage nous-memes.
        pivot.setPos(pos.x, pos.y, pos.z);
        pivot.xo = pos.x;
        pivot.yo = pos.y;
        pivot.zo = pos.z;
        pivot.xOld = pos.x;
        pivot.yOld = pos.y;
        pivot.zOld = pos.z;
        pivot.setYRot(yaw);
        pivot.setXRot(pitch);
        pivot.yRotO = yaw;
        pivot.xRotO = pitch;
    }
}
