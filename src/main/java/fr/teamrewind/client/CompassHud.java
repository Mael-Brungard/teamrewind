package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.net.Packets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * La boussole des coéquipiers : un petit point de couleur par joueur, posé sur la barre d'expérience, qui indique dans
 * quelle direction il se trouve par rapport à ta caméra. Centre de la barre = droit devant, bords = sur le côté ou
 * derrière (le point reste alors au bord, plus pâle : tourne-toi de ce côté-là).
 *
 * La barre garde son rôle : les points se posent par-dessus, sans rien cacher d'autre que quelques pixels. Quand un
 * coéquipier est (presque) en face de toi et assez loin pour ne pas être visible, son nom et sa distance s'écrivent sous
 * le viseur. Les positions viennent du serveur (deux fois par seconde) ; pour un joueur proche, l'entité chargée par le
 * client sert de source (mouvement fluide).
 *
 * La couleur de chaque joueur vient du serveur : c'est la même pour tout le monde (voir {@code Compass}). Elle sert aussi
 * ailleurs dans l'interface (suivi de run, onglet « En direct »).
 */
final class CompassHud {
    private CompassHud() {}

    /** Huit couleurs bien distinctes (le vert est évité : c'est celui de la barre d'expérience). */
    private static final int[] PALETTE = {
            0xFF38D6FF, // cyan
            0xFFFFD23F, // jaune
            0xFFFF4FD8, // rose
            0xFFFF8A2B, // orange
            0xFF5B7CFF, // bleu
            0xFFF4F4F4, // blanc
            0xFFB26BFF, // violet
            0xFFFF5A5A, // rouge clair
    };

    /** Le champ affiché : la barre couvre ±90° autour du regard. */
    private static final float FIELD = 90.0F;
    /** Un coéquipier plus proche que ça est visible à l'œil nu : pas d'étiquette. */
    private static final double LABEL_MIN_DISTANCE = 12.0;
    /** Écart maximal au viseur (en degrés) pour afficher l'étiquette. */
    private static final float LABEL_ANGLE = 12.0F;

    private static List<Packets.CompassMsg.Entry> players = List.of();
    private static final Map<UUID, Integer> COLORS = new HashMap<>();

    static void onMessage(Packets.CompassMsg msg) {
        players = msg.players();
        COLORS.clear();
        for (Packets.CompassMsg.Entry e : players) COLORS.put(e.id(), e.color());
    }

    static void clear() {
        players = List.of();
        COLORS.clear();
    }

    /** Couleur d'un joueur (ARGB), ou 0 si on ne la connaît pas. */
    static int colorOf(UUID id) {
        Integer idx = COLORS.get(id);
        return idx == null ? 0 : PALETTE[Math.floorMod(idx, PALETTE.length)];
    }

    /** Couleur d'un joueur d'après l'identifiant texte de son UUID (comme dans les statistiques), ou 0. */
    static int colorOf(String id) {
        if (id == null || id.isEmpty() || COLORS.isEmpty()) return 0;
        try {
            return colorOf(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            return 0;
        }
    }

    /** Petite pastille de couleur avec un liseré sombre (utilisée aussi hors de la barre). */
    static void dot(GuiGraphics g, int x, int y, int size, int color, double alpha) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, Ui.alpha(0xFF000000, 0.75 * alpha));
        g.fill(x, y, x + size, y + size, Ui.alpha(color, alpha));
    }

    private record Dot(int x, double dist, double dy, float rel, boolean front, int color, String name) {}

    static void render(GuiGraphics g, Font f, float partial, int w, int h) {
        if (players.size() < 2 || !Config.SHOW_COMPASS.get()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;

        String dim = mc.level.dimension().location().toString();
        Vec3 mine = me.getPosition(partial);
        float yaw = me.getViewYRot(partial);

        int cx = w / 2;
        int barY = h - 32 + 3;      // la barre d'expérience : 182 x 5 pixels, centrée
        int reach = 91 - 4;

        List<Dot> dots = new ArrayList<>();
        for (Packets.CompassMsg.Entry e : players) {
            if (e.id().equals(me.getUUID()) || !dim.equals(e.dim())) continue;
            double px = e.x();
            double py = e.y();
            double pz = e.z();
            Player near = mc.level.getPlayerByUUID(e.id());
            if (near != null) { // chargé chez nous : position fluide
                Vec3 p = near.getPosition(partial);
                px = p.x;
                py = p.y;
                pz = p.z;
            }
            double dx = px - mine.x;
            double dz = pz - mine.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            float rel = dist < 0.5 ? 0.0F
                    : Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F - yaw);
            int x = cx + Math.round(Mth.clamp(rel / FIELD, -1.0F, 1.0F) * reach);
            dots.add(new Dot(x, dist, py - mine.y, rel, Math.abs(rel) <= FIELD, colorOf(e.id()), e.name()));
        }
        if (dots.isEmpty()) return;

        dots.sort((a, b) -> Double.compare(b.dist(), a.dist())); // les plus proches par-dessus
        for (Dot d : dots) {
            dot(g, d.x() - 1, barY + 1, 3, d.color() == 0 ? PALETTE[0] : d.color(), d.front() ? 1.0 : 0.55);
        }

        // étiquette : le coéquipier le plus proche du viseur, s'il est assez loin pour ne pas se voir
        Dot target = null;
        for (Dot d : dots) {
            if (!d.front() || Math.abs(d.rel()) > LABEL_ANGLE || d.dist() < LABEL_MIN_DISTANCE) continue;
            if (target == null || Math.abs(d.rel()) < Math.abs(target.rel())) target = d;
        }
        if (target != null) label(g, f, target, w, h);
    }

    private static void label(GuiGraphics g, Font f, Dot d, int w, int h) {
        StringBuilder sb = new StringBuilder(d.name()).append("  ").append((int) Math.round(d.dist())).append(" m");
        if (Math.abs(d.dy()) >= 6.0) sb.append(String.format(Locale.ROOT, "  (y%+d)", (int) Math.round(d.dy())));
        String text = sb.toString();
        int tw = f.width(text) + 16;
        int x = w / 2 - tw / 2;
        int y = h / 2 + 16;
        Ui.round(g, x, y, tw, 13, 4, 0x99000000);
        dot(g, x + 5, y + 5, 3, d.color() == 0 ? PALETTE[0] : d.color(), 1.0);
        g.drawString(f, text, x + 12, y + 3, Ui.TEXT, false);
    }
}
