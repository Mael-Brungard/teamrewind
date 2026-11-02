package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.QuestCatalog;
import fr.teamrewind.stats.RunRecord;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Les experiences du Directeur : des defis annexes, un a la fois, au fil de la run.
 *
 * Le Directeur demande a l'equipe de realiser une "experience". Il y en a quinze, de quatre sortes :
 * <ul>
 *   <li>un progres vanilla (dormir, elever un animal, commercer, preparer une potion, devier une fleche, enchanter,
 *       guerir un villageois zombie) ;</li>
 *   <li>un decompte (abattre dix monstres, trois Creepers, deux Endermen ; manger huit aliments differents) ;</li>
 *   <li>une combinaison d'objets a reunir (les cinq organes des monstres, les ingredients d'un philtre) : la liste est
 *       cochee en direct, a l'ecran, au fur et a mesure que l'equipe trouve les objets ;</li>
 *   <li>une mise en scene : un deguisement a porter (un seul joueur, trois pieces), ou rester toute l'equipe dans le noir
 *       complet pendant quarante-cinq secondes.</li>
 * </ul>
 * Le Directeur ne force rien : il ne propose une experience que lorsque l'equipe en a BESOIN (voir {@link #updateNeeds}) :
 * faim, blessures sans rien pour se soigner, noir complet sans torche. Chaque experience repond a l'un de ces besoins et sa
 * recompense (une seule pile) y repond aussi. Chaque run tire au plus {@code experiments.perRun} experiences, un peu de
 * chaque besoin, et un repit minimum separe deux propositions. Certaines attendent qu'un acte de la quete soit franchi
 * (inutile de demander un philtre avant le Nether). La recompense va a UN seul joueur, celui qui accomplit l'experience :
 * l'auteur du dernier geste (le dernier monstre, le dernier aliment, l'objet qui complete la liste, le porteur du
 * deguisement) ; pour la chambre noire, que toute l'equipe fait ensemble, le Directeur tire au sort.
 * Une experience que personne ne reussit est abandonnee au bout de {@code giveUpMinutes}.
 *
 * Detection : les progres (advancements) vanilla, comme la quete du Dragon ; les morts causees par les joueurs ; les
 * aliments manges ; l'inventaire et l'equipement des joueurs ; la lumiere ambiante. Un progres deja obtenu avant la run ne
 * compte pas. L'etat est en memoire : un serveur relance en cours de run recommence les experiences. Il est envoye a tous
 * les clients (meme paquet pour tout le monde) : l'onglet "Quetes" l'affiche.
 */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID)
public final class SideQuests {
    private SideQuests() {}

    private enum Kind { ADVANCEMENT, KILLS, HOLD, WEAR, FOODS, DARK }

    /** Le besoin de l'equipe auquel une experience repond : le Directeur ne la propose que quand ce besoin se fait sentir. */
    private enum Need { FOOD, HEAL, LIGHT }

    /** Une ligne d'une liste a cocher : un objet (ou un equipement a porter sur un emplacement precis). */
    private record Req(@Nullable EquipmentSlot slot, Predicate<ItemStack> test, int count) {
        static Req item(Item item) {
            return new Req(null, s -> s.is(item), 1);
        }

        static Req worn(EquipmentSlot slot, Item item) {
            return new Req(slot, s -> s.is(item), 1);
        }

        /** Les objets a reunir d'une experience, tels que le catalogue les annonce a l'ecran. */
        static Req[] items(String key) {
            Item[] items = QuestCatalog.expReqs(key);
            Req[] out = new Req[items.length];
            for (int i = 0; i < items.length; i++) out[i] = item(items[i]);
            return out;
        }
    }

