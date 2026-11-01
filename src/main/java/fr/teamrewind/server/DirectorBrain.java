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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Le cerveau du Directeur : il decide QUAND il parle et ce qu'il dit. L'affichage (fenetre pixel-art, voix, chat) est
 * cote client ({@code fr.teamrewind.client.DirectorPopup}) ; ici on n'envoie que des cles de traduction.
 *
 * Deux facons de parler, toutes deux volontairement rares :
 * <ul>
 *   <li>le TUTORIEL : neuf chapitres qui racontent le mod comme une histoire d'horreur (vie partagee, soins, registre,
 *       frayeurs, replay, vote, renaissance...). Chaque joueur avance a son rythme ; la progression est gardee dans
 *       {@code teamrewind/director.json}, donc elle survit aux resets du monde. Jamais en plein combat, jamais deux
 *       apparitions a moins de 45 secondes.</li>
 *   <li>les PIQUES : vie basse, gros coup, tir ami, jalons de survie, critique du tableau des scores... Un delai minimum
 *       commun a toute l'equipe, un plafond par run et une probabilite reglable (config {@code [director]}).</li>
 * </ul>
 * Tout se passe sur le thread serveur.
 */
public final class DirectorBrain {
    private DirectorBrain() {}

    private static final String P = "teamrewind.director.";
    private static final int SEC = 20;
    private static final int CHAPTERS = 10;
    private static final int ALL_SEEN = (1 << CHAPTERS) - 1;
    private static final int[] MILESTONES = {10, 20, 30, 45, 60, 90, 120};
    private static final long NEVER = -1_000_000L;
    private static final long AWAY_MS = 20L * 60L * 1000L;

    private static final Random RND = new Random();

    // ------------------------------------------------------------------ sauvegarde

    /** Progression d'un joueur (serialisee en JSON). */
    static final class Progress {
        public String name = "";
        /** Un bit par chapitre vu (bit n = chapitre n). */
        public int seen;
        public int joins;
        public long lastSeen;
    }

    static final class Store {
        public int version = 1;
        public Map<String, Progress> players = new LinkedHashMap<>();
    }

    private static Store store = new Store();
    private static Path file;
    private static boolean dirty;

    // ------------------------------------------------------------------ etat de la session

    /** {@code end} : a delivrer pendant le replay/vote ; sinon pendant la partie. {@code quiet} : silence minimum (ticks) exige du joueur. */
    private record Pending(long due, boolean end, long quiet, Packets.DirectorMsg msg) {}

    private static MinecraftServer server;
    private static long clock;
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Long> lastShown = new HashMap<>();
    private static final Map<UUID, Long> lastTutorial = new HashMap<>();
    private static final Map<UUID, Long> lastHurt = new HashMap<>();
    private static final Map<UUID, Integer> playTicks = new HashMap<>();
    private static final Map<UUID, Float> friendlyAcc = new HashMap<>();
    private static final Set<UUID> friendlyRoasted = new HashSet<>();

    private static long lastRoast = NEVER;
    private static int roastsThisRun;
    private static boolean lowSaid;
    private static boolean criticalSaid;
    private static int nextMilestone;
    private static int nextReview;
    private static long deathClock = -1L;
    private static long firstVoteClock = -1L;
    private static boolean laggardSaid;
    /** La run en cours a commence apres une mort ou un reset : le chapitre "Renaissance" peut avoir lieu. */
    private static boolean rebirthRun;
    /** Dernier acte de la quete franchi (ou debut de la run) : si rien ne bouge pendant longtemps, il pousse l'equipe. */
    private static long lastQuestClock;

    // ==================================================================================
    //  Cycle de vie
    // ==================================================================================

    public static void onServerStarting(MinecraftServer srv) {
        server = srv;
        file = StatsStore.dir(srv.getServerDirectory().toPath()).resolve("director.json");
        load();
        clock = 0L;
        PENDING.clear();
        lastShown.clear();
        lastTutorial.clear();
        lastHurt.clear();
        playTicks.clear();
        resetRun(false);
    }

