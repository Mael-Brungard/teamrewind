package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.stats.Quest;
import fr.teamrewind.stats.QuestCatalog;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Les petits coups de pouce du Directeur : une pile de nourriture, d'or, une potion ou une pomme en or.
 *
 * Deux sources : les actes de la quete du Dragon (une aumone par acte, voir {@link #forAct}) et les experiences
 * annexes (voir {@link SideQuests}, qui ne les propose que quand l'equipe en a besoin). Une seule pile a chaque fois, pour le
 * seul joueur qui accomplit la quete (il partage s'il veut). Ca depanne sans rendre la partie facile. Tout se regle avec
 * {@code rewards.amountPercent}.
 */
public final class Rewards {
    private Rewards() {}

    // ------------------------------------------------------------------ ce que rapporte une quete

    /**
     * Ce que rapporte un acte de la quete (rien pour le Dragon : la partie s'arrete). Le catalogue est partage avec
     * l'interface : l'onglet "Quetes" montre exactement ces objets.
     */
    static List<ItemStack> forAct(Quest q) {
        return QuestCatalog.actPrize(q);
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
     * Donne la recompense {@code proto} a UN joueur (celui qui a accompli la quete) et le previent dans le chat.
     * Les autres n'ont rien : a lui de partager, ou pas.
     *
     * @param source ce qui l'a meritee ("Acte III", "Experience n°2"), pour le message
     * @return vrai si le joueur a ete servi
     */
    static boolean giveTo(@Nullable ServerPlayer p, List<ItemStack> proto, Component source) {
        if (p == null || p instanceof FakePlayer || !Config.REWARDS_ENABLED.get() || Config.REWARDS_PERCENT.get() <= 0 || proto.isEmpty()) {
            return false;
        }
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
        return true;
    }

    /** Un acte de la quete vient d'etre franchi : la recompense du palier va a celui qui l'a franchi (personne s'il est inconnu). */
    static void onQuest(@Nullable ServerPlayer by, Quest q) {
        giveTo(by, forAct(q), Component.translatable("teamrewind.reward.source.act", q.roman()));
    }
}
