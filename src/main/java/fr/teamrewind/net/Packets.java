package fr.teamrewind.net;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.client.ClientHooks;
import fr.teamrewind.server.RewindServer;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public final class Packets {
    private Packets() {}

    /** Serveur -> clients : changement de phase (+ secondes restantes pour RESTARTING). */
    public record PhaseMsg(RewindPhase phase, int seconds) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeEnum(phase);
            buf.writeVarInt(seconds);
        }

        public static PhaseMsg decode(FriendlyByteBuf buf) {
            return new PhaseMsg(buf.readEnum(RewindPhase.class), buf.readVarInt());
        }

        public static void handle(PhaseMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onPhase(msg)));
            c.setPacketHandled(true);
        }
    }

    /** Serveur -> clients : l'equipe est morte, lance le replay. */
    public record TeamDeathMsg(UUID victim, String victimName, Component message) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(victim);
            buf.writeUtf(victimName);
            buf.writeComponent(message);
        }

        public static TeamDeathMsg decode(FriendlyByteBuf buf) {
            return new TeamDeathMsg(buf.readUUID(), buf.readUtf(), buf.readComponent());
        }

        public static void handle(TeamDeathMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onTeamDeath(msg)));
            c.setPacketHandled(true);
        }
    }

    /** Serveur -> client : etat du vote. */
    public record VotesMsg(int votes, int needed, boolean voted) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(votes);
            buf.writeVarInt(needed);
            buf.writeBoolean(voted);
        }

        public static VotesMsg decode(FriendlyByteBuf buf) {
            return new VotesMsg(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(VotesMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onVotes(msg)));
            c.setPacketHandled(true);
        }
    }

    /** Client -> serveur : "je veux recommencer". */
    public record VoteMsg() {
        public void encode(FriendlyByteBuf buf) {}

        public static VoteMsg decode(FriendlyByteBuf buf) {
            return new VoteMsg();
        }

        public static void handle(VoteMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer sender = c.getSender();
            c.enqueueWork(() -> {
                if (sender != null) RewindServer.castVote(sender);
            });
            c.setPacketHandled(true);
        }
    }
}
