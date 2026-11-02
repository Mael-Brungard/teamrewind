package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.stats.RunRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Les experiences du Directeur : des quetes annexes, une a la fois, au fil de la run.
 *
 * Le Directeur demande a l'equipe de realiser une "experience" (dormir, elever un animal, commercer, preparer une potion,
 * abattre des monstres, devier une fleche, enchanter, guerir un villageois zombie), dans l'ordre du plus facile au plus dur
 * (au hasard a l'interieur d'un meme niveau). La premiere arrive apres quelques minutes de jeu, les suivantes apres un repit.
 * Quand UN joueur reussit, toute l'equipe touche la recompense (voir {@link Rewards}).
 *
 * Detection : les progres (advancements) vanilla, comme la quete du Dragon, sauf l'experience "abattre des monstres" qui compte
 * les morts causees par les joueurs. Un progres deja obtenu avant la run ne compte pas ; un progres obtenu AVANT l'annonce de
 * l'experience, pendant la run, compte (le Directeur n'avait simplement pas encore regarde).
 * L'etat est en memoire : un serveur relance en cours de run recommence les experiences.
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class SideQuests {
    private SideQuests() {}

    private enum Kind { ADVANCEMENT, KILLS }

    private record Def(String key, Kind kind, @Nullable String advancement, int target, int tier) {
        String nameKey() {
            return "teamrewind.exp." + key;
        }

        String goalKey() {
            return "teamrewind.exp." + key + ".goal";
        }
    }

    private static final List<Def> ALL = List.of(
            new Def("sleep", Kind.ADVANCEMENT, "minecraft:adventure/sleep_in_bed", 1, 1),
            new Def("breed", Kind.ADVANCEMENT, "minecraft:husbandry/breed_an_animal", 1, 1),
            new Def("trade", Kind.ADVANCEMENT, "minecraft:adventure/trade", 1, 1),
            new Def("brew", Kind.ADVANCEMENT, "minecraft:nether/brew_potion", 1, 2),
            new Def("hunt", Kind.KILLS, null, 10, 2),
            new Def("deflect", Kind.ADVANCEMENT, "minecraft:story/deflect_arrow", 1, 2),
            new Def("enchant", Kind.ADVANCEMENT, "minecraft:story/enchant_item", 1, 3),
            new Def("cure", Kind.ADVANCEMENT, "minecraft:story/cure_zombie_villager", 1, 3));

    private static final int HINT_SECONDS = 120;

    /** L'ordre des experiences de cette run. */
    private static final List<Def> QUEUE = new ArrayList<>();
    /** Combien d'entrees de la file sont passees (reussies ou sautees). */
    private static int index;
    @Nullable
    private static Def active;
    private static int progress;
    /** Tick de run auquel proposer la prochaine ; -1 = pas encore fixe. */
    private static int offerAt = -1;
    private static boolean adopt;
    private static int sinceCheck;
    private static int sinceHint;
    @Nullable
    private static UUID finishedBy;
    /** Progres de la liste que le joueur avait deja avant la run : ils ne comptent pas. */
    private static final Map<UUID, Set<String>> BASELINE = new HashMap<>();

    /** Nouvelle run ({@code resumed} = run reprise apres un redemarrage du serveur). */
    static void reset(boolean resumed) {
        QUEUE.clear();
        for (int tier = 1; tier <= 3; tier++) {
            List<Def> group = new ArrayList<>();
            for (Def d : ALL) {
                if (d.tier() == tier) group.add(d);
            }
            Collections.shuffle(group);
            QUEUE.addAll(group);
        }
        index = 0;
        active = null;
        progress = 0;
        offerAt = -1;
        adopt = resumed;
        sinceCheck = 0;
        sinceHint = 0;
        finishedBy = null;
        BASELINE.clear();
    }

    // ------------------------------------------------------------------ recompenses

    private static List<ItemStack> rewardFor(Def d) {
        List<ItemStack> out = new ArrayList<>();
        switch (d.key()) {
            case "sleep" -> out.add(Rewards.stack(Items.APPLE, 2));
            case "breed" -> out.add(Rewards.stack(Items.GOLD_INGOT, 3));
            case "trade" -> {
                out.add(Rewards.stack(Items.APPLE, 2));
                out.add(Rewards.stack(Items.GOLD_INGOT, 2));
            }
            case "brew" -> out.add(Rewards.potion(Potions.HEALING));
            case "hunt" -> out.add(Rewards.stack(Items.GOLDEN_APPLE, 1));
            case "deflect" -> out.add(Rewards.potion(Potions.HEALING));
            case "enchant" -> {
                out.add(Rewards.stack(Items.GOLDEN_APPLE, 1));
                out.add(Rewards.stack(Items.GOLD_INGOT, 2));
            }
            case "cure" -> {
                out.add(Rewards.stack(Items.GOLDEN_APPLE, 1));
                out.add(Rewards.potion(Potions.STRONG_HEALING));
            }
            default -> { }
        }
        return out;
    }

    // ------------------------------------------------------------------ tick

    /** A chaque tick de la partie (appele par RunTracker). */
    static void tick(MinecraftServer server, RunRecord run) {
        if (!Config.EXPERIMENTS_ENABLED.get() || ++sinceCheck < 20) return;
        sinceCheck = 0;
        if (offerAt < 0) offerAt = run.ticks + Config.EXPERIMENTS_FIRST_DELAY_MINUTES.get() * 1200;

        List<ServerPlayer> players = Rewards.receivers(server);
        if (players.isEmpty()) return;
        recordBaseline(server, players);

        if (active == null) {
            if (index < QUEUE.size() && run.ticks >= offerAt) offerNext(server);
            return;
        }

        if (finishedBy != null) { // le dernier monstre de l'experience "abattre" vient de tomber
            ServerPlayer winner = server.getPlayerList().getPlayer(finishedBy);
            finishedBy = null;
            complete(server, run, winner != null ? winner : players.get(0));
            return;
        }
        if (active.kind() == Kind.ADVANCEMENT) {
            for (ServerPlayer p : players) {
                if (reached(server, p, active)) {
                    complete(server, run, p);
                    return;
                }
            }
        }
        if (++sinceHint >= HINT_SECONDS) {
            sinceHint = 0;
            hint(players);
        }
    }

    private static boolean reachedAdvancement(MinecraftServer server, ServerPlayer p, String id) {
        Advancement adv = server.getAdvancements().getAdvancement(new ResourceLocation(id));
        return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
    }

    private static void recordBaseline(MinecraftServer server, List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (BASELINE.containsKey(p.getUUID())) continue;
            Set<String> already = new HashSet<>();
            if (!adopt) {
                for (Def d : ALL) {
                    if (d.advancement() != null && reachedAdvancement(server, p, d.advancement())) already.add(d.key());
                }
            }
            BASELINE.put(p.getUUID(), already);
        }
    }

    private static boolean reached(MinecraftServer server, ServerPlayer p, Def d) {
        if (d.advancement() == null) return false;
        Set<String> already = BASELINE.get(p.getUUID());
        if (already != null && already.contains(d.key())) return false;
        return reachedAdvancement(server, p, d.advancement());
    }

    // ------------------------------------------------------------------ annonce et conclusion

    private static void offerNext(MinecraftServer server) {
        while (index < QUEUE.size()) {
            Def d = QUEUE.get(index);
            // un progres qui n'existe pas dans ce modpack : l'experience est sautee
            if (d.advancement() != null && server.getAdvancements().getAdvancement(new ResourceLocation(d.advancement())) == null) {
                index++;
                continue;
            }
            active = d;
            progress = 0;
            sinceHint = 0;
            int number = index + 1;
            server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.exp.offer", number,
                    Component.translatable(d.nameKey()), Component.translatable(d.goalKey())), false);
            for (ServerPlayer p : Rewards.receivers(server)) {
                p.playNotifySound(ModSounds.UI_QUEST.get(), SoundSource.MASTER, 0.7F, 0.8F);
            }
            DirectorBrain.speak(2 * 20, "exp." + d.key() + ".offer", Integer.toString(number));
            TeamRewind.LOGGER.info("[Team Rewind] Experience {} proposee : {}.", number, d.key());
            return;
        }
    }

    private static void complete(MinecraftServer server, RunRecord run, ServerPlayer by) {
        Def d = active;
        if (d == null) return;
        active = null;
        progress = 0;
        int number = index + 1;
        index++;
        offerAt = run.ticks + Config.EXPERIMENTS_GAP_MINUTES.get() * 1200;
        String who = by.getGameProfile().getName();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.exp.done", number,
                Component.translatable(d.nameKey()), who), false);
        Rewards.giveToTeam(server, rewardFor(d), Component.translatable("teamrewind.reward.source.exp", number));
        DirectorBrain.speak(3 * 20, "exp." + d.key() + ".done", who);
        TeamRewind.LOGGER.info("[Team Rewind] Experience {} reussie : {} (par {}).", number, d.key(), who);
    }

    /** Un petit rappel dans la barre d'action, de temps en temps. */
    private static void hint(List<ServerPlayer> players) {
        Def d = active;
        if (d == null) return;
        Component text = d.kind() == Kind.KILLS
                ? Component.translatable("teamrewind.exp.hint.count", Component.translatable(d.nameKey()), progress, d.target())
                : Component.translatable("teamrewind.exp.hint", Component.translatable(d.nameKey()), Component.translatable(d.goalKey()));
        for (ServerPlayer p : players) {
            p.displayClientMessage(text.copy().withStyle(ChatFormatting.GOLD), true);
        }
    }

    // ------------------------------------------------------------------ "abattre des monstres"

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        Def d = active;
        if (d == null || d.kind() != Kind.KILLS || e.getEntity().level().isClientSide()) return;
        if (!(e.getEntity() instanceof Monster) || RewindServer.phase() != RewindPhase.PLAYING) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer) return;
        progress++;
        sp.displayClientMessage(Component.translatable("teamrewind.exp.progress", Component.translatable(d.nameKey()),
                Math.min(progress, d.target()), d.target()).withStyle(ChatFormatting.GOLD), true);
        if (progress >= d.target() && finishedBy == null) finishedBy = sp.getUUID();
    }

    // ------------------------------------------------------------------ /rewind experiment

    /** Affiche l'avancee dans le chat de celui qui tape la commande. */
    static void report(CommandSourceStack source) {
        RunRecord run = RunTracker.current();
        if (!Config.EXPERIMENTS_ENABLED.get() || run == null || QUEUE.isEmpty()) {
            source.sendFailure(Component.translatable("teamrewind.exp.cmd.none"));
            return;
        }
        final int doneCount = Math.min(index, QUEUE.size());
        final int total = QUEUE.size();
        source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.title", doneCount, total), false);
        for (int i = 0; i < QUEUE.size(); i++) {
            final Def d = QUEUE.get(i);
            final int number = i + 1;
            if (i < index) {
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.done", number, Component.translatable(d.nameKey())), false);
            } else if (d == active) {
                final Component goal = d.kind() == Kind.KILLS
                        ? Component.translatable("teamrewind.exp.cmd.count", Component.translatable(d.goalKey()), progress, d.target())
                        : Component.translatable(d.goalKey());
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.active", number, Component.translatable(d.nameKey()), goal), false);
            } else {
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.todo", number), false);
            }
        }
    }

    /** /rewind experiment complete : valide l'experience en cours a la main (test). */
    static int forceComplete(CommandSourceStack source) throws CommandSyntaxException {
        RunRecord run = RunTracker.current();
        if (run == null || active == null) {
            source.sendFailure(Component.translatable("teamrewind.exp.cmd.noactive"));
            return 0;
        }
        complete(source.getServer(), run, source.getPlayerOrException());
        return 1;
    }

    /** /rewind experiment skip : abandonne l'experience en cours ; la suivante est proposee a la prochaine verification. */
    static int skip(CommandSourceStack source) {
        if (active == null) {
            source.sendFailure(Component.translatable("teamrewind.exp.cmd.noactive"));
            return 0;
        }
        active = null;
        progress = 0;
        index++;
        offerAt = 0;
        source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.skipped"), true);
        return 1;
    }
}
