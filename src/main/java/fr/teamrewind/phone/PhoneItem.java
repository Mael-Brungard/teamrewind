package fr.teamrewind.phone;

import fr.teamrewind.phone.PhoneData.Account;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Le telephone. L'objet ne contient presque rien : le numero et le proprietaire (pour l'infobulle et pour savoir a qui il est).
 * Tout le reste vit dans le registre du serveur ({@link PhoneStore}), donc perdre l'objet ne fait rien perdre.
 */
public class PhoneItem extends Item {
    public PhoneItem(Properties props) {
        super(props);
    }

    /** "5550123" -> "555-0123". */
    public static String pretty(String number) {
        return number != null && number.length() == 7 ? number.substring(0, 3) + "-" + number.substring(3) : String.valueOf(number);
    }

    public static void bind(ItemStack stack, Account a) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("Owner", a.uuid);
        tag.putString("Number", a.number);
        tag.putString("OwnerName", a.name);
    }

    /** Le telephone est a ce joueur (ou n'est a personne encore). */
    public static boolean usableBy(ItemStack stack, ServerPlayer p) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("Owner")) return true;
        return tag.getString("Owner").equals(p.getStringUUID());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            PhoneStore store = PhoneService.store();
            Account me = store == null ? null : store.account(sp.getUUID());
            CompoundTag tag = stack.getTag();
            if (tag != null && tag.contains("Owner") && !tag.getString("Owner").equals(sp.getStringUUID())) {
                sp.displayClientMessage(Component.translatable("teamrewind.phone.not_yours", tag.getString("OwnerName")), true);
                return InteractionResultHolder.fail(stack);
            }
            if (me != null && (tag == null || !tag.contains("Owner"))) PhoneItem.bind(stack, me); // premier usage : il devient le sien
            PhoneService.open(sp);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("Number")) {
            tip.add(Component.translatable("teamrewind.phone.tip.number", pretty(tag.getString("Number"))).withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("teamrewind.phone.tip.owner", tag.getString("OwnerName")).withStyle(ChatFormatting.DARK_RED));
        } else {
            tip.add(Component.translatable("teamrewind.phone.tip.blank").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
