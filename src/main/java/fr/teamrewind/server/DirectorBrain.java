package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.Cause;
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
 * Le cerveau du Directeur : il decide QUAND il parle et ce qu'il dit. L'affichage (bulle pixel-art, voix, chat) est
 * cote client ({@code fr.teamrewind.client.DirectorPopup}) ; ici on n'envoie que des cles de traduction.
 *
 * Il est volontairement discret. Il n'intervient que dans trois cas :
 * <ul>
 *   <li>une NOUVEAUTE : un mot d'accueil, la premiere fois que l'equipe saigne (regle des soins), la premiere mort
 *       (replay), le vote, la renaissance, et chaque acte de la quete du Dragon. Une seule fois par joueur : la progression
 *       est gardee dans {@code teamrewind/director.json} ;</li>
 *   <li>une ERREUR : tir ami, gros coup, vie critique, fin de run, retardataire du vote. Un delai minimum commun a toute
 *       l'equipe, un plafond par run et une probabilite reglable (config {@code [director]}) ;</li>
 *   <li>la commande {@code /rewind story} : la visite guidee du mod, a la demande, pour un joueur ou pour tous.</li>
 * </ul>
 * Jamais en plein combat, jamais deux apparitions a moins de 45 secondes, jamais pendant la visite guidee.
 * Tout se passe sur le thread serveur.
 */
public final class DirectorBrain {
    private DirectorBrain() {}

    private static final String P = "teamrewind.director.";
    private static final int SEC = 20;
    private static final int CHAPTERS = 8;
    /** Les astuces qui restent : 0 accueil, 2 soins, 5 replay, 6 vote, 7 renaissance (le reste est dans la visite guidee). */
    private static final int HINTS = (1 << 0) | (1 << 2) | (1 << 5) | (1 << 6) | (1 << 7);
    private static final int ALL_SEEN = HINTS;
    private static final long NEVER = -1_000_000L;
    /** Une phrase de la visite guidee dure environ ce temps a l'ecran (sert a ne pas la couper par une pique). */
    private static final int STORY_SECONDS_PER_LINE = 9;
    private static final int STORY_CHUNK = 5;

    private static final Random RND = new Random();

    // ------------------------------------------------------------------ sauvegarde

    /** Progression d'un joueur (serialisee en JSON). */
    static final class Progress {
        public String name = "";
        /** Un bit par astuce vue (bit n = chapitre n). */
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
    /** Joueurs qui suivent la visite guidee : jusqu'a quand (tick du Directeur). Personne ne les interrompt. */
    private static final Map<UUID, Long> storyUntil = new HashMap<>();

    private static long lastRoast = NEVER;
    private static int roastsThisRun;
    private static boolean lowSaid;
    private static boolean criticalSaid;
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
        storyUntil.clear();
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
        pr.joins++;
        pr.lastSeen = System.currentTimeMillis();
        pr.name = p.getGameProfile().getName();
        dirty = true;
        lastTutorial.put(p.getUUID(), clock); // l'accueil se compte a partir de l'arrivee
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
     * Un acte de la quete du Dragon vient d'etre franchi : le Directeur fait avancer son histoire (une etape du recit par
     * acte, du premier fer jusqu'au Dragon ; jamais de felicitations) et annonce l'acte suivant. Ces repliques ne comptent pas dans le quota de piques : il n'y en a que neuf par run.
     */
    public static void onQuest(Quest q, @Nullable ServerPlayer by, RunRecord run) {
        lastQuestClock = clock;
        if (server == null || !enabled() || !Config.DIRECTOR_ROASTS.get()) return;
        String who = by == null ? "?" : by.getGameProfile().getName();
        String time = Scoring.time(run.ticks);
        List<Packets.DirectorMsg.Line> lines = new ArrayList<>();
        // l'histoire avance d'un acte a chaque etape ; plus l'equipe a traine (plus de 1,7 fois le temps conseille), plus il est ordurier
        boolean slow = q != Quest.DRAGON && Quest.pace(run, q) < 0.6;
        lines.add(line(P + "quest." + q.key + (slow ? ".slow" : ""), who, time));
        if (q != Quest.DRAGON) {
            Quest next = Quest.next(run);
            if (next != null) {
                lines.add(line(P + "quest.next", "@lang:" + next.nameKey(), "@lang:" + next.hintKey(), next.roman()));
            }
        }
        // 3 s de decalage : le bandeau de l'acte, au centre de l'ecran, passe d'abord
        later(3 * SEC, false, 0L, say(-1, lines.toArray(new Packets.DirectorMsg.Line[0])));
    }

