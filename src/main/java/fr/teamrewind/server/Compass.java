package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * La boussole des coequipiers : deux fois par seconde, le serveur dit a tout le monde ou sont les joueurs en vie. Chacun
 * les voit, sur sa barre d'experience, comme de petits points de couleur (voir {@code CompassHud}, cote client).
 *
 * Chaque joueur a une couleur, la meme pour tout le monde ("le jaune, c'est Alex") : la plus petite couleur libre au
 * moment ou il apparait, gardee tant que le serveur tourne. Rien n'est envoye si le joueur est seul, ni quand la
 * boussole est coupee ({@code compass.enabled}).
 */
public final class Compass {
    private Compass() {}

    /** Nombre de couleurs distinctes (voir {@code CompassHud#PALETTE}). */
    static final int COLORS = 8;
    private static final int PERIOD = 10;

    private static final Map<UUID, Integer> COLOR = new HashMap<>();
    /** Combien de joueurs figuraient dans le dernier envoi (pour vider l'affichage quand on se retrouve seul). */
    private static int lastCount;

    /** A chaque tick de la partie (appele par RunTracker). */
    static void tick(MinecraftServer server, int runTicks) {
        if (runTicks % PERIOD != 0) return;
        if (!Config.COMPASS_ENABLED.get()) {
            if (lastCount > 0) send(List.of());
            return;
        }

        List<ServerPlayer> alive = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator()) alive.add(p);
        }
        if (alive.size() < 2) { // seul : pas de coequipier a montrer
            if (lastCount > 0) send(List.of());
            return;
        }
        assignColors(alive);

        List<Packets.CompassMsg.Entry> out = new ArrayList<>(alive.size());
        for (ServerPlayer p : alive) {
            out.add(new Packets.CompassMsg.Entry(p.getUUID(), p.getGameProfile().getName(), COLOR.getOrDefault(p.getUUID(), 0),
                    (float) p.getX(), (float) p.getY(), (float) p.getZ(), p.level().dimension().location().toString()));
        }
        send(out);
    }

    /** Donne a chaque joueur present une couleur que personne d'autre (de present) n'a. */
    private static void assignColors(List<ServerPlayer> players) {
        Set<Integer> used = new HashSet<>();
        for (ServerPlayer p : players) {
            Integer c = COLOR.get(p.getUUID());
            if (c != null && !used.add(c)) COLOR.remove(p.getUUID()); // conflit (couleur reprise par un autre) : on retire
        }
        for (ServerPlayer p : players) {
            if (COLOR.containsKey(p.getUUID())) continue;
            int pick = -1;
            for (int i = 0; i < COLORS && pick < 0; i++) {
                if (!used.contains(i)) pick = i;
            }
            if (pick < 0) pick = used.size() % COLORS; // plus de huit joueurs : on recycle
            COLOR.put(p.getUUID(), pick);
            used.add(pick);
        }
    }

    private static void send(List<Packets.CompassMsg.Entry> players) {
        lastCount = players.size();
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.CompassMsg(players));
    }
}