    public static void onServerStopping() {
        save();
        server = null;
    }

    /** Nouvelle run (apres un reset, une mort ou un /rewind abort). */
    public static void onNewRun(boolean afterDeath) {
        PENDING.clear();
        resetRun(afterDeath);
    }

    private static void resetRun(boolean rebirth) {
        lastRoast = clock; // pas de pique dans les premieres minutes
        roastsThisRun = 0;
        lowSaid = false;
        criticalSaid = false;
        nextMilestone = 0;
        nextReview = 6 * 60 * SEC;
        friendlyAcc.clear();
        friendlyRoasted.clear();
        deathClock = -1L;
        firstVoteClock = -1L;
        laggardSaid = false;
        rebirthRun = rebirth;
        lastQuestClock = clock;
    }

    // ==================================================================================
    //  Evenements
    // ==================================================================================

    public static void onLogin(ServerPlayer p) {
        if (server == null || p instanceof FakePlayer) return;
        Progress pr = progress(p);
        long now = System.currentTimeMillis();
        boolean returning = pr.joins > 0 && pr.lastSeen > 0L && now - pr.lastSeen > AWAY_MS;
        pr.joins++;
        pr.lastSeen = now;
        pr.name = p.getGameProfile().getName();
        dirty = true;
        lastTutorial.put(p.getUUID(), clock); // les chapitres suivants se comptent a partir de l'arrivee

        if (returning && (pr.seen & (1 << 3)) != 0 && RewindServer.phase() == RewindPhase.PLAYING && roast()) {
            later(25 * SEC, false, say(-1, line(P + "roast.join", pr.name)));
        }
    }

    public static void onLogout(UUID id) {
        Progress pr = store.players.get(id.toString());
        if (pr != null) {
            pr.lastSeen = System.currentTimeMillis();
            dirty = true;
        }
    }

    public static void onVote(ServerPlayer p) {
        if (firstVoteClock < 0L) firstVoteClock = clock;
    }

    /** Appele par RunTracker a chaque degat reel subi par un joueur. */
    public static void onDamage(ServerPlayer victim, float amount, Cause cause, @Nullable ServerPlayer attacker) {
        if (server == null || !enabled()) return;
        lastHurt.put(victim.getUUID(), clock);
        String victimName = victim.getGameProfile().getName();

        if (attacker != null && attacker != victim) { // tir ami
            UUID aid = attacker.getUUID();
            float acc = friendlyAcc.merge(aid, amount, Float::sum);
            if (acc >= 2.0F && !friendlyRoasted.contains(aid) && roast()) {
                friendlyRoasted.add(aid);
                later(2 * SEC, false, say(-1, line(P + "roast.friendly",
                        attacker.getGameProfile().getName(), victimName, Scoring.hp(acc))));
            }
            return;
        }
        float bigAt = Math.max(5.0F, SharedHealth.max() * 0.30F);
        if (amount >= bigAt && roast()) {
            later(3 * SEC, false, say(-1, line(P + "roast.bighit" + suffix(cause), victimName, Scoring.hp(amount))));
        }
    }


    /**
     * Un acte de la quete du Dragon vient d'etre franchi : le Directeur commente (froidement, jamais en felicitant) et
     * annonce l'acte suivant. Ces repliques ne comptent pas dans le quota de piques : il n'y en a que neuf par run.
     */
    public static void onQuest(Quest q, @Nullable ServerPlayer by, RunRecord run) {
        lastQuestClock = clock;
        if (server == null || !enabled() || !Config.DIRECTOR_ROASTS.get()) return;
        String who = by == null ? "?" : by.getGameProfile().getName();
        String time = Scoring.time(run.ticks);
        List<Packets.DirectorMsg.Line> lines = new ArrayList<>();
        lines.add(line(P + "quest." + q.key, who, time));
        if (q != Quest.DRAGON) {
            Quest next = Quest.next(run);
            if (next != null) {
                lines.add(line(P + "quest.next", "@lang:" + next.nameKey(), "@lang:" + next.hintKey(), next.roman()));
            }
        }
        // 3 s de decalage : le bandeau de l'acte, au centre de l'ecran, passe d'abord
        later(3 * SEC, false, 0L, say(-1, lines.toArray(new Packets.DirectorMsg.Line[0])));
    }

