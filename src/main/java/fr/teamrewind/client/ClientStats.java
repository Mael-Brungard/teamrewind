package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import fr.teamrewind.stats.StatsCodec;
import fr.teamrewind.stats.StatsPayload;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/** Statistiques reçues du serveur : run en cours, historique, carrières, et petites bulles "-3.5 PV". */
public final class ClientStats {
    private ClientStats() {}

    /** Résumé d'un joueur sur toutes les runs (hors essais). */
    public static final class Career {
        public final String id;
        public String name = "";
        public int runs;
        public int mvp;
        public int boulet;
        public int kills;
        public int blocks;
        public double scoreSum;
        public float best;
        public float taken;
        public float healed;
        public float friendly;

        Career(String id) {
            this.id = id;
        }

        public float average() {
            return runs == 0 ? 0.0F : (float) (scoreSum / runs);
        }
    }

    /** Une bulle de dégâts qui monte à l'écran. */
    public record Popup(float amount, String name, long at) {}

    @Nullable
    public static RunRecord current;
    public static List<RunRecord> history = List.of();
    public static List<Career> careers = List.of();
    public static final ArrayDeque<Popup> POPUPS = new ArrayDeque<>();
    /** Les experiences du Directeur de la run en cours (communes a toute l'equipe), dans l'ordre de la run. */
    public static List<Packets.ExperimentsMsg.Entry> experiments = List.of();
    /** La "surveillance" du Directeur (jauges de besoin, repit) et le moment ou elle a ete recue. */
    public static Packets.ExperimentsMsg.Watch watch = Packets.ExperimentsMsg.Watch.NONE;
    private static long watchStamp;
    /** Joueurs de la run en cours, du meilleur au moins bon (recalculé à chaque message, pas à chaque image). */
    private static List<PlayerStats> ranking = List.of();

    private static long liveStamp;

    public static List<PlayerStats> ranking() {
        return ranking;
    }

    /** Enregistre l'etat des experiences recu du serveur. */
    public static void setExperiments(Packets.ExperimentsMsg msg) {
        experiments = msg.entries();
        watch = msg.watch();
        watchStamp = System.nanoTime();
    }

    /** Secondes avant que le Directeur puisse proposer une experience (decompte local entre deux messages), ou -1. */
    public static int nextInSeconds() {
        if (watch.nextIn() < 0) return -1;
        long elapsed = (System.nanoTime() - watchStamp) / 1_000_000_000L;
        return (int) Math.max(0L, watch.nextIn() - elapsed);
    }

    /** L'experience en cours, ou null. */
    @Nullable
    public static Packets.ExperimentsMsg.Entry activeExperiment() {
        for (Packets.ExperimentsMsg.Entry e : experiments) {
            if (e.state() == 1) return e;
        }
        return null;
    }

    public static void reset() {
        ranking = List.of();
        current = null;
        history = List.of();
        careers = List.of();
        experiments = List.of();
        watch = Packets.ExperimentsMsg.Watch.NONE;
        CompassHud.clear();
        ExpToast.clear();
        POPUPS.clear();
    }

    public static void onMessage(byte[] data) {
        StatsPayload pl;
        try {
            pl = StatsCodec.decode(data);
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Stats illisibles : {}", ex.toString());
            return;
        }

        if (pl.history) {
            history = pl.runs == null ? List.of() : new ArrayList<>(pl.runs);
            careers = computeCareers(history);
            current = pl.current;
            POPUPS.clear();
        } else if (pl.current != null) {
            addPopups(current, pl.current);
            current = pl.current;
        }
        ranking = current == null ? List.of() : Scoring.ranking(current);
        liveStamp = System.nanoTime();
    }

    /** Ticks de la run affichés, avancés en continu entre deux messages du serveur. */
    public static double liveTicks() {
        RunRecord r = current;
        if (r == null) return 0.0;
        double extra = ClientState.phase == RewindPhase.PLAYING ? (System.nanoTime() - liveStamp) / 50_000_000.0 : 0.0;
        return r.ticks + Math.min(extra, 100.0);
    }

    /** Dernière run terminée (essai compris), ou null. */
    @Nullable
    public static RunRecord last() {
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    // ------------------------------------------------------------------ bulles de dégâts

    private static void addPopups(@Nullable RunRecord before, RunRecord now) {
        if (before == null || before.number != now.number) return;
        Map<String, Float> old = new HashMap<>();
        for (PlayerStats p : before.players) old.put(p.id, p.taken);
        long t = System.nanoTime();
        float worst = 0.0F;
        for (PlayerStats p : now.players) {
            float prev = old.getOrDefault(p.id, p.taken);
            if (p.taken - prev >= 0.05F) {
                POPUPS.addLast(new Popup(p.taken - prev, p.name, t));
                worst = Math.max(worst, p.taken - prev);
            }
        }
        if (worst > 0.0F) HorrorFx.onDamage(worst);
        while (POPUPS.size() > 6) POPUPS.pollFirst();
    }

    // ------------------------------------------------------------------ carrières

    private static List<Career> computeCareers(List<RunRecord> runs) {
        Map<String, Career> map = new LinkedHashMap<>();
        for (RunRecord r : runs) {
            if (r.practice) continue;
            for (PlayerStats p : r.players) {
                Career c = map.computeIfAbsent(p.id, Career::new);
                c.name = p.name;
                c.runs++;
                c.scoreSum += p.score;
                c.best = Math.max(c.best, p.score);
                c.taken += p.taken;
                c.healed += p.healed;
                c.friendly += p.friendly;
                c.kills += p.kills;
                c.blocks += p.blocks;
                if (p.awards.contains("mvp")) c.mvp++;
                if (p.awards.contains("boulet")) c.boulet++;
            }
        }
        List<Career> list = new ArrayList<>(map.values());
        list.sort((a, b) -> {
            int c = Float.compare(b.average(), a.average());
            return c != 0 ? c : Integer.compare(b.runs, a.runs);
        });
        return list;
    }
}
