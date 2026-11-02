package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.Cause;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import fr.teamrewind.stats.StatsCodec;
import fr.teamrewind.stats.StatsPayload;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Suivi de la run en cours : PV perdus (par joueur et par cause), soins, monstres tués, blocs minés,
 * distance... puis note à la fin de la run et sauvegarde dans l'historique.
 *
 * Le serveur pousse l'état de la run aux clients au plus toutes les 2 secondes (tout de suite après un dégât).
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class RunTracker {
    private RunTracker() {}

    private static final int LIVE_INTERVAL_TICKS = 40;
    private static final int SAVE_INTERVAL_TICKS = 600;
    /** Combien de runs on envoie aux clients (l'historique complet reste sur le disque). */
    private static final int SENT_RUNS = 60;

    private static Path dir;
    private static RunRecord run;
    private static List<RunRecord> history = new ArrayList<>();
    private static final Map<UUID, PlayerStats> BY_ID = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();

    private static int lastDamageTick;
    private static boolean dirty;
    private static boolean urgent;
    private static int sinceSend;
    private static int sinceSave;

    public static boolean hasRun() {
        return run != null;
    }

    /** La run en cours (lecture seule : ne pas modifier), ou null. */
    @Nullable
    public static RunRecord current() {
        return run;
    }

    /** Duree (ticks) de la meilleure run terminee avant celle-ci, essais exclus ; 0 s'il n'y en a pas. */
    private static int bestBefore(RunRecord except) {
        int best = 0;
        for (RunRecord r : history) {
            if (r != except && !r.practice) best = Math.max(best, r.ticks);
        }
        return best;
    }

    // ------------------------------------------------------------------ cycle de vie

    /** Au démarrage du serveur. {@code waiting} : un reset vient d'avoir lieu, la run commencera au départ de la partie. */
    public static void onServerStarting(MinecraftServer server, boolean waiting) {
        dir = StatsStore.dir(server.getServerDirectory().toPath());
        history = StatsStore.loadHistory(dir);
        run = null;
        BY_ID.clear();
        LAST_POS.clear();
        if (waiting) return;

        RunRecord resumed = StatsStore.loadCurrent(dir);
        if (resumed != null && !resumed.finished) {
            run = resumed;
            for (PlayerStats p : run.players) {
                try {
                    BY_ID.put(UUID.fromString(p.id), p);
                } catch (IllegalArgumentException ignored) {
                    // id abîmé : ce joueur sera recréé
                }
            }
            lastDamageTick = run.ticks;
            SharedHealth.forget();
            if (QuestTracker.enabled() && !Quest.tracked(run)) Quest.init(run); // run commencee avant la 0.6
            QuestTracker.reset(true);
            TeamRewind.LOGGER.info("[Team Rewind] Run #{} reprise ({} min).", run.number, run.ticks / 1200);
        } else {
            startRun(server);
        }
    }

    /** Nouvelle run : stats à zéro, barre de vie pleine. */
    public static void startRun(MinecraftServer server) {
        if (dir == null) dir = StatsStore.dir(server.getServerDirectory().toPath());
        run = new RunRecord();
        int next = 1;
        for (RunRecord r : history) next = Math.max(next, r.number + 1);
        run.number = next;
        run.startedAt = System.currentTimeMillis();
        if (QuestTracker.enabled()) Quest.init(run);
        QuestTracker.reset(false);
        QuestTracker.revokeForNewRun(server);
        BY_ID.clear();
        LAST_POS.clear();
        lastDamageTick = 0;
        sinceSend = 0;
        sinceSave = 0;
        dirty = true;
        urgent = true;
        SharedHealth.refill();
        StatsStore.saveCurrent(dir, run);
        TeamRewind.LOGGER.info("[Team Rewind] Run #{} demarree.", run.number);
    }

    /** La run se termine (mort de l'équipe) : notes, sauvegarde, annonce dans le chat. */
    public static void endRun(MinecraftServer server, ServerPlayer victim, Component message, boolean victory) {
        if (run == null) return;
        if (victory) run.victory = true;
        run.noHit = Math.max(run.noHit, run.ticks - lastDamageTick);
        run.finished = true;
        run.practice = run.ticks < Config.MIN_RUN_SECONDS.get() * 20;
        run.victim = victim.getGameProfile().getName();
        run.death = Component.Serializer.toJson(message);
        run.hp = 0.0F;
        run.hpMax = SharedHealth.max();
        if (!victory) stats(victim).fatal = true; // une victoire n'a pas de coup fatal
        Scoring.apply(run);

        RunRecord done = run;
        history.add(done);
        StatsStore.saveHistory(dir, history);
        StatsStore.deleteCurrent(dir);
        run = null;
        BY_ID.clear();

        announce(server, done);
        sendAll(server, true);
        DirectorBrain.onRunEnd(server, victim, done, bestBefore(done));
        TeamRewind.LOGGER.info("[Team Rewind] Run #{} terminee : {} min, {} PV perdus, note d'equipe {} ({}).",
                done.number, done.ticks / 1200, Scoring.hp(done.totalTaken()), Scoring.grade(done.score), done.score);
    }

    /** Arrêt du serveur : on garde la run en cours pour la reprendre au redémarrage. */
    public static void onServerStopping() {
        if (run != null && dir != null) StatsStore.saveCurrent(dir, run);
    }

    public static void clearHistory(MinecraftServer server) {
        history.clear();
        if (dir != null) StatsStore.saveHistory(dir, history);
        sendAll(server, true);
    }

    /**
     * Remise a zero complete (/rewind resetall confirm) : l'historique est vide et, si une run est en cours, elle repart
     * du numero 1 avec des stats, une quete et une barre de vie neuves. Le monde et les inventaires ne sont pas touches.
     */
    public static void resetAll(MinecraftServer server) {
        history.clear();
        if (dir != null) StatsStore.saveHistory(dir, history);
        if (run != null) startRun(server);
        sendAll(server, true);
    }

    private static void announce(MinecraftServer server, RunRecord r) {
        String grade = Scoring.grade(r.score);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.chat.run_end",
                r.number, Scoring.time(r.ticks), Scoring.hp(r.totalTaken()), grade, Scoring.hp(r.score)), false);
        List<PlayerStats> ranking = Scoring.ranking(r);
        if (ranking.size() >= 2 && !r.practice) {
            PlayerStats top = ranking.get(0);
            PlayerStats low = ranking.get(ranking.size() - 1);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.chat.run_mvp",
                    top.name, Scoring.grade(top.score), Scoring.hp(top.score),
                    low.name, Scoring.grade(low.score), Scoring.hp(low.score)), false);
        }
    }

    // ------------------------------------------------------------------ données d'un joueur

    private static PlayerStats stats(ServerPlayer p) {
        PlayerStats st = BY_ID.get(p.getUUID());
        if (st == null) {
            st = new PlayerStats();
            st.id = p.getUUID().toString();
            st.name = p.getGameProfile().getName();
            run.players.add(st);
            BY_ID.put(p.getUUID(), st);
        }
        return st;
    }

    private static boolean tracked(@Nullable Entity e) {
        return run != null && e instanceof ServerPlayer && !(e instanceof FakePlayer)
                && RewindServer.phase() == RewindPhase.PLAYING;
    }

    /** Quelque chose a change dans la run (acte de la quête...) : les clients la recevront tout de suite. */
    static void touch() {
        dirty = true;
        urgent = true;
    }

    /** Appelé par SharedHealth : PV réellement regagnés par ce joueur. */
    public static void onHeal(ServerPlayer p, float gained) {
        if (!tracked(p) || gained <= 0.0F) return;
        stats(p).healed += gained;
        dirty = true;
    }

    // ------------------------------------------------------------------ événements

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent e) {
        if (run == null || e.getAmount() <= 0.0F || RewindServer.phase() != RewindPhase.PLAYING) return;

        LivingEntity target = e.getEntity();
        // On ne compte que les PV reellement perdus : /kill, le vide... infligent Float.MAX_VALUE de degats.
        float amount = Math.min(e.getAmount(), Math.max(0.0F, target.getHealth()));
        if (amount <= 0.0F) return;
        DamageSource source = e.getSource();
        Entity attacker = source.getEntity();

        if (tracked(target)) {
            ServerPlayer victim = (ServerPlayer) target;
            PlayerStats st = stats(victim);
            st.taken += amount;
            st.biggest = Math.max(st.biggest, amount);
            Cause cause = classify(source, victim);
            st.causes[cause.ordinal()] += amount;
            ServerPlayer friend = tracked(attacker) && attacker != victim ? (ServerPlayer) attacker : null;
            if (friend != null) stats(friend).friendly += amount;
            DirectorBrain.onDamage(victim, amount, cause, friend);

            run.noHit = Math.max(run.noHit, run.ticks - lastDamageTick);
            lastDamageTick = run.ticks;
            dirty = true;
            urgent = true;
        } else if (tracked(attacker) && !(target instanceof Player)) {
            stats((ServerPlayer) attacker).dealt += amount;
            dirty = true;
        }
    }

    private static Cause classify(DamageSource s, ServerPlayer victim) {
        Entity src = s.getEntity();
        if (src instanceof Player && src != victim) return Cause.PLAYER;
        if (s.is(DamageTypeTags.IS_EXPLOSION)) return Cause.EXPLOSION;
        if (s.is(DamageTypeTags.IS_PROJECTILE)) return Cause.PROJECTILE;
        if (s.is(DamageTypeTags.IS_FALL)) return Cause.FALL;
        if (s.is(DamageTypeTags.IS_FIRE)) return Cause.FIRE;
        if (s.is(DamageTypeTags.IS_DROWNING)) return Cause.DROWN;
        if (s.is(DamageTypes.FELL_OUT_OF_WORLD)) return Cause.VOID;
        if (s.is(DamageTypes.STARVE)) return Cause.STARVE;
        if (src instanceof LivingEntity) return Cause.MOB;
        return Cause.OTHER;
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (run == null || !(e.getEntity() instanceof Enemy) || RewindServer.phase() != RewindPhase.PLAYING) return;
        Entity killer = e.getSource().getEntity();
        if (tracked(killer)) {
            stats((ServerPlayer) killer).kills++;
            dirty = true;
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (tracked(e.getPlayer())) {
            stats((ServerPlayer) e.getPlayer()).blocks++;
            dirty = true;
        }
    }

    // ------------------------------------------------------------------ tick

    /** À chaque tick serveur pendant la partie. */
    public static void tick(MinecraftServer server) {
        if (run == null) return;
        run.ticks++;
        QuestTracker.tick(server, run);
        SideQuests.tick(server, run);
        Compass.tick(server, run.ticks);

        boolean sample = run.ticks % 10 == 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer) continue;
            PlayerStats st = stats(p);
            st.ticks++;
            if (sample) {
                Vec3 now = p.position();
                Vec3 last = LAST_POS.put(p.getUUID(), now);
                if (last != null) {
                    double d = Math.hypot(now.x - last.x, now.z - last.z);
                    if (d > 0.01 && d < 50.0) { // au-delà : téléportation, portail...
                        st.distance += (float) d;
                        dirty = true;
                    }
                }
            }
        }

        sinceSend++;
        if (dirty && (urgent || sinceSend >= LIVE_INTERVAL_TICKS)) {
            sendAll(server, false);
            dirty = false;
            urgent = false;
            sinceSend = 0;
        }
        if (++sinceSave >= SAVE_INTERVAL_TICKS) {
            sinceSave = 0;
            StatsStore.saveCurrent(dir, run);
        }
    }

    // ------------------------------------------------------------------ envoi aux clients

    /** Historique + run en cours pour un joueur qui vient de se connecter. */
    public static void sendTo(ServerPlayer p) {
        byte[] data = build(true);
        if (data != null) Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.StatsMsg(data));
    }

    private static void sendAll(MinecraftServer server, boolean withHistory) {
        if (server.getPlayerList() == null || server.getPlayerList().getPlayers().isEmpty()) return;
        byte[] data = build(withHistory);
        if (data != null) Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.StatsMsg(data));
    }

    @Nullable
    private static byte[] build(boolean withHistory) {
        StatsPayload payload = new StatsPayload();
        payload.history = withHistory;
        if (run != null) {
            run.hp = SharedHealth.pool();
            run.hpMax = SharedHealth.max();
            Scoring.apply(run); // notes en direct
            payload.current = run;
        }
        int count = Math.min(history.size(), SENT_RUNS);
        try {
            while (true) {
                if (withHistory) payload.runs = new ArrayList<>(history.subList(history.size() - count, history.size()));
                byte[] data = StatsCodec.encode(payload);
                if (data.length < 900_000 || count <= 5) return data;
                count /= 2; // énorme historique : on envoie moins de runs
            }
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Envoi des stats impossible : {}", ex.toString());
            return null;
        }
    }
}