    /** Rien n'avance depuis longtemps : il pousse l'equipe vers l'acte suivant (compte comme une pique). */
    private static void stallHint(RunRecord run) {
        if (!QuestTracker.enabled() || !Quest.tracked(run) || clock - lastQuestClock < 18L * 60L * SEC) return;
        Quest next = Quest.next(run);
        if (next == null) return;
        lastQuestClock = clock; // pas de repetition avant 18 minutes de plus
        if (roast()) {
            later(SEC, false, say(-1, line(P + "quest.stall", "@lang:" + next.nameKey(), "@lang:" + next.hintKey(),
                    Long.toString((clock - startClockOf(run)) / (60L * SEC)))));
        }
    }

    private static long startClockOf(RunRecord run) {
        return clock - run.ticks;
    }

    /** La run vient de se terminer : critique du tableau des scores quelques secondes apres la mort. */
    public static void onRunEnd(MinecraftServer srv, ServerPlayer victim, RunRecord done, int previousBestTicks) {
        deathClock = clock;
        rebirthRun = false;
        laggardSaid = false;
        firstVoteClock = -1L;
        PENDING.clear(); // les piques de la partie n'ont plus de sens devant le replay
        if (!enabled() || !Config.DIRECTOR_ROASTS.get()) return;

        List<Packets.DirectorMsg.Line> lines = new ArrayList<>();
        String time = Scoring.time(done.ticks);
        String grade = Scoring.grade(done.score);
        String victimName = victim.getGameProfile().getName();
        if (done.victory) {
            lines.add(line(P + "roast.end.victory", time, grade));
            lines.add(line(P + "roast.end.victory2", victimName, Scoring.hp(done.score)));
        } else if (done.practice) {
            lines.add(line(P + "roast.end.practice"));
        } else {
            String bucket = switch (grade) {
                case "S", "A", "B" -> "good";
                case "C", "D" -> "mid";
                default -> "bad";
            };
            lines.add(line(P + "roast.end." + bucket, time, grade));
            if (Quest.tracked(done)) { // "vous n'etes meme pas alles jusqu'au Nether"
                int n = Quest.doneCount(done);
                String qb = n == 0 ? "q0" : n <= 3 ? "q1" : n <= 6 ? "q2" : "q3";
                Quest next = Quest.next(done);
                lines.add(line(P + "roast.end." + qb, Integer.toString(n), Integer.toString(Quest.VALUES.length),
                        next == null ? "?" : "@lang:" + next.nameKey(), time));
            }
            if (done.players.size() <= 1) {
                lines.add(line(P + "roast.end.solo", victimName));
            } else if (previousBestTicks > 0 && done.ticks > previousBestTicks) {
                lines.add(line(P + "roast.end.record", time, Scoring.time(previousBestTicks)));
            } else {
                lines.add(line(P + "roast.end.fatal", victimName));
            }
        }
        later(9 * SEC, true, say(-1, lines.toArray(new Packets.DirectorMsg.Line[0])));
    }

    // ==================================================================================
    //  Tick
    // ==================================================================================

    /** A appeler a chaque tick serveur, dans toutes les phases. */
    public static void tick(MinecraftServer srv) {
        if (server == null) return;
        clock++;
        if (!PENDING.isEmpty()) deliverDue();
        if (clock % SEC != 0L) return;

        if (dirty && clock % (60L * SEC) == 0L) save();
        if (!enabled()) return;
        switch (RewindServer.phase()) {
            case PLAYING -> playing();
            case DEAD -> dead();
            default -> { }
        }
    }