    private record Def(String key, Kind kind, @Nullable String advancement, @Nullable String victim, int target, int tier,
                       @Nullable Quest gate, List<Req> reqs, Need need) {
        String nameKey() {
            return "teamrewind.exp." + key;
        }

        String goalKey() {
            return "teamrewind.exp." + key + ".goal";
        }

        String reqKey(int i) {
            return "teamrewind.exp." + key + ".req." + i;
        }

        /** Experience a liste (objets a reunir, deguisement) : l'avancee est un masque de lignes cochees. */
        boolean isList() {
            return kind == Kind.HOLD || kind == Kind.WEAR;
        }

        int full() {
            return (1 << reqs.size()) - 1;
        }

        static Def adv(String key, String advancement, Need need, int tier, @Nullable Quest gate) {
            return new Def(key, Kind.ADVANCEMENT, advancement, null, 1, tier, gate, List.of(), need);
        }

        static Def kills(String key, @Nullable String victim, int count, Need need, int tier, @Nullable Quest gate) {
            return new Def(key, Kind.KILLS, null, victim, count, tier, gate, List.of(), need);
        }

        static Def hold(String key, Need need, int tier, @Nullable Quest gate, Req... reqs) {
            return new Def(key, Kind.HOLD, null, null, reqs.length, tier, gate, List.of(reqs), need);
        }

        static Def wear(String key, Need need, int tier, @Nullable Quest gate, Req... reqs) {
            return new Def(key, Kind.WEAR, null, null, reqs.length, tier, gate, List.of(reqs), need);
        }

        static Def foods(String key, int count, Need need, int tier) {
            return new Def(key, Kind.FOODS, null, null, count, tier, null, List.of(), need);
        }

        static Def dark(String key, int seconds, Need need, int tier) {
            return new Def(key, Kind.DARK, null, null, seconds, tier, null, List.of(), need);
        }
    }

    /** Construit paresseusement : les objets vanilla ne sont touches qu'une fois le jeu pret. */
    @Nullable
    private static List<Def> all;

    private static List<Def> all() {
        if (all == null) {
            all = List.of(
                    // --- besoin : manger (niveau 1 = faciles, a portee de main)
                    Def.adv("sleep", "minecraft:adventure/sleep_in_bed", Need.FOOD, 1, null),
                    Def.adv("breed", "minecraft:husbandry/breed_an_animal", Need.FOOD, 1, null),
                    Def.adv("trade", "minecraft:adventure/trade", Need.FOOD, 1, null),
                    Def.hold("autopsy", Need.FOOD, 1, null, Req.items("autopsy")),
                    Def.foods("gourmet", 8, Need.FOOD, 2),
                    // --- besoin : se soigner
                    Def.adv("brew", "minecraft:nether/brew_potion", Need.HEAL, 2, Quest.BLAZE),
                    Def.kills("hunt", null, 10, Need.HEAL, 2, null),
                    Def.adv("deflect", "minecraft:story/deflect_arrow", Need.HEAL, 2, Quest.IRON),
                    Def.kills("creepers", "minecraft:creeper", 3, Need.HEAL, 2, null),
                    Def.wear("costume", Need.HEAL, 2, Quest.NETHER, costume()),
                    Def.adv("enchant", "minecraft:story/enchant_item", Need.HEAL, 3, Quest.DIAMOND),
                    Def.adv("cure", "minecraft:story/cure_zombie_villager", Need.HEAL, 3, Quest.BLAZE),
                    Def.hold("lab", Need.HEAL, 3, Quest.BLAZE, Req.items("lab")),
                    Def.kills("ender", "minecraft:enderman", 2, Need.HEAL, 3, Quest.NETHER),
                    // --- besoin : de la lumiere
                    Def.dark("dark", 45, Need.LIGHT, 3));
        }
        return all;
    }