    /**
     * Le Directeur dit une phrase a toute l'equipe dans {@code delayTicks} (cle sous {@code teamrewind.director.}). Sert aux
     * experiences annexes (annonce, reussite) : ce n'est pas une pique, elle ne compte pas dans le quota.
     */
    static void speak(int delayTicks, String key, String... args) {
        if (server == null || !enabled()) return;
        later(delayTicks, false, 0L, say(-1, line(P + key, args)));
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

        stallHint(run);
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
        UUID id = p.getUUID();
        if (storyActive(id)) return; // la visite guidee est en cours
        Progress pr = progress(p);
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
            // la regle des soins : seulement quand l'equipe vient vraiment de saigner
            case 2 -> playing && seen(pr, 0) && since >= 90L * SEC && poolFraction() <= 0.8;
            case 5 -> dead && deathClock >= 0L && clock - deathClock >= 10L * SEC;
            case 6 -> dead && seen(pr, 5) && since >= 30L * SEC && !RewindServer.hasVoted(id);
            case 7 -> playing && rebirthRun && seen(pr, 5) && runTicks() >= 8 * SEC;
            default -> false;
        };
    }

    /** Une astuce est consideree comme vue si elle l'est, ou si elle n'existe plus (visite guidee). */
    private static boolean seen(Progress pr, int ch) {
        if ((HINTS & (1 << ch)) == 0) return true;
        return (pr.seen & (1 << ch)) != 0;
    }

    private static Packets.DirectorMsg chapter(int ch, ServerPlayer p) {
        String name = p.getGameProfile().getName();
        return switch (ch) {
            case 0 -> say(0, line(P + "ch0.1", name), line(P + "ch0.2"));
            case 2 -> say(2, line(P + (naturalRegenOn() ? "ch2b.1" : "ch2a.1")));
            case 5 -> say(5, line(P + "ch5.1"), line(P + "ch5.2", "@key:key.teamrewind.filter"));
            case 6 -> say(6, line(P + "ch6.1", "@key:key.teamrewind.vote", name));
            default -> say(7, line(P + "ch7.1"));
        };
    }

    // ==================================================================================
    //  Commandes
    // ==================================================================================

    /** /rewind director skip : le joueur ne veut plus des astuces. */
    public static void skipTutorial(ServerPlayer p) {
        Progress pr = progress(p);
        pr.seen = ALL_SEEN;
        dirty = true;
        send(p, say(-1, line(P + "cmd.skip")));
    }

    /** /rewind director again : les astuces redeviennent possibles (accueil, soins, replay, vote, renaissance). */
    public static void restartTutorial(ServerPlayer p) {
        Progress pr = progress(p);
        pr.seen = 0;
        dirty = true;
        lastTutorial.put(p.getUUID(), clock);
        playTicks.put(p.getUUID(), 0);
        send(p, say(-1, line(P + "cmd.again")));
    }

    /**
     * /rewind director test [astuce] : une astuce (0 accueil, 2 soins, 5 replay, 6 vote, 7 renaissance) ou une pique au
     * hasard tout de suite, sans toucher a la progression.
     */
    public static void test(ServerPlayer p, int hint) {
        if (hint >= 0 && hint < CHAPTERS && (HINTS & (1 << hint)) != 0) {
            send(p, chapter(hint, p));
            return;
        }
        String name = p.getGameProfile().getName();
        List<Packets.DirectorMsg> samples = List.of(
                say(-1, line(P + "roast.lowhp", "6.5")),
                say(-1, line(P + "roast.critical", "2.0")),
                say(-1, line(P + "roast.bighit.fall", name, "9.0")),
                say(-1, line(P + "roast.friendly", name, "Steve", "4.0")),
                say(-1, line(P + "roast.end.bad", "4:12", "F"), line(P + "roast.end.fatal", name)));
        send(p, samples.get(RND.nextInt(samples.size())));
    }