    private static void playing() {
        List<ServerPlayer> players = realPlayers();
        for (ServerPlayer p : players) {
            if (!p.isSpectator() && p.isAlive()) playTicks.merge(p.getUUID(), SEC, Integer::sum);
        }
        if (Config.DIRECTOR_TUTORIAL.get()) {
            for (ServerPlayer p : players) tutorial(p, true);
        }
        RunRecord run = RunTracker.current();
        if (run == null || !Config.DIRECTOR_ROASTS.get()) return;

        // vie de l'equipe
        double frac = poolFraction();
        if (frac < 0.12 && !criticalSaid) {
            criticalSaid = true;
            lowSaid = true;
            if (roast()) later(2 * SEC, false, say(-1, line(P + "roast.critical", Scoring.hp(currentHp()))));
        } else if (frac < 0.35 && !lowSaid) {
            lowSaid = true;
            if (roast()) later(2 * SEC, false, say(-1, line(P + "roast.lowhp", Scoring.hp(currentHp()))));
        }
        if (frac > 0.6) lowSaid = false;
        if (frac > 0.5) criticalSaid = false;

        // jalons de survie
        int reached = -1;
        while (nextMilestone < MILESTONES.length && run.ticks >= MILESTONES[nextMilestone] * 1200) {
            reached = MILESTONES[nextMilestone++];
        }
        if (reached > 0 && roast()) {
            later(SEC, false, say(-1, line(P + "roast.milestone", Integer.toString(reached))));
        }

        stallHint(run);

        // critique du tableau des scores en cours de run
        if (run.ticks >= nextReview) {
            nextReview = run.ticks + 8 * 60 * SEC;
            review(run);
        }
    }

    /** Un bouclier ou un fantome ? Il regarde le tableau et se moque de qui le merite. */
    private static void review(RunRecord run) {
        if (run.players.size() < 2) return;
        double total = run.totalTaken();
        if (total < 8.0) return;
        PlayerStats top = null;
        PlayerStats ghost = null;
        for (PlayerStats s : run.players) {
            if (top == null || s.taken > top.taken) top = s;
            if (s.taken < 0.05F && total >= 12.0) ghost = s;
        }
        List<Packets.DirectorMsg> options = new ArrayList<>();
        if (top != null && top.taken >= 6.0F && top.taken / total >= 0.6) {
            options.add(say(-1, line(P + "roast.hog", top.name, Long.toString(Math.round(top.taken / total * 100.0)))));
        }
        if (ghost != null) options.add(say(-1, line(P + "roast.ghost", ghost.name)));
        if (options.isEmpty() || !roast()) return;
        later(SEC, false, options.get(RND.nextInt(options.size())));
    }

    private static void dead() {
        List<ServerPlayer> players = realPlayers();
        if (Config.DIRECTOR_TUTORIAL.get()) {
            for (ServerPlayer p : players) tutorial(p, false);
        }
        // quelqu'un traine pour allumer sa bougie
        if (!laggardSaid && firstVoteClock >= 0L && clock - firstVoteClock >= 45L * SEC && Config.DIRECTOR_ROASTS.get()) {
            laggardSaid = true;
            List<String> missing = RewindServer.missingVoters();
            if (!missing.isEmpty() && missing.size() <= 3 && roastIgnoringGap()) {
                send(players, say(-1, line(P + "roast.vote.laggard", String.join(", ", missing))), 0L);
            }
        }
    }

    // ==================================================================================
    //  Tutoriel
    // ==================================================================================

