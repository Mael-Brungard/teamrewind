package fr.teamrewind.client;

import fr.teamrewind.stats.Cause;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Icônes (objets du jeu) des récompenses et noms traduits. */
final class Icons {
    private Icons() {}

    private static final Map<String, ItemStack> AWARDS = new HashMap<>();

    static final ItemStack CLOCK = new ItemStack(Items.CLOCK);
    static final ItemStack SHIELD = new ItemStack(Items.SHIELD);
    static final ItemStack SKULL = new ItemStack(Items.WITHER_SKELETON_SKULL);
    static final ItemStack[] MEDALS = {
            new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT)};

    static {
        AWARDS.put("mvp", new ItemStack(Items.NETHER_STAR));
        AWARDS.put("boulet", new ItemStack(Items.ANVIL));
        AWARDS.put("tank", new ItemStack(Items.SHIELD));
        AWARDS.put("ghost", new ItemStack(Items.GHAST_TEAR));
        AWARDS.put("traitor", new ItemStack(Items.POISONOUS_POTATO));
        AWARDS.put("hunter", new ItemStack(Items.DIAMOND_SWORD));
        AWARDS.put("miner", new ItemStack(Items.DIAMOND_PICKAXE));
        AWARDS.put("runner", new ItemStack(Items.GOLDEN_BOOTS));
        AWARDS.put("fatal", new ItemStack(Items.WITHER_SKELETON_SKULL));
        AWARDS.put("cascadeur", new ItemStack(Items.FEATHER));
        AWARDS.put("grille", new ItemStack(Items.BLAZE_POWDER));
        AWARDS.put("boom", new ItemStack(Items.TNT));
        AWARDS.put("pioneer", new ItemStack(Items.COMPASS));
        AWARDS.put("slayer", new ItemStack(Items.DRAGON_HEAD));
    }

    static ItemStack award(String key) {
        return AWARDS.getOrDefault(key, ItemStack.EMPTY);
    }

    /** Dessine un objet à l'échelle voulue (1.0 = 16 px). */
    static void item(GuiGraphics g, ItemStack stack, int x, int y, float scale) {
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    /** Le nombre d'objets (et la barre de durabilité) par-dessus l'icône, comme dans l'inventaire. */
    static void decorations(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        g.renderItemDecorations(font, stack, x, y);
    }

    /**
     * Comme {@link #item}, mais assombri de {@code dim} (0 = intact, 1 = noir). Le voile est dessiné plus près de l'écran
     * que l'objet, sinon l'objet (dessiné en relief) passerait par-dessus.
     */
    static void itemDim(GuiGraphics g, ItemStack stack, int x, int y, float scale, double dim) {
        item(g, stack, x, y, scale);
        if (stack.isEmpty() || dim <= 0.0) return;
        int size = Math.round(16 * scale);
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 200.0F);
        g.fill(x, y, x + size, y + size, Ui.alpha(0xFF0B080C, dim));
        g.pose().popPose();
    }

    static List<Component> awardTip(String key) {
        return List.of(
                Tr.t("teamrewind.award." + key).withStyle(ChatFormatting.BOLD),
                Tr.t("teamrewind.award." + key + ".desc").withStyle(ChatFormatting.GRAY));
    }

    static Component causeName(Cause c) {
        return Tr.t("teamrewind.cause." + c.key);
    }
}