    /** /rewind director reset : tout le monde retrouve les astuces (la progression de chacun est effacee). */
    public static void resetAll() {
        store.players.clear();
        dirty = true;
        save();
    }

    // ------------------------------------------------------------------ visite guidee

    /**
     * /rewind story : la visite guidee. Le concept et les bases du mod, en une douzaine de phrases envoyees d'un coup
     * (le client les joue l'une apres l'autre) ; rien ne l'interrompt tant qu'elle dure. Chaque phrase est aussi dans le
     * chat, pour la relire.
     *
     * @return false si le Directeur est coupe dans la config
     */
    public static boolean story(ServerPlayer p) {
        if (!enabled()) return false;
        playStory(p, storyScript());
        return true;
    }

    /** La visite guidee pour toute l'equipe (/rewind story all). @return le nombre de joueurs concernes, 0 si le Directeur est coupe */
    public static int storyAll() {
        if (!enabled()) return 0;
        List<Packets.DirectorMsg> script = storyScript();
        List<ServerPlayer> players = realPlayers();
        for (ServerPlayer p : players) playStory(p, script);
        return players.size();
    }

    /** /rewind story stop : il se tait tout de suite (message vide = silence cote client). */
    public static void stopStory(ServerPlayer p) {
        storyUntil.remove(p.getUUID());
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.DirectorMsg(-1, List.of()));
    }

    private static boolean storyActive(UUID id) {
        return storyUntil.getOrDefault(id, 0L) > clock;
    }

    private static void playStory(ServerPlayer p, List<Packets.DirectorMsg> script) {
        // un message vide d'abord : il coupe ce que le Directeur disait, puis la visite commence
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.DirectorMsg(-1, List.of()));
        int lines = 0;
        for (Packets.DirectorMsg msg : script) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
            lines += msg.lines().size();
        }
        UUID id = p.getUUID();
        lastShown.put(id, clock);
        storyUntil.put(id, clock + (long) lines * STORY_SECONDS_PER_LINE * SEC + 10L * SEC);
        progress(p).seen |= 1; // le mot d'accueil serait redondant
        dirty = true;
    }

    /** Le scenario, adapte a la config du serveur (pas de frayeurs, de quete ou de vie partagee : les phrases disparaissent). */
    private static List<Packets.DirectorMsg> storyScript() {
        List<Packets.DirectorMsg.Line> l = new ArrayList<>();
        l.add(line(P + "story.intro"));
        l.add(line(P + "story.concept"));
        if (SharedHealth.enabled()) {
            l.add(line(P + "story.health"));
            l.add(line(P + (naturalRegenOn() ? "story.heal.b" : "story.heal.a")));
        }
        if (QuestTracker.enabled()) {
            l.add(line(P + "story.quest"));
            l.add(line(P + "story.score"));
        }
        l.add(line(P + "story.hud", "@key:key.teamrewind.stats"));
        if (Config.SCARES_ENABLED.get()) l.add(line(P + "story.scares"));
        l.add(line(P + "story.death"));
        l.add(line(P + "story.filters", "@key:key.teamrewind.filter"));
        l.add(line(P + "story.vote", "@key:key.teamrewind.vote"));
        l.add(line(P + "story.reborn"));
        l.add(line(P + "story.outro"));

        List<Packets.DirectorMsg> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i += STORY_CHUNK) {
            out.add(say(-1, l.subList(i, Math.min(l.size(), i + STORY_CHUNK)).toArray(new Packets.DirectorMsg.Line[0])));
        }
        return out;
    }

    /**
     * /rewind resetall confirm : apres la remise a zero des runs (RunTracker.resetAll), tout le monde repart du debut de
     * l'histoire : progression effacee, plus aucun souvenir des runs, et la visite guidee demarre pour ceux qui sont la.
     */
    public static void startOver() {
        PENDING.clear();
        store.players.clear();
        lastShown.clear();
        lastTutorial.clear();
        lastHurt.clear();
        playTicks.clear();
        storyUntil.clear();
        resetRun(false);
        dirty = true;
        save();
        if (server != null) storyAll();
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
            case 1 -> 0.25;
            case 3 -> 1.0;
            default -> 0.5;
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
            if (storyActive(p.getUUID())) continue; // jamais pendant la visite guidee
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
