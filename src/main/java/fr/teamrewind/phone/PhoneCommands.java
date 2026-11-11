package fr.teamrewind.phone;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fr.teamrewind.phone.PhoneData.Account;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /rewind phone ... : donner un telephone, lister les numeros, supprimer un compte, tout effacer. */
public final class PhoneCommands {
    private PhoneCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("phone")
                .then(Commands.literal("give").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "players");
                            int n = 0;
                            for (ServerPlayer p : targets) if (PhoneService.giveBack(p)) n++;
                            final int count = n;
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.phone.cmd.give", count), true);
                            return n;
                        })))
                .then(Commands.literal("list").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    PhoneStore store = PhoneService.store();
                    if (store == null) return 0;
                    List<Account> all = store.accounts();
                    ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.phone.cmd.list", all.size()), false);
                    for (Account a : all) {
                        boolean online = PhoneService.playerOf(a) != null;
                        net.minecraft.network.chat.MutableComponent line = Component.literal(PhoneItem.pretty(a.number) + "  " + a.name);
                        if (online) line.append(Component.translatable("teamrewind.phone.cmd.online"));
                        ctx.getSource().sendSuccess(() -> line, false);
                    }
                    return all.size();
                }))
                .then(Commands.literal("delete").requires(s -> s.hasPermission(3))
                        .then(Commands.argument("number", StringArgumentType.word()).executes(ctx -> {
                            String number = StringArgumentType.getString(ctx, "number");
                            if (!PhoneService.deleteAccount(number)) {
                                ctx.getSource().sendFailure(Component.translatable("teamrewind.phone.cmd.unknown", number));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.phone.cmd.deleted", number), true);
                            return 1;
                        })))
                .then(Commands.literal("wipe").requires(s -> s.hasPermission(3))
                        .executes(ctx -> {
                            ctx.getSource().sendFailure(Component.translatable("teamrewind.phone.cmd.wipe_warn"));
                            return 0;
                        })
                        .then(Commands.literal("confirm").executes(ctx -> {
                            PhoneService.wipeAll(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.translatable("teamrewind.phone.cmd.wiped"), true);
                            return 1;
                        })));
    }
}
