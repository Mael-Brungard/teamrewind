package fr.teamrewind.phone;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Les deux paquets du telephone : un code d'operation et un bloc d'octets lu par {@link PhoneService} / ClientPhone. */
public final class PhonePackets {
    private PhonePackets() {}

    /** Client -> serveur. */
    public record ToServer(int op, byte[] data) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(op);
            buf.writeByteArray(data);
        }

        public static ToServer decode(FriendlyByteBuf buf) {
            return new ToServer(buf.readVarInt(), buf.readByteArray(32_000));
        }

        public static void handle(ToServer msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer sender = c.getSender();
            c.enqueueWork(() -> {
                if (sender != null) PhoneService.onPacket(sender, msg.op(), msg.data());
            });
            c.setPacketHandled(true);
        }
    }

    /** Serveur -> client. */
    public record ToClient(int op, byte[] data) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(op);
            buf.writeByteArray(data);
        }

        public static ToClient decode(FriendlyByteBuf buf) {
            return new ToClient(buf.readVarInt(), buf.readByteArray(900_000));
        }

        public static void handle(ToClient msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> fr.teamrewind.client.ClientPhone.onPacket(msg.op(), msg.data())));
            c.setPacketHandled(true);
        }
    }
}