    private static void tutorial(ServerPlayer p, boolean playing) {
        Progress pr = progress(p);
        UUID id = p.getUUID();
        if (playing) {
            if (p.isSpectator() || !p.isAlive()) return;
            if (clock - lastShown.getOrDefault(id, NEVER) < 45L * SEC) return; // jamais deux apparitions rapprochees
            if (!calm(p)) return; // jamais en plein combat
        }
        for (int ch = 0; ch < CHAPTERS; ch++) {
            if (seen(pr, ch) || !due(ch, p, pr, playing)) continue;
            pr.seen |= 1 << ch;
            dirty = true;
            lastTutorial.put(id, clock);
            send(p, chapter(ch, p));
            return;
        }
    }

    private static boolean due(int ch, ServerPlayer p, Progress pr, boolean playing) {
        UUID id = p.getUUID();
        long since = clock - lastTutorial.getOrDefault(id, NEVER);
        boolean dead = !playing && RewindServer.phase() == RewindPhase.DEAD;
        return switch (ch) {
            case 0 -> playing && playTicks.getOrDefault(id, 0) >= 15 * SEC;
            case 1 -> playing && seen(pr, 0) && since >= 100L * SEC;
            case 2 -> playing && seen(pr, 1) && seen(pr, 9) && since >= 110L * SEC && (poolFraction() <= 0.8 || since >= 240L * SEC);
            case 3 -> playing && seen(pr, 2) && since >= 150L * SEC;
            case 4 -> playing && seen(pr, 3) && since >= 200L * SEC;
            case 5 -> dead && deathClock >= 0L && clock - deathClock >= 10L * SEC;
            case 6 -> dead && seen(pr, 5) && since >= 30L * SEC && !RewindServer.hasVoted(id);
            case 7 -> playing && rebirthRun && seen(pr, 5) && runTicks() >= 8 * SEC;
            case 8 -> playing && seen(pr, 4) && seen(pr, 7) && since >= 240L * SEC;
            case 9 -> playing && seen(pr, 1) && since >= 90L * SEC;
            default -> false;
        };
    }

    /** Un chapitre est considere comme vu s'il l'est, ou s'il n'a pas de sens avec la config du serveur. */
    private static boolean seen(Progress pr, int ch) {
        if ((pr.seen & (1 << ch)) != 0) return true;
        if (ch == 1) return !SharedHealth.enabled();
        if (ch == 4) return !Config.SCARES_ENABLED.get();
        if (ch == 9) return !QuestTracker.enabled();
        return false;
    }

    private static Packets.DirectorMsg chapter(int ch, ServerPlayer p) {
        String name = p.getGameProfile().getName();
        return switch (ch) {
            case 0 -> say(0, line(P + "ch0.1", name), line(P + "ch0.2"), line(P + "ch0.3"));
            case 1 -> say(1, line(P + "ch1.1"), line(P + "ch1.2"), line(P + "ch1.3"));
            case 2 -> naturalRegenOn()
                    ? say(2, line(P + "ch2b.1"), line(P + "ch2b.2"))
                    : say(2, line(P + "ch2a.1"), line(P + "ch2a.2"));
            case 3 -> say(3, line(P + "ch3.1", "@key:key.teamrewind.stats"), line(P + "ch3.2", name), line(P + "ch3.3"));
            case 4 -> say(4, line(P + "ch4.1"), line(P + "ch4.2"), line(P + "ch4.3"));
            case 5 -> say(5, line(P + "ch5.1"), line(P + "ch5.2"), line(P + "ch5.3", "@key:key.teamrewind.filter"));
            case 6 -> say(6, line(P + "ch6.1", name), line(P + "ch6.2", "@key:key.teamrewind.vote"), line(P + "ch6.3"));
            case 7 -> say(7, line(P + "ch7.1"), line(P + "ch7.2"));
            case 9 -> say(9, line(P + "ch9.1"), line(P + "ch9.2"), line(P + "ch9.3", "@key:key.teamrewind.stats"));
            default -> say(8, line(P + "ch8.1"), line(P + "ch8.2"));
        };
    }

    // ==================================================================================
    //  Commandes
    // ==================================================================================