    /** Le deguisement : une piece par emplacement, dans l'ordre du catalogue (tete, torse, jambes). */
    private static Req[] costume() {
        Item[] items = QuestCatalog.expReqs("costume");
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS};
        Req[] out = new Req[Math.min(items.length, slots.length)];
        for (int i = 0; i < out.length; i++) out[i] = Req.worn(slots[i], items[i]);
        return out;
    }

    private static final int HINT_SECONDS = 120;
    /** Depuis combien de secondes d'affilee un besoin doit durer pour que le Directeur s'en mele. */
    private static final int NEED_SECONDS = 15;
    private static final Random RND = new Random();

    private static final int TODO = 0;
    private static final int ACTIVE = 1;
    private static final int DONE = 2;
    private static final int SKIPPED = 3;

    /**
     * Les experiences de cette run. Les {@link #offered} premieres sont deja passees (en cours, reussies ou abandonnees),
     * dans l'ordre ou le Directeur les a proposees ; les autres sont encore scellees.
     */
    private static final List<Def> QUEUE = new ArrayList<>();
    private static final Map<String, Integer> STATE = new HashMap<>();
    /** Qui a reussi quoi (vide = toute l'equipe). */
    private static final Map<String, String> BY = new HashMap<>();
    private static int offered;
    @Nullable
    private static Def active;
    private static int progress;
    /** Lignes cochees de l'experience a liste en cours ; -1 si elle n'en a pas. */
    private static int mask = -1;
    /** Aliments differents deja manges pour l'experience "gourmet". */
    private static final Set<String> SEEN = new HashSet<>();
    /** Tick de run auquel proposer la prochaine ; -1 = pas encore fixe. */
    private static int offerAt = -1;
    /** Tick de run auquel l'experience en cours a ete proposee (pour l'abandon automatique). */
    private static int startedAt;
    private static boolean adopt;
    private static boolean dirty;
    private static int sinceCheck;
    private static int sinceHint;
    /** Derniere empreinte des jauges envoyee aux clients. */
    private static int sentGauges = -1;
    /** Secondes consecutives pendant lesquelles chaque besoin (voir {@link Need}) se fait sentir. */
    private static final int[] STRESS = new int[Need.values().length];
    @Nullable
    private static UUID finishedBy;
    /** Le joueur qui a apporte le dernier objet d'une liste a reunir. */
    @Nullable
    private static UUID contributor;
    /** Progres de la liste que le joueur avait deja avant la run : ils ne comptent pas. */
    private static final Map<UUID, Set<String>> BASELINE = new HashMap<>();

    /** Nouvelle run ({@code resumed} = run reprise apres un redemarrage du serveur). */
    static void reset(boolean resumed) {
        QUEUE.clear();
        STATE.clear();
        BY.clear();
        SEEN.clear();
        BASELINE.clear();

        // un peu de chaque besoin (soin, nourriture, lumiere), puis du plus facile au plus dur
        List<List<Def>> groups = new ArrayList<>();
        for (Need need : new Need[] {Need.HEAL, Need.FOOD, Need.LIGHT}) {
            List<Def> group = new ArrayList<>();
            for (Def d : all()) {
                if (d.need() == need) group.add(d);
            }
            Collections.shuffle(group);
            groups.add(group);
        }
        int want = Config.EXPERIMENTS_PER_RUN.get();
        int[] taken = new int[groups.size()];
        boolean any = true;
        while (QUEUE.size() < want && any) {
            any = false;
            for (int g = 0; g < groups.size() && QUEUE.size() < want; g++) {
                if (taken[g] < groups.get(g).size()) {
                    QUEUE.add(groups.get(g).get(taken[g]++));
                    any = true;
                }
            }
        }
        QUEUE.sort(Comparator.comparingInt(Def::tier));
        Arrays.fill(STRESS, 0);

        offered = 0;
        active = null;
        progress = 0;
        mask = -1;
        offerAt = -1;
        startedAt = 0;
        adopt = resumed;
        dirty = false;
        sinceCheck = 0;
        sinceHint = 0;
        finishedBy = null;
        contributor = null;
        sentGauges = -1;
        broadcast();
    }

    // ------------------------------------------------------------------ recompenses

    /** Une seule pile par experience : de quoi depanner celui qui l'accomplit, pas de quoi s'equiper (voir le catalogue). */
    private static List<ItemStack> rewardFor(Def d) {
        return QuestCatalog.expPrize(d.key());
    }

    // ------------------------------------------------------------------ synchronisation avec les clients

    /** L'etat des experiences, tel que l'onglet "Quetes" l'affiche (le meme pour tout le monde). */
    static Packets.ExperimentsMsg message() {
        List<Packets.ExperimentsMsg.Entry> out = new ArrayList<>();
        if (!Config.EXPERIMENTS_ENABLED.get()) return new Packets.ExperimentsMsg(out, Packets.ExperimentsMsg.Watch.NONE);

        for (int i = 0; i < QUEUE.size(); i++) {
            Def d = QUEUE.get(i);
            int state = i < offered ? STATE.getOrDefault(d.key(), SKIPPED) : TODO;
            if (state == TODO) {
                out.add(new Packets.ExperimentsMsg.Entry("", TODO, 0, 0, -1, "", -1, 0));
                continue;
            }
            int shown = state == ACTIVE ? progress : state == DONE ? d.target() : 0;
            int bits = !d.isList() ? -1 : state == ACTIVE ? Math.max(0, mask) : state == DONE ? d.full() : 0;
            out.add(new Packets.ExperimentsMsg.Entry(d.key(), state, shown, d.target(), bits, BY.getOrDefault(d.key(), ""),
                    d.need().ordinal(), d.tier()));
        }

        // la surveillance : les jauges de besoin et le repit avant la prochaine proposition
        RunRecord run = RunTracker.current();
        int nextIn = -1;
        if (run != null && active == null && offered < QUEUE.size()) {
            nextIn = offerAt < 0
                    ? Config.EXPERIMENTS_FIRST_DELAY_MINUTES.get() * 60
                    : Math.max(0, (offerAt - run.ticks + 19) / 20);
        }
        return new Packets.ExperimentsMsg(out, new Packets.ExperimentsMsg.Watch(
                gauge(Need.FOOD), gauge(Need.HEAL), gauge(Need.LIGHT), nextIn));
    }

    /** Secondes de besoin cumulees, plafonnees a {@link #NEED_SECONDS} (a ce niveau le Directeur peut s'en mele). */
    private static int gauge(Need need) {
        return Math.min(NEED_SECONDS, STRESS[need.ordinal()]);
    }

    /** Une empreinte des trois jauges : on ne renvoie l'etat aux clients que si elle change. */
    private static int gaugeSignature() {
        return gauge(Need.FOOD) | gauge(Need.HEAL) << 5 | gauge(Need.LIGHT) << 10;
    }

    /** Envoie l'etat a un joueur qui vient de se connecter. */
    public static void sendTo(ServerPlayer p) {
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), message());
    }

    private static void broadcast() {
        dirty = false;
        sentGauges = gaugeSignature();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getPlayerList() == null || server.getPlayerList().getPlayers().isEmpty()) return;
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(), message());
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

        Def d = active;
        if (d == null) {
            if (offered < QUEUE.size() && run.ticks >= offerAt) {
                updateNeeds(players);
                offerNext(server, run, players);
            } else {
                Arrays.fill(STRESS, 0);
            }
            if (active == null && gaugeSignature() != sentGauges) dirty = true; // les jauges de surveillance ont bouge
            if (dirty) broadcast();
            return;
        }

        if (finishedBy != null) { // le dernier monstre (ou le dernier aliment) vient de tomber
            ServerPlayer winner = server.getPlayerList().getPlayer(finishedBy);
            finishedBy = null;
            complete(server, run, winner != null ? winner : players.get(0));
            return;
        }

        ServerPlayer winner = null;
        boolean won = false;
        switch (d.kind()) {
            case ADVANCEMENT -> {
                for (ServerPlayer p : players) {
                    if (reached(server, p, d)) {
                        winner = p;
                        won = true;
                        break;
                    }
                }
            }
            case HOLD, WEAR -> {
                Eval ev = evaluate(d, players, Math.max(0, mask));
                if (d.kind() == Kind.HOLD && ev.who() != null) contributor = ev.who().getUUID();
                if (ev.mask() != mask) {
                    mask = ev.mask();
                    progress = Integer.bitCount(mask);
                    dirty = true;
                }
                if (mask == d.full()) {
                    won = true;
                    if (d.kind() == Kind.WEAR) {
                        winner = ev.who();
                    } else if (contributor != null) {
                        winner = server.getPlayerList().getPlayer(contributor);
                    }
                    if (winner == null) winner = players.get(0);
                }
            }
            case DARK -> {
                boolean dark = true;
                for (ServerPlayer p : players) {
                    if (p.level().getMaxLocalRawBrightness(p.blockPosition()) > 0) {
                        dark = false;
                        break;
                    }
                }
                int before = progress;
                progress = dark ? progress + 1 : Math.max(0, progress - 2);
                if (progress != before) dirty = true;
                if (progress >= d.target()) { // toute l'equipe l'a fait : le Directeur tire au sort qui touche le butin
                    won = true;
                    winner = players.get(RND.nextInt(players.size()));
                }
            }
            default -> { } // KILLS et FOODS : comptes par les evenements
        }
        if (won) {
            complete(server, run, winner != null ? winner : players.get(0));
            return;
        }

        int limit = Config.EXPERIMENTS_GIVE_UP_MINUTES.get();
        if (limit > 0 && run.ticks - startedAt >= limit * 1200) {
            giveUp(server, run, d);
            return;
        }
        if (dirty) broadcast();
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
                for (Def d : all()) {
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

    // ------------------------------------------------------------------ les besoins de l'equipe

    /**
     * Le Directeur ne propose une experience que quand l'equipe en a besoin : faim (quelqu'un a le ventre presque vide et
     * l'equipe n'a presque rien a manger), blessures (la barre de vie est a moitie vide et personne n'a de quoi se soigner),
     * obscurite (quelqu'un est dans le noir complet et personne n'a une torche). Un besoin doit durer {@link #NEED_SECONDS}
     * secondes d'affilee : un coup de mou passager ne declenche rien.
     */
    private static void updateNeeds(List<ServerPlayer> players) {
        boolean hungry = false;
        boolean hurt = false;
        boolean dark = false;
        int edible = 0;
        int heals = 0;
        int lights = 0;
        for (ServerPlayer p : players) {
            if (p.getFoodData().getFoodLevel() <= 8) hungry = true;
            if (p.getHealth() <= p.getMaxHealth() * 0.5F) hurt = true;
            if (p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 0) dark = true;
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (st.isEmpty()) continue;
                if (st.isEdible()) edible += st.getCount();
                if (st.is(Items.GOLDEN_APPLE) || st.is(Items.ENCHANTED_GOLDEN_APPLE) || isHealingPotion(st)) heals += st.getCount();
                if (st.is(Items.TORCH) || st.is(Items.SOUL_TORCH) || st.is(Items.LANTERN) || st.is(Items.SOUL_LANTERN)) lights += st.getCount();
            }
        }
        stress(Need.FOOD, hungry && edible <= 5);
        stress(Need.HEAL, hurt && heals == 0);
        stress(Need.LIGHT, dark && lights == 0);
    }

    private static boolean isHealingPotion(ItemStack st) {
        if (!st.is(Items.POTION) && !st.is(Items.SPLASH_POTION) && !st.is(Items.LINGERING_POTION)) return false;
        Potion potion = PotionUtils.getPotion(st);
        return potion == Potions.HEALING || potion == Potions.STRONG_HEALING;
    }

    private static void stress(Need need, boolean now) {
        STRESS[need.ordinal()] = now ? STRESS[need.ordinal()] + 1 : 0;
    }

    private static boolean needed(Need need) {
        return STRESS[need.ordinal()] >= NEED_SECONDS;
    }

    // ------------------------------------------------------------------ listes a cocher

    /** Resultat d'une verification de liste : lignes cochees, et le joueur concerne (porteur du deguisement, ou dernier arrivant). */
    private record Eval(int mask, @Nullable ServerPlayer who) {}

    /**
     * Verifie une liste. Objets a reunir : toute l'equipe compte ensemble (l'un porte l'os, l'autre la ficelle) ;
     * {@code previous} sert a reperer qui apporte une ligne nouvelle. Deguisement : un seul joueur doit tout porter,
     * on garde le mieux habille.
     */
    private static Eval evaluate(Def d, List<ServerPlayer> players, int previous) {
        int cur = 0;
        ServerPlayer who = null;
        if (d.kind() == Kind.WEAR) {
            for (ServerPlayer p : players) {
                int m = maskOf(d, p);
                if (who == null || Integer.bitCount(m) > Integer.bitCount(cur)) {
                    cur = m;
                    who = p;
                }
            }
            return new Eval(cur, who);
        }
        for (ServerPlayer p : players) {
            int m = maskOf(d, p);
            if ((m & ~previous & ~cur) != 0) who = p;
            cur |= m;
        }
        return new Eval(cur, who);
    }

    private static int maskOf(Def d, ServerPlayer p) {
        int m = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < d.reqs().size(); i++) {
            Req r = d.reqs().get(i);
            if (r.slot() != null) {
                if (r.test().test(p.getItemBySlot(r.slot()))) m |= 1 << i;
                continue;
            }
            int n = 0;
            for (int s = 0; s < inv.getContainerSize(); s++) {
                ItemStack st = inv.getItem(s);
                if (!st.isEmpty() && r.test().test(st)) n += st.getCount();
            }
            if (n >= r.count()) m |= 1 << i;
        }
        return m;
    }

    private static int firstMissing(Def d) {
        int m = Math.max(0, mask);
        for (int i = 0; i < d.reqs().size(); i++) {
            if ((m & (1 << i)) == 0) return i;
        }
        return 0;
    }

    private static Component reqList(Def d) {
        MutableComponent list = Component.empty();
        for (int i = 0; i < d.reqs().size(); i++) {
            if (i > 0) list.append(", ");
            list.append(Component.translatable(d.reqKey(i)));
        }
        return list;
    }

    // ------------------------------------------------------------------ annonce et conclusion

    private static boolean gateOpen(RunRecord run, Def d) {
        return d.gate() == null || !Quest.tracked(run) || Quest.done(run, d.gate());
    }

    private static void offerNext(MinecraftServer server, RunRecord run, List<ServerPlayer> players) {
        // premier passage : on evite une liste que l'equipe a deja en poche ; second : tant pis, on la propose quand meme
        for (int pass = 0; pass < 2; pass++) {
            for (int i = offered; i < QUEUE.size(); i++) {
                Def d = QUEUE.get(i);
                if (!gateOpen(run, d)) continue; // trop tot : on en propose une autre
                if (!needed(d.need())) continue;  // l'equipe n'en a pas besoin pour l'instant
                // un progres qui n'existe pas dans ce modpack : l'experience est retiree de la file
                if (d.advancement() != null && server.getAdvancements().getAdvancement(new ResourceLocation(d.advancement())) == null) {
                    QUEUE.remove(i);
                    i--;
                    dirty = true;
                    continue;
                }
                if (pass == 0 && d.isList() && evaluate(d, players, 0).mask() == d.full()) continue;
                start(server, run, d, i);
                return;
            }
        }
    }

    private static void start(MinecraftServer server, RunRecord run, Def d, int from) {
        QUEUE.remove(from);
        QUEUE.add(offered, d);
        offered++;
        int number = offered;
        active = d;
        STATE.put(d.key(), ACTIVE);
        progress = 0;
        mask = d.isList() ? 0 : -1;
        SEEN.clear();
        finishedBy = null;
        contributor = null;
        sinceHint = 0;
        startedAt = run.ticks;

        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.exp.offer", number,
                Component.translatable(d.nameKey()), Component.translatable(d.goalKey())), false);
        if (d.isList()) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("teamrewind.exp.offer.list", reqList(d)).withStyle(ChatFormatting.GOLD), false);
        }
        for (ServerPlayer p : Rewards.receivers(server)) {
            p.playNotifySound(ModSounds.UI_QUEST.get(), SoundSource.MASTER, 0.7F, 0.8F);
        }
        DirectorBrain.speak(2 * 20, "exp.need." + d.need().name().toLowerCase(Locale.ROOT)); // pourquoi maintenant
        DirectorBrain.speak(9 * 20, "exp." + d.key() + ".offer", Integer.toString(number));
        STRESS[d.need().ordinal()] = 0;
        broadcast();
        TeamRewind.LOGGER.info("[Team Rewind] Experience {} proposee : {}.", number, d.key());
    }

    private static void complete(MinecraftServer server, RunRecord run, ServerPlayer by) {
        Def d = active;
        if (d == null) return;
        int number = QUEUE.indexOf(d) + 1;
        String name = by.getGameProfile().getName();
        STATE.put(d.key(), DONE);
        BY.put(d.key(), name);
        active = null;
        progress = 0;
        mask = -1;
        offerAt = run.ticks + Config.EXPERIMENTS_GAP_MINUTES.get() * 1200;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.exp.done", number,
                Component.translatable(d.nameKey()), name), false);
        Rewards.giveTo(by, rewardFor(d), Component.translatable("teamrewind.reward.source.exp", number)); // lui seul
        DirectorBrain.speak(3 * 20, "exp." + d.key() + ".done", name);
        broadcast();
        TeamRewind.LOGGER.info("[Team Rewind] Experience {} reussie : {} (par {}).", number, d.key(), name);
    }

    /** Personne n'y arrive : le Directeur abandonne l'experience et passe a la suivante, sans recompense. */
    private static void giveUp(MinecraftServer server, RunRecord run, Def d) {
        int number = QUEUE.indexOf(d) + 1;
        STATE.put(d.key(), SKIPPED);
        active = null;
        progress = 0;
        mask = -1;
        offerAt = run.ticks + Config.EXPERIMENTS_GAP_MINUTES.get() * 1200;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("teamrewind.exp.giveup", number,
                Component.translatable(d.nameKey())).withStyle(ChatFormatting.GRAY), false);
        DirectorBrain.speak(2 * 20, "exp.giveup", "@lang:" + d.nameKey());
        broadcast();
        TeamRewind.LOGGER.info("[Team Rewind] Experience {} abandonnee (trop longue) : {}.", number, d.key());
    }

    /** Un petit rappel dans la barre d'action, de temps en temps. */
    private static void hint(List<ServerPlayer> players) {
        Def d = active;
        if (d == null) return;
        Component name = Component.translatable(d.nameKey());
        Component text;
        if (d.isList()) {
            text = Component.translatable("teamrewind.exp.hint.list", name, progress, d.target(),
                    Component.translatable(d.reqKey(firstMissing(d))));
        } else if (d.kind() == Kind.ADVANCEMENT) {
            text = Component.translatable("teamrewind.exp.hint", name, Component.translatable(d.goalKey()));
        } else {
            text = Component.translatable("teamrewind.exp.hint.count", name, progress, d.target());
        }
        for (ServerPlayer p : players) {
            p.displayClientMessage(text.copy().withStyle(ChatFormatting.GOLD), true);
        }
    }

    // ------------------------------------------------------------------ monstres abattus, aliments manges

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        Def d = active;
        if (d == null || d.kind() != Kind.KILLS || e.getEntity().level().isClientSide()) return;
        if (!(e.getEntity() instanceof Monster) || RewindServer.phase() != RewindPhase.PLAYING) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer) return;
        if (d.victim() != null) {
            ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType());
            if (id == null || !d.victim().equals(id.toString())) return;
        }
        progress++;
        dirty = true;
        sp.displayClientMessage(Component.translatable("teamrewind.exp.progress", Component.translatable(d.nameKey()),
                Math.min(progress, d.target()), d.target()).withStyle(ChatFormatting.GOLD), true);
        if (progress >= d.target() && finishedBy == null) finishedBy = sp.getUUID();
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        Def d = active;
        if (d == null || d.kind() != Kind.FOODS || e.getEntity().level().isClientSide()) return;
        if (!(e.getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer || RewindServer.phase() != RewindPhase.PLAYING) return;
        ItemStack eaten = e.getItem();
        if (eaten.isEmpty() || !eaten.isEdible()) return;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(eaten.getItem());
        if (id == null || !SEEN.add(id.toString())) return;
        progress = SEEN.size();
        dirty = true;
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
        int resolved = 0;
        for (int i = 0; i < offered && i < QUEUE.size(); i++) {
            if (STATE.getOrDefault(QUEUE.get(i).key(), SKIPPED) == DONE) resolved++;
        }
        final int doneCount = resolved;
        final int total = QUEUE.size();
        source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.title", doneCount, total), false);
        for (int i = 0; i < QUEUE.size(); i++) {
            final Def d = QUEUE.get(i);
            final int number = i + 1;
            int state = i < offered ? STATE.getOrDefault(d.key(), SKIPPED) : TODO;
            if (state == DONE) {
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.done", number, Component.translatable(d.nameKey())), false);
            } else if (state == SKIPPED) {
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.skip", number, Component.translatable(d.nameKey())), false);
            } else if (state == ACTIVE) {
                final Component goal = d.kind() == Kind.ADVANCEMENT
                        ? Component.translatable(d.goalKey())
                        : Component.translatable("teamrewind.exp.cmd.count", Component.translatable(d.goalKey()), progress, d.target());
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.active", number, Component.translatable(d.nameKey()), goal), false);
                if (d.isList()) {
                    source.sendSuccess(() -> Component.translatable("teamrewind.exp.offer.list", reqList(d)).withStyle(ChatFormatting.GOLD), false);
                }
            } else {
                source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.todo", number), false);
            }
        }
    }

    /** /rewind experiment complete : valide l'experience en cours a la main (test). */
    static int forceComplete(CommandSourceStack source) throws CommandSyntaxException {
        RunRecord run = RunTracker.current();
        Def d = active;
        if (run == null || d == null) {
            source.sendFailure(Component.translatable("teamrewind.exp.cmd.noactive"));
            return 0;
        }
        complete(source.getServer(), run, source.getPlayerOrException());
        return 1;
    }

    /** /rewind experiment skip : abandonne l'experience en cours ; la suivante est proposee a la prochaine verification. */
    static int skip(CommandSourceStack source) {
        Def d = active;
        if (d == null) {
            source.sendFailure(Component.translatable("teamrewind.exp.cmd.noactive"));
            return 0;
        }
        STATE.put(d.key(), SKIPPED);
        active = null;
        progress = 0;
        mask = -1;
        offerAt = 0;
        broadcast();
        source.sendSuccess(() -> Component.translatable("teamrewind.exp.cmd.skipped"), true);
        return 1;
    }
}
