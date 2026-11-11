package fr.teamrewind.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.replay.ReplayData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import fr.teamrewind.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Machine a etats cote serveur :
 *
 * <pre>
 * PLAYING --(un joueur "meurt")--> DEAD --(tout le monde a vote)--> RESTARTING --> arret + suppression du monde
 *    ^                                                                                      |
 *    |                                                                                      v
 *    +------------ (tous les joueurs sont reconnectes, ou delai ecoule) ------------ WAITING (nouveau monde)
 * </pre>
 *
 * Hors PLAYING : les joueurs sont invulnerables et en spectateur, les mobs sont geles.
 * En PLAYING le serveur enregistre (ServerRecorder) ; a la mort il envoie le replay a tous les joueurs
 * et tient l'horloge partagee (ReplaySession). Le rendu est cote client (fr.teamrewind.client).
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class RewindServer {
    /** Fichiers poses a la racine du serveur, a cote de restart.flag (lu par le script de boucle). */
    private static final String RESTART_FLAG = "restart.flag";
    private static final String EXPECTED_FILE = "rewind-expected.txt";
    /** Au-dela, la liste des joueurs attendus est consideree comme perimee (serveur relance a la main plus tard). */
    private static final long EXPECTED_MAX_AGE_MS = 15L * 60L * 1000L;

    private static RewindPhase phase = RewindPhase.PLAYING;
    private static final Set<UUID> votes = new HashSet<>();
    /** Joueurs presents avant le reset : on attend qu'ils soient tous revenus (phase WAITING). */
    private static final Set<UUID> expected = new HashSet<>();
    /** Mode de jeu de chacun avant le passage en spectateur, pour le rendre apres un abort / le demarrage. */
    private static final Map<UUID, GameType> previousModes = new HashMap<>();

    /** Position d'un joueur avant qu'on le rapproche du lieu de la mort (pour la lui rendre apres un abort). */
    private record SavedPos(ResourceKey<Level> dim, double x, double y, double z, float yRot, float xRot) {}

    private static final Map<UUID, SavedPos> previousPos = new HashMap<>();
    /** Lieu de la mort : tous les spectateurs y sont rassembles pour voir le vrai decor pendant le replay. */
    private static ResourceKey<Level> gatherDim;
    private static Vec3 gatherPos;

    private static ServerBossEvent bossBar;
    private static MinecraftServer server;

    private static int deadTicks;
    private static int restartTicks;
    private static int waitTicks;
    /** Dernier etat du vote envoye aux clients : on ne renvoie que s'il a change. */
    private static int lastVotes = -1;
    private static int lastNeeded = -1;

    /** Compte a rebours de depart (ticks restants) ; -1 = pas en cours. Seulement pendant WAITING. */
    private static int countdownTicks = -1;
    private static int countdownTotal;
    /** Point de depart du nouveau monde, trouve au premier besoin (WAITING) ; null tant qu'on ne l'a pas cherche. */
    @Nullable
    private static BlockPos waitAnchor;
    /** Jusqu'a quel tick serveur les degats de chute et d'etouffement sont ignores (apres le depart). */
    private static long graceUntil;
    private static int sinceConfine;

    private static boolean wipeOnStop;
    private static Path pendingServerDir;
    private static Path pendingWorldDir;

    private RewindServer() {}

    public static RewindPhase phase() {
        return phase;
    }

    // =====================================================================================
    //  Cycle de vie du serveur
    // =====================================================================================

    /** Avant le chargement du monde : c'est le moment de remettre en place les donnees du telephone gardees au reset. */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent e) {
        PhoneKeeper.onAboutToStart(e.getServer());
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent e) {
        server = e.getServer();
        phase = RewindPhase.PLAYING;
        votes.clear();
        expected.clear();
        previousModes.clear();
        previousPos.clear();
        gatherDim = null;
        gatherPos = null;
        ServerRecorder.clear();
        ReplaySession.clear();
        FearDirector.reset();
        DirectorBrain.onServerStarting(e.getServer());
        PhoneKeeper.onServerStarting(e.getServer());
        fr.teamrewind.phone.PhoneService.onServerStarting(e.getServer());
        deadTicks = 0;
        restartTicks = 0;
        waitTicks = 0;
        countdownTicks = -1;
        waitAnchor = null;
        graceUntil = 0L;
        lastVotes = -1;
        lastNeeded = -1;
        wipeOnStop = false;
        pendingServerDir = null;
        pendingWorldDir = null;
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }

        // Serveur relance apres un reset : on attend tout le monde pour demarrer ensemble.
        loadExpectedPlayers(e.getServer().getServerDirectory().toPath().resolve(EXPECTED_FILE));
        if (!expected.isEmpty() && Config.WAIT_FOR_PLAYERS.get()) {
            phase = RewindPhase.WAITING;
            bossBar = new ServerBossEvent(
                    Component.translatable("teamrewind.bossbar.waiting", 0, expected.size()),
                    BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
            bossBar.setProgress(0.0F);
            TeamRewind.LOGGER.info("[Team Rewind] Nouveau monde : attente de {} joueur(s) avant de demarrer.", expected.size());
        } else {
            expected.clear();
        }

        // Historique des runs ; la run elle-même ne démarre qu'au départ de la partie si on attend des joueurs.
        RunTracker.onServerStarting(e.getServer(), phase == RewindPhase.WAITING);

        // Un monde neuf a perdu les gamerules du precedent : on remet celles de la config (naturalRegeneration=false...).
        WorldRules.apply(e.getServer());
    }

    private static void loadExpectedPlayers(Path file) {
        if (!Files.isRegularFile(file)) return;
        try {
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis();
            if (age <= EXPECTED_MAX_AGE_MS) {
                for (String line : Files.readAllLines(file)) {
                    try {
                        expected.add(UUID.fromString(line.trim()));
                    } catch (IllegalArgumentException ignored) {
                        // ligne vide ou invalide
                    }
                }
            }
            Files.delete(file);
        } catch (IOException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Lecture de {} impossible : {}", file.getFileName(), ex.toString());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent e) {
        PhoneKeeper.onServerStopping(e.getServer());
        fr.teamrewind.phone.PhoneService.onServerStopping();
        RunTracker.onServerStopping();
        DirectorBrain.onServerStopping();
        if (wipeOnStop) {
            pendingServerDir = e.getServer().getServerDirectory().toPath();
            pendingWorldDir = e.getServer().getWorldPath(LevelResource.ROOT);
        }
    }

    /**
     * Le monde est ferme a ce stade : on peut le vider sans risque. Priorite la plus basse : tous les autres mods ont fini
     * d'ecrire leurs fichiers (CrazyPhone vide ses photos a l'arret du serveur) avant la copie du telephone et l'effacement.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerStopped(ServerStoppedEvent e) {
        if (wipeOnStop && pendingWorldDir != null && pendingServerDir != null) {
            PhoneKeeper.backup(pendingServerDir, pendingWorldDir); // les donnees de CrazyPhone survivent au reset
            if (!Config.PHONE_KEEP.get()) fr.teamrewind.phone.PhoneStore.wipeFiles(pendingServerDir); // telephone remis a zero a chaque run
            try {
                WorldWiper.wipe(pendingServerDir, pendingWorldDir, Config.ARCHIVE_OLD_WORLD.get(), Config.PRESERVED_FOLDERS.get());
                TeamRewind.LOGGER.info("[Team Rewind] Monde reinitialise ({}).", pendingWorldDir);
            } catch (Exception ex) {
                TeamRewind.LOGGER.error("[Team Rewind] ECHEC de la suppression du monde : {}", ex.toString());
                // On retire les fichiers : le script de boucle s'arrete et tu vois l'erreur,
                // au lieu de relancer l'ancien monde en attendant des joueurs qui ne viendront pas.
                deleteQuietly(pendingServerDir.resolve(RESTART_FLAG));
                deleteQuietly(pendingServerDir.resolve(EXPECTED_FILE));
            }
        }
        wipeOnStop = false;
        server = null;
        fr.teamrewind.phone.PhoneService.onServerStopped();
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // rien de plus a faire
        }
    }

    // =====================================================================================
    //  Interception de la mort
    // =====================================================================================

    /**
     * Point d'entree principal : on annule TOUTE mort de joueur (HIGHEST => avant les autres mods,
     * y compris ton mod de synchro des PV qui pourrait tuer les autres joueurs).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;

        if (phase == RewindPhase.PLAYING) {
            trigger(player, e.getSource());
        }
        e.setCanceled(true);
        player.setHealth(player.getMaxHealth());
    }

    /** Hors PLAYING, personne ne prend de degats. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer)) return;
        if (phase != RewindPhase.PLAYING) {
            e.setCanceled(true);
        } else if (server != null && server.getTickCount() < graceUntil) {
            // juste apres le depart : pas de degats de chute ni d'etouffement (point de depart mal place)
            DamageSource src = e.getSource();
            if (src.is(DamageTypes.FALL) || src.is(DamageTypes.IN_WALL) || src.is(DamageTypes.FLY_INTO_WALL)) {
                e.setCanceled(true);
            }
        }
    }

    /** Gele tous les mobs (tout ce qui est LivingEntity sauf les joueurs) hors PLAYING. */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent e) {
        if (phase == RewindPhase.PLAYING) return;
        LivingEntity entity = e.getEntity();
        if (entity.level().isClientSide() || entity instanceof Player) return;
        e.setCanceled(true);
    }

    /**
     * API publique : declenche la "mort de l'equipe". Si ton mod de synchro des PV fait mourir
     * les joueurs par un autre moyen que LivingDeathEvent, appelle cette methode.
     */
    public static void trigger(ServerPlayer victim, @Nullable DamageSource source) {
        if (server == null || phase != RewindPhase.PLAYING) return;
        Component message = source != null
                ? source.getLocalizedDeathMessage(victim)
                : Component.translatable("teamrewind.death.unknown", victim.getDisplayName());
        endPlaying(victim, message, false);
    }

    /**
     * Le Dragon est tombe : la run se termine en VICTOIRE. Meme deroulement qu'une mort (replay des derniers instants,
     * vote pour recommencer), mais la note est celle d'une victoire et les ecrans changent de ton.
     */
    public static void victory(ServerPlayer slayer) {
        if (server == null || phase != RewindPhase.PLAYING) return;
        endPlaying(slayer, Component.translatable("teamrewind.victory.message", slayer.getDisplayName()), true);
    }

    private static void endPlaying(ServerPlayer victim, Component message, boolean victory) {

        // Derniere image du replay : l'instant exact de la mort, avant de tout figer.
        ServerRecorder.tick(server);
        List<ReplayData.Frame> recorded = ServerRecorder.snapshot();
        ServerRecorder.clear();

        phase = RewindPhase.DEAD;
        FearDirector.reset();
        votes.clear();
        deadTicks = 0;
        lastVotes = -1;
        lastNeeded = -1;

        RunTracker.endRun(server, victim, message, victory); // notes + historique + annonce dans le chat

        gatherDim = victim.level().dimension();
        gatherPos = victim.position();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer p : players) {
            freeze(p);
            gather(p);
        }

        if (bossBar != null) bossBar.removeAllPlayers();
        bossBar = new ServerBossEvent(
                Component.translatable("teamrewind.bossbar.votes", 0, players.size()),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        bossBar.setProgress(0.0F);
        for (ServerPlayer p : players) bossBar.addPlayer(p);

        for (ServerPlayer p : players) {
            p.playNotifySound((victory ? ModSounds.UI_QUEST : ModSounds.DEATH_STINGER).get(), SoundSource.MASTER, 1.0F, 1.0F);
        }
        ReplaySession.start(server, victim, message, recorded, victory); // annonce de la mort + replay + horloge
        server.getPlayerList().broadcastSystemMessage(message, false);
        broadcastVotes(true);

        TeamRewind.LOGGER.info("[Team Rewind] {} ({}). En attente des votes.",
                victory ? "Victoire : le Dragon est tombe" : "Equipe morte", victim.getGameProfile().getName());
    }

    /**
     * Rapproche un joueur du lieu de la mort (meme dimension, a moins de 48 blocs) : le replay est joue
     * sur le vrai decor, qui doit donc etre charge chez lui.
     */
    private static void gather(ServerPlayer p) {
        if (server == null || gatherDim == null || gatherPos == null) return;
        boolean sameDim = p.level().dimension().equals(gatherDim);
        if (sameDim && p.position().distanceToSqr(gatherPos) <= 48.0 * 48.0) return;
        ServerLevel target = server.getLevel(gatherDim);
        if (target == null) return;
        previousPos.putIfAbsent(p.getUUID(),
                new SavedPos(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        p.teleportTo(target, gatherPos.x, gatherPos.y, gatherPos.z, p.getYRot(), p.getXRot());
    }

    private static void freeze(ServerPlayer p) {
        GameType current = p.gameMode.getGameModeForPlayer();
        if (current != GameType.SPECTATOR) previousModes.put(p.getUUID(), current);
        p.setHealth(p.getMaxHealth());
        p.setRemainingFireTicks(0);
        p.removeAllEffects();
        p.setGameMode(GameType.SPECTATOR);
    }

    // =====================================================================================
    //  Tick serveur
    // =====================================================================================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || server == null) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers();

        DirectorBrain.tick(server); // le Directeur parle dans toutes les phases
        fr.teamrewind.phone.PhoneService.tick(server, phase == RewindPhase.PLAYING);
        if (server.getTickCount() % 200 == 0) WorldRules.enforceDifficulty(server);
        switch (phase) {
            case PLAYING -> {
                SharedHealth.tick(server);
                FearDirector.tick(server);
                PhoneKeeper.tick(server);
                RunTracker.tick(server);
                ServerRecorder.tick(server);
                // Filet de securite : un autre mod a mis les PV a 0 sans passer par die().
                for (ServerPlayer p : players) {
                    if (p.getHealth() <= 0.0F) {
                        trigger(p, p.getLastDamageSource());
                        break;
                    }
                }
            }
            case DEAD -> {
                healAll(players);
                ReplaySession.tick();
                deadTicks++;
                if (deadTicks % 20 == 0) {
                    broadcastVotes(false); // ne renvoie que si quelqu'un s'est (de)connecte entre-temps
                    checkAllVoted();
                }
                int timeout = Config.VOTE_TIMEOUT_SECONDS.get();
                if (phase == RewindPhase.DEAD && timeout > 0 && deadTicks >= timeout * 20) {
                    startRestart();
                }
            }
            case RESTARTING -> {
                healAll(players);
                ReplaySession.tick();
                if (restartTicks > 0 && restartTicks % 20 == 0) {
                    int seconds = restartTicks / 20;
                    if (bossBar != null) {
                        bossBar.setName(Component.translatable("teamrewind.bossbar.restarting", seconds));
                    }
                    Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.PhaseMsg(RewindPhase.RESTARTING, seconds));
                }
                if (--restartTicks <= 0) {
                    doRestart();
                }
            }
            case WAITING -> {
                if (++sinceConfine >= 5) { // 4 fois par seconde : on garde tout le monde pres du point de depart
                    sinceConfine = 0;
                    keepNearSpawn(players, countdownTicks >= 0 ? 6.0 : Config.WAIT_RADIUS.get());
                }
                if (countdownTicks >= 0) {
                    tickCountdown();
                } else {
                    waitTicks++;
                    if (waitTicks % 20 == 0) {
                        int present = broadcastWaiting(players);
                        if (present >= expected.size() || waitTicks >= Config.WAIT_TIMEOUT_SECONDS.get() * 20) {
                            beginCountdown();
                        }
                    }
                }
            }
        }
    }

    private static void healAll(List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
    }

    // =====================================================================================
    //  Vote
    // =====================================================================================

    public static void castVote(ServerPlayer p) {
        if (server == null || phase != RewindPhase.DEAD) {
            p.sendSystemMessage(Component.translatable("teamrewind.chat.no_vote"));
            return;
        }
        if (!votes.add(p.getUUID())) return;
        DirectorBrain.onVote(p);

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("teamrewind.chat.voted", p.getDisplayName(), countVotes(players), players.size()),
                false);
        broadcastVotes(true); // le joueur doit voir son propre vote confirme
        checkAllVoted();
    }

    /** Ce joueur a-t-il deja allume sa bougie ? */
    static boolean hasVoted(UUID id) {
        return votes.contains(id);
    }

    /** Noms des joueurs connectes qui n'ont pas encore vote. */
    static List<String> missingVoters() {
        List<String> out = new ArrayList<>();
        if (server == null) return out;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!votes.contains(p.getUUID())) out.add(p.getGameProfile().getName());
        }
        return out;
    }

    private static int countVotes(List<ServerPlayer> players) {
        int n = 0;
        for (ServerPlayer p : players) {
            if (votes.contains(p.getUUID())) n++;
        }
        return n;
    }

    /** Envoie l'etat du vote a chaque joueur. Sans {@code force}, ne fait rien si le decompte n'a pas change. */
    private static void broadcastVotes(boolean force) {
        if (server == null) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        int needed = players.size();
        int count = countVotes(players);
        if (!force && count == lastVotes && needed == lastNeeded) return;
        lastVotes = count;
        lastNeeded = needed;

        if (bossBar != null && phase == RewindPhase.DEAD) {
            bossBar.setName(Component.translatable("teamrewind.bossbar.votes", count, needed));
            bossBar.setProgress(needed == 0 ? 0.0F : (float) count / needed);
        }
        for (ServerPlayer p : players) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                    new Packets.VotesMsg(count, needed, votes.contains(p.getUUID())));
        }
    }

    private static void checkAllVoted() {
        if (server == null || phase != RewindPhase.DEAD) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        for (ServerPlayer p : players) {
            if (!votes.contains(p.getUUID())) return;
        }
        startRestart();
    }

    // =====================================================================================
    //  Redemarrage
    // =====================================================================================

    private static void startRestart() {
        if (server == null || phase == RewindPhase.RESTARTING) return;
        phase = RewindPhase.RESTARTING;
        int seconds = Config.RESTART_COUNTDOWN_SECONDS.get();
        restartTicks = Math.max(1, seconds * 20);
        if (bossBar != null) {
            bossBar.setName(Component.translatable("teamrewind.bossbar.restarting", seconds));
            bossBar.setProgress(1.0F);
        }
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.PhaseMsg(RewindPhase.RESTARTING, seconds));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.playNotifySound(ModSounds.WORLD_RUMBLE.get(), SoundSource.MASTER, 1.0F, 1.0F);
        }
    }

    private static void doRestart() {
        if (server == null) return;

        if (!server.isDedicatedServer() || !Config.ENABLE_WORLD_RESET.get()) {
            abort(Component.translatable("teamrewind.chat.reset_unavailable"));
            return;
        }

        Path dir = server.getServerDirectory().toPath();
        try {
            Files.writeString(dir.resolve(RESTART_FLAG), "restart");
        } catch (IOException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Impossible d'ecrire {} : {}", RESTART_FLAG, ex.toString());
            abort(Component.translatable("teamrewind.chat.reset_failed"));
            return;
        }

        // Liste des joueurs a attendre dans le nouveau monde (facultatif : sans elle, le jeu demarre directement).
        try {
            StringBuilder sb = new StringBuilder();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                sb.append(p.getUUID()).append('\n');
            }
            Files.writeString(dir.resolve(EXPECTED_FILE), sb.toString());
        } catch (IOException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Impossible d'ecrire {} (pas d'attente des joueurs) : {}", EXPECTED_FILE, ex.toString());
        }

        wipeOnStop = true;
        TeamRewind.LOGGER.info("[Team Rewind] Arret du serveur pour reinitialiser le monde...");
        server.halt(false);
    }

    /**
     * Annule tout et rend la main aux joueurs : reset impossible, /rewind abort,
     * ou fin de la phase d'attente apres un reset.
     */
    public static void abort(@Nullable Component reason) {
        if (server == null) return;
        boolean newRun = phase != RewindPhase.PLAYING; // /rewind abort en pleine partie ne coupe pas la run
        boolean wasWaiting = phase == RewindPhase.WAITING;
        phase = RewindPhase.PLAYING;
        votes.clear();
        expected.clear();
        waitTicks = 0;
        countdownTicks = -1;
        lastVotes = -1;
        lastNeeded = -1;
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }
        ReplaySession.clear();
        ServerRecorder.clear();
        GameType fallback = server.getDefaultGameType();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.setGameMode(previousModes.getOrDefault(p.getUUID(), fallback));
            SavedPos saved = previousPos.get(p.getUUID());
            if (saved != null) { // on rend leur place a ceux qu'on avait rapproches du lieu de la mort
                ServerLevel level = server.getLevel(saved.dim());
                if (level != null) p.teleportTo(level, saved.x(), saved.y(), saved.z(), saved.yRot(), saved.xRot());
            }
            if (reason != null) p.sendSystemMessage(reason);
        }
        previousModes.clear();
        previousPos.clear();
        gatherDim = null;
        gatherPos = null;
        if (wasWaiting) {
            placeAllSafely(); // sol plein, pas de chute ni d'etouffement
            graceUntil = server.getTickCount() + Config.SPAWN_PROTECTION_SECONDS.get() * 20L;
        }
        waitAnchor = null;
        if (newRun) {
            FearDirector.reset();
            DirectorBrain.onNewRun(true); // la run qui commence suit une mort ou un reset
            PhoneKeeper.onNewRun();
            WorldRules.apply(server); // nouvelle run : les regles de la config s'appliquent aussi sans reset du monde
            RunTracker.startRun(server);
        }
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.PhaseMsg(RewindPhase.PLAYING, 0));
    }

    // =====================================================================================
    //  Attente des joueurs apres le reset
    // =====================================================================================

    /** Met a jour la barre et les clients ; renvoie le nombre de joueurs attendus deja reconnectes. */
    private static int broadcastWaiting(List<ServerPlayer> players) {
        int needed = expected.size();
        int present = 0;
        for (ServerPlayer p : players) {
            if (expected.contains(p.getUUID())) present++;
        }
        if (bossBar != null) {
            bossBar.setName(Component.translatable("teamrewind.bossbar.waiting", present, needed));
            bossBar.setProgress(needed == 0 ? 1.0F : (float) present / needed);
        }
        for (ServerPlayer p : players) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.VotesMsg(present, needed, false));
        }
        return present;
    }

    /** Joueurs reels connectes (sans les faux joueurs d'autres mods). */
    private static List<ServerPlayer> humans() {
        List<ServerPlayer> out = new ArrayList<>();
        if (server == null) return out;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p instanceof FakePlayer)) out.add(p);
        }
        return out;
    }

    /** Le point de depart du nouveau monde : un endroit sur pres du spawn, cherche une seule fois. */
    private static BlockPos anchor() {
        if (waitAnchor == null) {
            ServerLevel overworld = server.overworld();
            BlockPos spawn = overworld.getSharedSpawnPos();
            BlockPos safe = SafeSpawn.find(overworld, spawn, 32);
            waitAnchor = safe != null ? safe : spawn;
        }
        return waitAnchor;
    }

    /** Pose le joueur sur sa place (numero {@code index} sur {@code count}) autour du point de depart. */
    private static void placeAtSpawn(ServerPlayer p, int index, int count) {
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        SafeSpawn.place(p, overworld, SafeSpawn.ringSpot(overworld, anchor(), index, count, 2.5));
    }

    /** Tout le monde au sol, en lieu sur, en cercle autour du point de depart. */
    private static void placeAllSafely() {
        List<ServerPlayer> players = humans();
        for (int i = 0; i < players.size(); i++) placeAtSpawn(players.get(i), i, players.size());
    }

    /** Pendant l'attente : personne ne s'eloigne du point de depart. */
    private static void keepNearSpawn(List<ServerPlayer> players, double radius) {
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        BlockPos center = anchor();
        for (ServerPlayer p : players) {
            if (p instanceof FakePlayer) continue;
            if (SafeSpawn.confine(p, overworld, center, radius)) {
                p.displayClientMessage(Component.translatable("teamrewind.waiting.limit").withStyle(ChatFormatting.DARK_RED), true);
            }
        }
    }

    /**
     * Tout le monde est la (ou delai ecoule) : compte a rebours de quelques secondes, tous au sol autour du point de depart,
     * puis le depart (voir {@link #release()}). Sans effet si le compte a rebours est deja en cours.
     */
    private static void beginCountdown() {
        if (server == null || phase != RewindPhase.WAITING || countdownTicks >= 0) return;
        int seconds = Config.START_COUNTDOWN_SECONDS.get();
        if (seconds <= 0) {
            release();
            return;
        }
        placeAllSafely();
        countdownTotal = seconds * 20;
        countdownTicks = countdownTotal;
        TeamRewind.LOGGER.info("[Team Rewind] Depart dans {} secondes.", seconds);
    }

    private static void tickCountdown() {
        if (countdownTicks <= 0) {
            release();
            return;
        }
        if (countdownTicks % 20 == 0) {
            int seconds = countdownTicks / 20;
            if (bossBar != null) {
                bossBar.setName(Component.translatable("teamrewind.bossbar.countdown", seconds));
                bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, (float) countdownTicks / countdownTotal)));
            }
            Component number = Component.literal(Integer.toString(seconds)).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            for (ServerPlayer p : humans()) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 16, 4));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("teamrewind.countdown.sub")));
                p.connection.send(new ClientboundSetTitleTextPacket(number));
                p.playNotifySound(ModSounds.UI_COUNTDOWN.get(), SoundSource.MASTER, 1.0F, 1.0F);
            }
        }
        countdownTicks--;
    }

    /** Fin du compte a rebours (ou depart force) : tous les joueurs demarrent au meme instant, poses en lieu sur. */
    private static void release() {
        if (server == null || phase != RewindPhase.WAITING) return;
        TeamRewind.LOGGER.info("[Team Rewind] Depart de la partie.");
        abort(null);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 15));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("teamrewind.title.go")));
            p.playNotifySound(ModSounds.WORLD_AWAKEN.get(), SoundSource.MASTER, 1.0F, 1.0F);
        }
    }

    // =====================================================================================
    //  Connexions
    // =====================================================================================

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (server == null || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        RunTracker.sendTo(p); // historique + run en cours
        DirectorBrain.onLogin(p);
        PhoneKeeper.onLogin(p);
        fr.teamrewind.phone.PhoneService.onLogin(p);
        SideQuests.sendTo(p); // les dossiers d'experiences (communs a toute l'equipe)
        if (phase == RewindPhase.PLAYING) return;

        // Arrive en plein replay / vote / attente : spectateur, barre, etat courant.
        boolean inReplay = phase == RewindPhase.DEAD || phase == RewindPhase.RESTARTING;
        if (inReplay) {
            freeze(p); // garde son mode de jeu d'avant pour le lui rendre apres un abort
            gather(p);
            ReplaySession.sendTo(p); // avant PhaseMsg : l'annonce de la mort remet la phase du client sur DEAD
        } else {
            p.setGameMode(GameType.SPECTATOR);
            if (phase == RewindPhase.WAITING) { // monde neuf : on le pose pres du point de depart, pas n'importe ou
                List<ServerPlayer> all = humans();
                placeAtSpawn(p, Math.max(0, all.indexOf(p)), Math.max(1, all.size()));
            }
        }
        if (bossBar != null) bossBar.addPlayer(p);
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.PhaseMsg(phase, Math.max(0, restartTicks / 20)));

        if (phase == RewindPhase.WAITING) {
            int present = broadcastWaiting(server.getPlayerList().getPlayers());
            if (present >= expected.size()) beginCountdown(); // le dernier joueur attendu vient d'arriver
        } else {
            broadcastVotes(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        votes.remove(p.getUUID());
        DirectorBrain.onLogout(p.getUUID());
        fr.teamrewind.phone.PhoneService.onLogout(p);
        if (bossBar != null) bossBar.removePlayer(p);
        // Le recalcul "tout le monde a vote ?" se fait au prochain tick de DEAD (toutes les secondes).
    }

    // =====================================================================================
    //  Commandes
    // =====================================================================================

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("rewind")
                .then(Commands.literal("vote").executes(ctx -> {
                    castVote(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("test").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    trigger(p, p.level().damageSources().generic());
                    return 1;
                }))
                .then(Commands.literal("force").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    if (phase == RewindPhase.DEAD) {
                        startRestart();
                    } else if (phase == RewindPhase.WAITING) {
                        if (countdownTicks >= 0) release(); // un second /rewind force coupe le compte a rebours
                        else beginCountdown();
                    } else {
                        ctx.getSource().sendFailure(Component.translatable("teamrewind.chat.no_vote"));
                    }
                    return 1;
                }))
                .then(Commands.literal("abort").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    abort(null);
                    return 1;
                }))
                .then(Commands.literal("story")
                        .executes(ctx -> {
                            if (!DirectorBrain.story(ctx.getSource().getPlayerOrException())) {
                                ctx.getSource().sendFailure(Component.translatable("teamrewind.director.cmd.disabled"));
                                return 0;
                            }
                            return 1;
                        })
                        .then(Commands.literal("all").requires(s -> s.hasPermission(2)).executes(ctx -> {
                            int n = DirectorBrain.storyAll();
                            if (n == 0) {
                                ctx.getSource().sendFailure(Component.translatable("teamrewind.director.cmd.disabled"));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.director.cmd.story_all", n), true);
                            return n;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            DirectorBrain.stopStory(ctx.getSource().getPlayerOrException());
                            return 1;
                        })))
                .then(Commands.literal("director")
                        .then(Commands.literal("skip").executes(ctx -> {
                            DirectorBrain.skipTutorial(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("again").executes(ctx -> {
                            DirectorBrain.restartTutorial(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("test").requires(s -> s.hasPermission(2))
                                .executes(ctx -> {
                                    DirectorBrain.test(ctx.getSource().getPlayerOrException(), -1);
                                    return 1;
                                })
                                .then(Commands.argument("chapter", IntegerArgumentType.integer(0, 7)).executes(ctx -> {
                                    DirectorBrain.test(ctx.getSource().getPlayerOrException(),
                                            IntegerArgumentType.getInteger(ctx, "chapter"));
                                    return 1;
                                })))
                        .then(Commands.literal("reset").requires(s -> s.hasPermission(3)).executes(ctx -> {
                            DirectorBrain.resetAll();
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.director.cmd.reset"), true);
                            return 1;
                        })))
                .then(Commands.literal("quest")
                        .executes(ctx -> {
                            QuestTracker.report(ctx.getSource());
                            return 1;
                        })
                        .then(Commands.literal("complete").requires(s -> s.hasPermission(2))
                                .then(Commands.argument("step", IntegerArgumentType.integer(1, 9)).executes(ctx -> {
                                    QuestTracker.force(ctx.getSource().getPlayerOrException(),
                                            IntegerArgumentType.getInteger(ctx, "step") - 1);
                                    return 1;
                                }))))
                .then(Commands.literal("scare").requires(s -> s.hasPermission(2))
                        .executes(ctx -> scare(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException()), "screamer"))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> scare(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), "screamer"))
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(FearDirector.TYPES, builder))
                                        .executes(ctx -> scare(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                StringArgumentType.getString(ctx, "type"))))))
                .then(Commands.literal("experiment")
                        .executes(ctx -> {
                            SideQuests.report(ctx.getSource());
                            return 1;
                        })
                        .then(Commands.literal("complete").requires(s -> s.hasPermission(2))
                                .executes(ctx -> SideQuests.forceComplete(ctx.getSource())))
                        .then(Commands.literal("skip").requires(s -> s.hasPermission(2))
                                .executes(ctx -> SideQuests.skip(ctx.getSource()))))
                .then(Commands.literal("resetall").requires(s -> s.hasPermission(3))
                        .executes(ctx -> {
                            ctx.getSource().sendFailure(Component.translatable("teamrewind.chat.resetall_warn"));
                            return 0;
                        })
                        .then(Commands.literal("confirm").executes(ctx -> {
                            RunTracker.resetAll(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.chat.resetall_done"), true);
                            DirectorBrain.startOver(); // l'histoire recommence : progression effacee, visite guidee pour tous
                            return 1;
                        })))
                .then(fr.teamrewind.phone.PhoneCommands.build())
                .then(Commands.literal("resetstats").requires(s -> s.hasPermission(3)).executes(ctx -> {
                    RunTracker.clearHistory(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.chat.stats_reset"), true);
                    return 1;
                })));
    }

    /** /rewind scare : declenche une frayeur (par defaut le screamer) sur les joueurs vises. */
    private static int scare(CommandSourceStack src, Collection<ServerPlayer> targets, String type) {
        String kind = type.toLowerCase(Locale.ROOT);
        if (!FearDirector.TYPES.contains(kind)) {
            src.sendFailure(Component.translatable("teamrewind.scare.cmd.unknown", type, String.join(", ", FearDirector.TYPES)));
            return 0;
        }
        int sent = 0;
        for (ServerPlayer p : targets) {
            if (p instanceof FakePlayer) continue;
            if (FearDirector.trigger(p, kind)) sent++;
        }
        final int count = sent;
        src.sendSuccess(() -> Component.translatable("teamrewind.scare.cmd.sent", count, kind), true);
        return sent;
    }
}