    /** /rewind director skip : le joueur ne veut plus du tutoriel. */
    public static void skipTutorial(ServerPlayer p) {
        Progress pr = progress(p);
        pr.seen = ALL_SEEN;
        dirty = true;
        send(p, say(-1, line(P + "cmd.skip")));
    }

    /** /rewind director again : reprendre l'histoire depuis le debut. */
    public static void restartTutorial(ServerPlayer p) {
        Progress pr = progress(p);
        pr.seen = 0;
        dirty = true;
        lastTutorial.put(p.getUUID(), clock);
        playTicks.put(p.getUUID(), 0);
        send(p, say(-1, line(P + "cmd.again")));
    }

    /** /rewind director test [chapitre] : un chapitre (ou une pique au hasard) tout de suite, sans toucher a la progression. */
    public static void test(ServerPlayer p, int chapter) {
        if (chapter >= 0 && chapter < CHAPTERS) {
            send(p, chapter(chapter, p));
            return;
        }
        String name = p.getGameProfile().getName();
        List<Packets.DirectorMsg> samples = List.of(
                say(-1, line(P + "roast.lowhp", "6.5")),
                say(-1, line(P + "roast.critical", "2.0")),
                say(-1, line(P + "roast.bighit.fall", name, "9.0")),
                say(-1, line(P + "roast.friendly", name, "Steve", "4.0")),
                say(-1, line(P + "roast.hog", name, "72")),
                say(-1, line(P + "roast.milestone", "20")),
                say(-1, line(P + "roast.end.bad", "4:12", "F"), line(P + "roast.end.fatal", name)));
        send(p, samples.get(RND.nextInt(samples.size())));
    }

    /** /rewind director reset : tout le monde recommence l'histoire. */
    public static void resetAll() {
        store.players.clear();
        dirty = true;
        save();
    }

    // ==================================================================================
    //  Aides
    // ==================================================================================

    private static boolean enabled() {
        return Config.DIRECTOR_ENABLED.get();
    }

    /** Tire au sort si une pique a lieu et, si oui, reserve le creneau (delai commun a toute l'equipe + plafond par run). */
    private static boolean roast() {
        if (!Config.DIRECTOR_ROASTS.get() || roastsThisRun >= Config.DIRECTOR_MAX_ROASTS.get()) return false;
        if (clock - lastRoast < Config.DIRECTOR_GAP_SECONDS.get() * 20L) return false;
        return rollAndReserve();
    }

    /** Comme {@link #roast()} mais sans le delai (la pique des retardataires du vote, deja tres encadree). */
    private static boolean roastIgnoringGap() {
        if (!Config.DIRECTOR_ROASTS.get()) return false;
        return rollAndReserve();
    }

    private static boolean rollAndReserve() {
        double chance = switch (Config.DIRECTOR_FREQUENCY.get()) {
            case 1 -> 0.35;
            case 3 -> 1.0;
            default -> 0.65;
        };
        if (RND.nextDouble() >= chance) return false;
        lastRoast = clock;
        roastsThisRun++;
        return true;
    }

    private static void later(int ticks, boolean end, Packets.DirectorMsg msg) {
        later(ticks, end, end ? 0L : 15L * SEC, msg);
    }

    private static void later(int ticks, boolean end, long quiet, Packets.DirectorMsg msg) {
        PENDING.add(new Pending(clock + ticks, end, quiet, msg));
    }

    private static void deliverDue() {
        RewindPhase phase = RewindServer.phase();
        Iterator<Pending> it = PENDING.iterator();
        List<Pending> due = new ArrayList<>();
        while (it.hasNext()) {
            Pending pe = it.next();
            if (pe.due() > clock) continue;
            it.remove();
            due.add(pe);
        }
        for (Pending pe : due) {
            boolean ok = pe.end() ? phase == RewindPhase.DEAD || phase == RewindPhase.RESTARTING : phase == RewindPhase.PLAYING;
            if (!ok || !enabled()) continue;
            // une pique ne coupe pas la parole : ceux qui viennent de l'entendre (tutoriel) la ratent
            send(realPlayers(), pe.msg(), pe.quiet());
        }
    }

