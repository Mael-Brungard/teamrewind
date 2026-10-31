package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Barre de vie partagée : une seule réserve de PV pour toute l'équipe.
 *
 * - les dégâts subis par n'importe quel joueur sont retirés de la réserve ;
 * - les soins (annulés chez le joueur) sont ajoutés à la réserve ;
 * - à chaque tick, la vie de chaque joueur est alignée sur la réserve.
 *
 * La réserve tombe à 0 => un joueur meurt => {@link RewindServer} déclenche la mort de l'équipe.
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class SharedHealth {
    private SharedHealth() {}

    /** Réserve actuelle ; négatif = inconnue (reprise après un redémarrage), elle est relue sur les joueurs. */
    private static float pool = -1.0F;

    public static boolean enabled() {
        return Config.SHARED_HEALTH.get();
    }

    public static float max() {
        return Config.SHARED_MAX_HEALTH.get().floatValue();
    }

    public static float pool() {
        return pool < 0.0F ? max() : pool;
    }

    /** Nouvelle run : tout le monde repart avec la barre pleine. */
    public static void refill() {
        pool = max();
    }

    /** Reprise d'une run en cours (redémarrage du serveur) : la réserve est relue sur les joueurs. */
    public static void forget() {
        pool = -1.0F;
    }

    private static boolean counts(ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.isCreative() && !p.isSpectator();
    }

    // ------------------------------------------------------------------ événements

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        if (!enabled() || RewindServer.phase() != RewindPhase.PLAYING) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !counts(p)) return;
        float amount = e.getAmount();
        if (amount <= 0.0F) return;
        if (pool < 0.0F) pool = p.getHealth(); // avant que le jeu ne retire les PV
        pool -= amount;
    }

    /** Les soins vont à la réserve, pas au joueur : sinon chacun se soignerait pour tout le monde. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHeal(LivingHealEvent e) {
        if (!enabled() || RewindServer.phase() != RewindPhase.PLAYING) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !counts(p)) return;
        e.setCanceled(true);

        float amount = e.getAmount();
        if (amount <= 0.0F) return;
        // Regeneration naturelle ou effet Regeneration (<= 1 PV par appel) : divisee par le nombre de joueurs.
        // Potions, pommes... soignent plus que ca et restent entieres.
        if (Config.SCALE_REGEN.get() && amount <= 1.0F) {
            amount /= Math.max(1, countingPlayers(p.getServer()));
        }
        if (pool < 0.0F) pool = p.getHealth();
        float before = pool;
        pool = Math.min(max(), pool + amount);
        RunTracker.onHeal(p, pool - before);
    }

    private static int countingPlayers(MinecraftServer server) {
        if (server == null) return 1;
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (counts(p)) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ tick

    /** Appelé à chaque tick serveur pendant la partie. */
    public static void tick(MinecraftServer server) {
        if (!enabled()) return;
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (counts(p) && p.isAlive()) players.add(p);
        }
        if (players.isEmpty()) return;

        if (pool < 0.0F) { // reprise : on prend la vie la plus basse
            float lowest = Float.MAX_VALUE;
            for (ServerPlayer p : players) lowest = Math.min(lowest, p.getHealth());
            pool = Math.max(1.0F, Math.min(lowest, max()));
        }
        if (pool <= 0.0F) {
            // Quelqu'un a survécu (Totem d'immortalité...) : la réserve repart de sa vie.
            float lowest = Float.MAX_VALUE;
            for (ServerPlayer p : players) {
                if (p.getHealth() > 0.0F) lowest = Math.min(lowest, p.getHealth());
            }
            if (lowest != Float.MAX_VALUE) pool = lowest;
        }
        if (pool > max()) pool = max();

        for (ServerPlayer p : players) {
            float target = Math.min(pool, p.getMaxHealth());
            if (target > 0.0F && Math.abs(p.getHealth() - target) > 0.01F) p.setHealth(target);
        }
    }
}
