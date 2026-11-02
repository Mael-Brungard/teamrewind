package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.stats.Quest;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Les petits coups de pouce du Directeur : pommes, or, potions, pommes en or.
 *
 * Deux sources : les actes de la quete du Dragon (une aumone par acte, voir {@link #forAct}) et les experiences
 * annexes (voir {@link SideQuests}). Chaque joueur en vie recoit la sienne. Elles aident a tenir sans rendre la partie
 * facile : le total d'une run reste de quelques pommes, une poignee de lingots d'or, des potions utiles au bon moment
 * et deux pommes en or. Tout se regle avec {@code rewards.amountPercent}.
 */
public final class Rewards {
    private Rewards() {}

    // ------------------------------------------------------------------ fabrication

    static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    static ItemStack potion(Potion type) {
        return PotionUtils.setPotion(new ItemStack(Items.POTION), type);
    }

    /** Ce que rapporte un acte de la quete (rien pour le Dragon : la partie s'arrete). */
    static List<ItemStack> forAct(Quest q) {
        List<ItemStack> out = new ArrayList<>();
        switch (q) {
            case IRON -> out.add(stack(Items.APPLE, 3));
            case DIAMOND -> out.add(stack(Items.GOLD_INGOT, 5));                    // un casque en or : les piglins seront calmes
            case NETHER -> out.add(potion(Potions.FIRE_RESISTANCE));
            case FORTRESS -> {
                out.add(stack(Items.APPLE, 3));
                out.add(stack(Items.GOLD_INGOT, 2));
            }
            case BLAZE -> out.add(potion(Potions.HEALING));
            case EYE -> out.add(stack(Items.GOLDEN_APPLE, 1));
            case STRONGHOLD -> {
                out.add(potion(Potions.STRONG_HEALING));
                out.add(stack(Items.APPLE, 3));
            }
            case END -> {
                out.add(stack(Items.GOLDEN_APPLE, 1));
                out.add(potion(Potions.SLOW_FALLING));                              // le vide pardonne un peu moins vite
            }
            default -> { }
        }
        return out;
    }

    // ------------------------------------------------------------------ distribution

    /** Les joueurs qui touchent une recompense : reels, en vie, pas spectateurs. */
    static List<ServerPlayer> receivers(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator()) out.add(p);
        }
        return out;
    }

    /** Met l'objet dans l'inventaire ; s'il n'y a plus de place, il tombe aux pieds du joueur. */
    public static void giveOrDrop(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!p.getInventory().add(stack) && !stack.isEmpty()) {
            p.drop(stack, false);
        }
    }

    /** Applique {@code rewards.amountPercent} : au moins 1 de chaque objet, sauf a 0 % (aucune recompense). */
    private static ItemStack scaled(ItemStack proto) {
        int percent = Config.REWARDS_PERCENT.get();
        ItemStack copy = proto.copy();
        if (percent == 100) return copy;
        int count = (int) Math.round(proto.getCount() * percent / 100.0);
        copy.setCount(Math.max(1, count));
        return copy;
    }

    /**
     * Donne la recompense {@code proto} a chaque joueur en vie et les previent dans le chat.
     *
     * @param source ce qui l'a meritee ("Acte III", "Experience n°2"), pour le message
     * @return le nombre de joueurs servis
     */
    static int giveToTeam(MinecraftServer server, List<ItemStack> proto, Component source) {
        if (!Config.REWARDS_ENABLED.get() || Config.REWARDS_PERCENT.get() <= 0 || proto.isEmpty()) return 0;
        List<ServerPlayer> players = receivers(server);
        for (ServerPlayer p : players) {
            MutableComponent list = Component.empty();
            boolean first = true;
            for (ItemStack base : proto) {
                ItemStack s = scaled(base);
                if (!first) list.append(", ");
                first = false;
                list.append(Component.translatable("teamrewind.reward.stack", s.getCount(), s.getHoverName()));
                giveOrDrop(p, s);
            }
            p.sendSystemMessage(Component.translatable("teamrewind.reward.given", source, list).withStyle(ChatFormatting.GOLD));
            p.playNotifySound(ModSounds.UI_TOAST.get(), SoundSource.MASTER, 0.9F, 1.0F);
        }
        return players.size();
    }

    /** Un acte de la quete vient d'etre franchi : la recompense du palier. */
    static void onQuest(MinecraftServer server, Quest q) {
        giveToTeam(server, forAct(q), Component.translatable("teamrewind.reward.source.act", q.roman()));
    }
}
