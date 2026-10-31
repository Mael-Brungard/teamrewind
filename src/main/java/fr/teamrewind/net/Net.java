package fr.teamrewind.net;

import fr.teamrewind.TeamRewind;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String PROTOCOL = "1";

    /** Canal strict : un client sans le mod (ou avec une autre version) ne peut pas rejoindre. */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TeamRewind.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private Net() {}

    public static void init() {
        int id = 0;
        CHANNEL.registerMessage(id++, Packets.PhaseMsg.class,
                Packets.PhaseMsg::encode, Packets.PhaseMsg::decode, Packets.PhaseMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.TeamDeathMsg.class,
                Packets.TeamDeathMsg::encode, Packets.TeamDeathMsg::decode, Packets.TeamDeathMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.VotesMsg.class,
                Packets.VotesMsg::encode, Packets.VotesMsg::decode, Packets.VotesMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.VoteMsg.class,
                Packets.VoteMsg::encode, Packets.VoteMsg::decode, Packets.VoteMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
