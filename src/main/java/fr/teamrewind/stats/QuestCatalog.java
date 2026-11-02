package fr.teamrewind.stats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Le catalogue des quêtes : ce qu'on voit (icônes) et ce qu'on gagne (récompenses), UNE seule fois pour le serveur
 * et pour l'interface.
 *
 * Le serveur y lit les récompenses qu'il distribue et les objets des listes à réunir ; le client y lit les mêmes
 * pour les dessiner (icônes des actes, des expériences, des listes à cocher, cases de récompense). Ainsi l'écran ne
 * peut pas annoncer autre chose que ce que le serveur donne vraiment.
 *
 * Les piles renvoyées sont partagées : ne jamais les modifier (les copier avant, comme le fait {@code Rewards}).
 * Cette classe n'a besoin que des objets du jeu : elle se charge à la demande, une fois le jeu démarré.
 */
public final class QuestCatalog {
    private QuestCatalog() {}

    /** Les trois besoins qui déclenchent une expérience (même ordre que l'énumération du serveur). */
    public static final int NEED_FOOD = 0;
    public static final int NEED_HEAL = 1;
    public static final int NEED_LIGHT = 2;
    public static final int NEEDS = 3;

    private static final Map<String, Item> EXP_ICON = new HashMap<>();
    private static final Map<String, Item[]> EXP_REQS = new HashMap<>();
    private static final Map<String, List<ItemStack>> EXP_PRIZE = new HashMap<>();
    private static final Map<Quest, List<ItemStack>> ACT_PRIZE = new HashMap<>();
    private static final Map<Quest, ItemStack> ACT_ICON = new HashMap<>();
    private static final ItemStack[] NEED_ICON = new ItemStack[NEEDS];
    private static final List<ItemStack> NONE = List.of();
    private static final Map<Item, ItemStack> STACKS = new HashMap<>();