    private static void send(List<ServerPlayer> players, Packets.DirectorMsg msg, long minQuietTicks) {
        for (ServerPlayer p : players) {
            if (clock - lastShown.getOrDefault(p.getUUID(), NEVER) < minQuietTicks) continue;
            send(p, msg);
        }
    }

    private static void send(ServerPlayer p, Packets.DirectorMsg msg) {
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
        lastShown.put(p.getUUID(), clock);
    }

    private static List<ServerPlayer> realPlayers() {
        List<ServerPlayer> out = new ArrayList<>();
        if (server == null) return out;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p instanceof FakePlayer)) out.add(p);
        }
        return out;
    }

    private static Packets.DirectorMsg.Line line(String key, String... args) {
        return new Packets.DirectorMsg.Line(key, RND.nextInt(1 << 20), Packets.DirectorMsg.MOOD_COLD, List.of(args));
    }

    private static Packets.DirectorMsg say(int chapter, Packets.DirectorMsg.Line... lines) {
        return new Packets.DirectorMsg(chapter, List.of(lines));
    }

    private static String suffix(Cause c) {
        return switch (c) {
            case FALL -> ".fall";
            case EXPLOSION -> ".explosion";
            case FIRE -> ".fire";
            case PROJECTILE -> ".projectile";
            case DROWN -> ".drown";
            case MOB -> ".mob";
            default -> "";
        };
    }

    /** Pas de monstre a proximite et pas de coup recu depuis quelques secondes. */
    private static boolean calm(ServerPlayer p) {
        if (clock - lastHurt.getOrDefault(p.getUUID(), NEVER) < 8L * SEC) return false;
        return p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(14.0), Monster::isAlive).isEmpty();
    }

    private static boolean naturalRegenOn() {
        return server == null || server.getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
    }

    private static int runTicks() {
        RunRecord r = RunTracker.current();
        return r == null ? 0 : r.ticks;
    }

    /** Vie restante de l'equipe, entre 0 et 1. */
    private static double poolFraction() {
        if (SharedHealth.enabled() && SharedHealth.max() > 0.0F) {
            return Math.max(0.0, Math.min(1.0, SharedHealth.pool() / SharedHealth.max()));
        }
        double low = 1.0;
        for (ServerPlayer p : realPlayers()) {
            if (p.getMaxHealth() > 0.0F) low = Math.min(low, p.getHealth() / p.getMaxHealth());
        }
        return Math.max(0.0, Math.min(1.0, low));
    }

    /** PV restants (a afficher dans une pique). */
    private static float currentHp() {
        if (SharedHealth.enabled()) return Math.max(0.0F, SharedHealth.pool());
        float low = Float.MAX_VALUE;
        for (ServerPlayer p : realPlayers()) low = Math.min(low, p.getHealth());
        return low == Float.MAX_VALUE ? 0.0F : low;
    }

    private static Progress progress(ServerPlayer p) {
        Progress pr = store.players.get(p.getUUID().toString());
        if (pr == null) {
            pr = new Progress();
            pr.name = p.getGameProfile().getName();
            store.players.put(p.getUUID().toString(), pr);
            dirty = true;
        }
        return pr;
    }

    // ==================================================================================
    //  Fichier
    // ==================================================================================

    private static void load() {
        store = new Store();
        if (file == null || !Files.isRegularFile(file)) return;
        try {
            Store s = StatsCodec.fromJson(Files.readString(file, StandardCharsets.UTF_8), Store.class);
            if (s.players != null) store = s;
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] director.json illisible, le Directeur repart de zero : {}", ex.toString());
            store = new Store();
        }
    }

    private static void save() {
        dirty = false;
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, StatsCodec.toJson(store), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Ecriture de {} impossible : {}", file, ex.toString());
        }
    }
}
