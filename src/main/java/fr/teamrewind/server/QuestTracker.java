package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.PlayerStats;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.Scoring;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Suivi de la quête du Dragon (voir {@link Quest}) : une fois par seconde, regarde si un joueur vient de réussir
 * un des neuf actes, et le crédite à l'équipe.
 *
 * Détection : les progrès (advancements) vanilla de chaque joueur, plus l'inventaire pour l'Œil d'Ender, plus la mort du
 * Dragon (immédiate, sans attendre le progrès). Un acte déjà réussi quand le joueur est apparu dans la run (monde qui
 * n'a pas été effacé, joueur qui arrive avec d'anciens progrès) ne compte pas.
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class QuestTracker {
    private QuestTracker() {}

    private static final int CHECK_TICKS = 20;

    /** Actes que ce joueur avait déjà réussis quand on l'a vu pour la première fois dans cette run : ils ne comptent pas. */
    private static final Map<UUID, EnumSet<Quest>> BASELINE = new HashMap<>();
    /** Run reprise : les progrès existants sont adoptés au lieu d'être ignorés. */
    private static boolean adopt;
    private static int sinceCheck;
    /** Ticks avant d'enchaîner sur l'écran de victoire (le temps de voir le Dragon mourir) ; -1 = rien en attente. */
    private static int victoryCountdown = -1;
    @Nullable
    private static UUID victoryBy;

    public static boolean enabled() {
        return Config.QUEST_ENABLED.get();
    }

    /** Nouvelle run ({@code resumed} = run reprise après un redémarrage du serveur). */
    static void reset(boolean resumed) {
        SideQuests.reset(resumed); // les experiences du Directeur repartent avec la run
        BASELINE.clear();
        adopt = resumed;
        sinceCheck = 0;
        victoryCountdown = -1;
        victoryBy = null;
    }

    /**
     * Sans effacement du monde, les progrès des joueurs survivent d'une run à l'autre : on les retire (seulement ceux de
     * la quête) pour que les neuf actes puissent être refaits. Les joueurs absents sont couverts par {@link #BASELINE}.
     */
    static void revokeForNewRun(MinecraftServer server) {
        if (Config.ENABLE_WORLD_RESET.get()) return;
        try {
            CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
            for (Quest q : Quest.VALUES) {
                if (q.advancement == null) continue;
                server.getCommands().getDispatcher().execute("advancement revoke @a only " + q.advancement, source);
            }
        } catch (CommandSyntaxException | RuntimeException ex) {
            TeamRewind.LOGGER.debug("[Team Rewind] Progres de la quete non remis a zero : {}", ex.toString());
        }
    }

    // ------------------------------------------------------------------ tick

    /** A chaque tick de la partie (appelé par RunTracker). */
    static void tick(MinecraftServer server, RunRecord run) {
        if (victoryCountdown >= 0 && --victoryCountdown < 0) {
            ServerPlayer slayer = victoryBy == null ? null : server.getPlayerList().getPlayer(victoryBy);
            victoryBy = null;
            if (slayer == null && !server.getPlayerList().getPlayers().isEmpty()) slayer = server.getPlayerList().getPlayers().get(0);
            if (slayer != null && RewindServer.phase() == RewindPhase.PLAYING) RewindServer.victory(slayer);
        }
        if (!Quest.tracked(run) || ++sinceCheck < CHECK_TICKS) return;
        sinceCheck = 0;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer || p.isSpectator()) continue;
            EnumSet<Quest> base = BASELINE.get(p.getUUID());
            boolean first = base == null;
            if (first) {
                base = EnumSet.noneOf(Quest.class);
                BASELINE.put(p.getUUID(), base);
            }
            for (Quest q : Quest.VALUES) {
                if (Quest.done(run, q) || !reached(server, p, q)) continue;
                if (first && !adopt && q != Quest.EYE) { // acquis avant la run : ne compte pas
                    base.add(q);
                    continue;
                }
                if (base.contains(q)) continue;
                complete(server, run, q, p);
            }
        }
    }

    private static boolean reached(MinecraftServer server, ServerPlayer p, Quest q) {
        if (q == Quest.EYE) return holdsEnderEye(p);
        if (q.advancement == null) return false;
        Advancement adv = server.getAdvancements().getAdvancement(new ResourceLocation(q.advancement));
        return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
    }

    private static boolean holdsEnderEye(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) {
            if (s.is(Items.ENDER_EYE)) return true;
        }
        for (ItemStack s : p.getInventory().offhand) {
            if (s.is(Items.ENDER_EYE)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ mort du Dragon

    @SubscribeEvent
    public static void onDragonDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof EnderDragon dragon) || dragon.level().isClientSide()) return;
        RunRecord run = RunTracker.current();
        MinecraftServer server = dragon.getServer();
        if (run == null || server == null || !Quest.tracked(run) || RewindServer.phase() != RewindPhase.PLAYING) return;

        Entity src = e.getSource().getEntity();
        ServerPlayer by = null;
        if (src instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
            by = sp;
        } else {
            Player near = dragon.level().getNearestPlayer(dragon, 160.0);
            if (near instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) by = sp;
        }
        complete(server, run, Quest.DRAGON, by);
    }

    // ------------------------------------------------------------------ franchissement d'un acte

    /** L'équipe franchit l'acte {@code q} (grâce à {@code by}, qui peut être null). Sans effet s'il est déjà franchi. */
    static void complete(MinecraftServer server, RunRecord run, Quest q, @Nullable ServerPlayer by) {
        if (!Quest.tracked(run) || Quest.done(run, q)) return;
        int i = q.ordinal();
        run.questAt[i] = Math.max(0, run.ticks);
        run.questBy[i] = by == null ? "" : by.getUUID().toString();
        if (q == Quest.DRAGON) run.victory = true;
        RunTracker.touch();

        String who = by == null ? "" : by.getGameProfile().getName();
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), new Packets.QuestMsg(i, who, run.ticks, q == Quest.DRAGON));
        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.chat.quest",
                q.roman(), Component.translatable(q.nameKey()), who.isEmpty() ? "?" : who, Scoring.time(run.ticks)), false);
        TeamRewind.LOGGER.info("[Team Rewind] Quete : acte {} ({}) franchi par {} a {}.", q.roman(), q.key,
                who.isEmpty() ? "?" : who, Scoring.time(run.ticks));
        DirectorBrain.onQuest(q, by, run);
        Rewards.onQuest(by, q); // la petite recompense du palier, pour celui qui a franchi l'acte

        if (q == Quest.DRAGON && Config.END_RUN_ON_VICTORY.get()) {
            victoryBy = by == null ? null : by.getUUID();
            victoryCountdown = Config.VICTORY_DELAY_SECONDS.get() * 20;
        }
    }

    /** /rewind quest complete N : valide un acte à la main (test, ou un acte que le jeu n'a pas détecté). */
    public static void force(ServerPlayer p, int step) {
        RunRecord run = RunTracker.current();
        MinecraftServer server = p.getServer();
        if (run == null || server == null || step < 0 || step >= Quest.VALUES.length) return;
        complete(server, run, Quest.VALUES[step], p);
    }

    // ------------------------------------------------------------------ /rewind quest

    /** Affiche l'avancée dans le chat de celui qui tape la commande. */
    public static void report(CommandSourceStack source) {
        RunRecord run = RunTracker.current();
        if (run == null || !Quest.tracked(run)) {
            source.sendFailure(Component.translatable("teamrewind.quest.cmd.none"));
            return;
        }
        source.sendSuccess(() -> Component.translatable("teamrewind.quest.cmd.title",
                Quest.doneCount(run), Quest.VALUES.length, Quest.points(run)), false);
        for (Quest q : Quest.VALUES) {
            if (Quest.done(run, q)) {
                String name = "?";
                for (PlayerStats s : run.players) {
                    if (s.id.equals(run.questBy[q.ordinal()])) name = s.name;
                }
                String n = name;
                source.sendSuccess(() -> Component.translatable("teamrewind.quest.cmd.done",
                        q.roman(), Component.translatable(q.nameKey()), Scoring.time(run.questAt[q.ordinal()]), n), false);
            } else {
                source.sendSuccess(() -> Component.translatable("teamrewind.quest.cmd.todo",
                        q.roman(), Component.translatable(q.nameKey()), Component.translatable(q.hintKey())), false);
            }
        }
    }
}