    static {
        // ---- icônes des actes
        ACT_ICON.put(Quest.IRON, new ItemStack(Items.IRON_INGOT));
        ACT_ICON.put(Quest.DIAMOND, new ItemStack(Items.DIAMOND));
        ACT_ICON.put(Quest.NETHER, new ItemStack(Items.FLINT_AND_STEEL));
        ACT_ICON.put(Quest.FORTRESS, new ItemStack(Items.NETHER_BRICKS));
        ACT_ICON.put(Quest.BLAZE, new ItemStack(Items.BLAZE_ROD));
        ACT_ICON.put(Quest.EYE, new ItemStack(Items.ENDER_EYE));
        ACT_ICON.put(Quest.STRONGHOLD, new ItemStack(Items.END_PORTAL_FRAME));
        ACT_ICON.put(Quest.END, new ItemStack(Items.END_STONE));
        ACT_ICON.put(Quest.DRAGON, new ItemStack(Items.DRAGON_HEAD));

        // ---- récompenses des actes (une seule pile : une aumône, pas un équipement)
        ACT_PRIZE.put(Quest.IRON, List.of(stack(Items.APPLE, 2)));
        ACT_PRIZE.put(Quest.DIAMOND, List.of(stack(Items.GOLD_INGOT, 3))); // de quoi calmer les piglins
        ACT_PRIZE.put(Quest.NETHER, List.of(potion(Potions.FIRE_RESISTANCE)));
        ACT_PRIZE.put(Quest.FORTRESS, List.of(stack(Items.APPLE, 2)));
        ACT_PRIZE.put(Quest.BLAZE, List.of(potion(Potions.HEALING)));
        ACT_PRIZE.put(Quest.EYE, List.of(stack(Items.GOLDEN_APPLE, 1)));
        ACT_PRIZE.put(Quest.STRONGHOLD, List.of(potion(Potions.STRONG_HEALING)));
        ACT_PRIZE.put(Quest.END, List.of(stack(Items.GOLDEN_APPLE, 1)));

        // ---- besoins
        NEED_ICON[NEED_FOOD] = new ItemStack(Items.BREAD);
        NEED_ICON[NEED_HEAL] = new ItemStack(Items.GOLDEN_APPLE);
        NEED_ICON[NEED_LIGHT] = new ItemStack(Items.TORCH);

        // ---- expériences : icône
        EXP_ICON.put("sleep", Items.RED_BED);
        EXP_ICON.put("breed", Items.WHEAT);
        EXP_ICON.put("trade", Items.EMERALD);
        EXP_ICON.put("autopsy", Items.ROTTEN_FLESH);
        EXP_ICON.put("gourmet", Items.CAKE);
        EXP_ICON.put("brew", Items.BREWING_STAND);
        EXP_ICON.put("hunt", Items.IRON_SWORD);
        EXP_ICON.put("deflect", Items.SHIELD);
        EXP_ICON.put("creepers", Items.CREEPER_HEAD);
        EXP_ICON.put("costume", Items.CARVED_PUMPKIN);
        EXP_ICON.put("enchant", Items.ENCHANTING_TABLE);
        EXP_ICON.put("cure", Items.ZOMBIE_HEAD);
        EXP_ICON.put("lab", Items.FERMENTED_SPIDER_EYE);
        EXP_ICON.put("ender", Items.ENDER_PEARL);
        EXP_ICON.put("dark", Items.COAL);

        // ---- expériences à liste : les objets, dans l'ordre des lignes
        EXP_REQS.put("autopsy", new Item[] {Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.GUNPOWDER, Items.SPIDER_EYE});
        EXP_REQS.put("lab", new Item[] {Items.FERMENTED_SPIDER_EYE, Items.MAGMA_CREAM, Items.GLISTERING_MELON_SLICE,
                Items.GOLDEN_CARROT, Items.GHAST_TEAR});
        EXP_REQS.put("costume", new Item[] {Items.CARVED_PUMPKIN, Items.LEATHER_CHESTPLATE, Items.GOLDEN_LEGGINGS});

        // ---- expériences : récompense (une pile, qui répond au besoin de départ)
        EXP_PRIZE.put("sleep", List.of(stack(Items.APPLE, 2)));
        EXP_PRIZE.put("breed", List.of(stack(Items.COOKED_PORKCHOP, 3)));
        EXP_PRIZE.put("trade", List.of(stack(Items.BREAD, 4)));
        EXP_PRIZE.put("autopsy", List.of(stack(Items.COOKED_BEEF, 4)));
        EXP_PRIZE.put("gourmet", List.of(stack(Items.GOLDEN_CARROT, 3)));
        EXP_PRIZE.put("brew", List.of(potion(Potions.HEALING)));
        EXP_PRIZE.put("deflect", List.of(potion(Potions.HEALING)));
        EXP_PRIZE.put("creepers", List.of(potion(Potions.HEALING)));
        EXP_PRIZE.put("hunt", List.of(stack(Items.GOLDEN_APPLE, 1)));
        EXP_PRIZE.put("enchant", List.of(stack(Items.GOLDEN_APPLE, 1)));
        EXP_PRIZE.put("ender", List.of(stack(Items.GOLDEN_APPLE, 1)));
        EXP_PRIZE.put("costume", List.of(potion(Potions.REGENERATION)));
        EXP_PRIZE.put("cure", List.of(potion(Potions.STRONG_HEALING)));
        EXP_PRIZE.put("lab", List.of(potion(Potions.STRONG_HEALING)));
        EXP_PRIZE.put("dark", List.of(stack(Items.TORCH, 16)));
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static ItemStack potion(Potion type) {
        return PotionUtils.setPotion(new ItemStack(Items.POTION), type);
    }

    // ------------------------------------------------------------------ actes

    public static ItemStack actIcon(Quest q) {
        return ACT_ICON.getOrDefault(q, ItemStack.EMPTY);
    }

    /** Ce que rapporte un acte (vide pour le Dragon : la partie s'arrête). Piles partagées, ne pas modifier. */
    public static List<ItemStack> actPrize(Quest q) {
        return ACT_PRIZE.getOrDefault(q, NONE);
    }

    // ------------------------------------------------------------------ besoins

    public static ItemStack needIcon(int need) {
        return need >= 0 && need < NEEDS ? NEED_ICON[need] : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ expériences

    /** Une pile d'un seul objet, partagée, pour le dessiner (ne pas la modifier). */
    public static ItemStack stackOf(Item item) {
        return STACKS.computeIfAbsent(item, i -> new ItemStack(i));
    }

    public static Item expIcon(String key) {
        return EXP_ICON.getOrDefault(key, Items.BARRIER);
    }

    /** Les objets d'une expérience à liste (vide sinon), dans l'ordre des lignes à cocher. */
    public static Item[] expReqs(String key) {
        Item[] items = EXP_REQS.get(key);
        return items == null ? new Item[0] : items.clone();
    }

    /** Ce que rapporte une expérience (une pile). Piles partagées, ne pas modifier. */
    public static List<ItemStack> expPrize(String key) {
        return EXP_PRIZE.getOrDefault(key, NONE);
    }

    /** L'avancée de cette expérience se compte en secondes (la chambre noire), pas en unités. */
    public static boolean timed(String key) {
        return "dark".equals(key);
    }

    /** Pour les vérifications : toutes les clés d'expérience connues. */
    public static List<String> expKeys() {
        List<String> keys = new ArrayList<>(EXP_ICON.keySet());
        Collections.sort(keys);
        return keys;
    }
}
