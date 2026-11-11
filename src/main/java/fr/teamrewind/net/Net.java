package fr.teamrewind.net;

import fr.teamrewind.TeamRewind;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String PROTOCOL = "10";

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
        CHANNEL.registerMessage(id++, Packets.ReplayChunkMsg.class,
                Packets.ReplayChunkMsg::encode, Packets.ReplayChunkMsg::decode, Packets.ReplayChunkMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.ReplayStateMsg.class,
                Packets.ReplayStateMsg::encode, Packets.ReplayStateMsg::decode, Packets.ReplayStateMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.ReplayControlMsg.class,
                Packets.ReplayControlMsg::encode, Packets.ReplayControlMsg::decode, Packets.ReplayControlMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, Packets.StatsMsg.class,
                Packets.StatsMsg::encode, Packets.StatsMsg::decode, Packets.StatsMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.VotesMsg.class,
                Packets.VotesMsg::encode, Packets.VotesMsg::decode, Packets.VotesMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.VoteMsg.class,
                Packets.VoteMsg::encode, Packets.VoteMsg::decode, Packets.VoteMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, Packets.ScareMsg.class,
                Packets.ScareMsg::encode, Packets.ScareMsg::decode, Packets.ScareMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.DirectorMsg.class,
                Packets.DirectorMsg::encode, Packets.DirectorMsg::decode, Packets.DirectorMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.QuestMsg.class,
                Packets.QuestMsg::encode, Packets.QuestMsg::decode, Packets.QuestMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.ExperimentsMsg.class,
                Packets.ExperimentsMsg::encode, Packets.ExperimentsMsg::decode, Packets.ExperimentsMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, Packets.CompassMsg.class,
                Packets.CompassMsg::encode, Packets.CompassMsg::decode, Packets.CompassMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, fr.teamrewind.phone.PhonePackets.ToServer.class,
                fr.teamrewind.phone.PhonePackets.ToServer::encode, fr.teamrewind.phone.PhonePackets.ToServer::decode,
                fr.teamrewind.phone.PhonePackets.ToServer::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, fr.teamrewind.phone.PhonePackets.ToClient.class,
                fr.teamrewind.phone.PhonePackets.ToClient::encode, fr.teamrewind.phone.PhonePackets.ToClient::decode,
                fr.teamrewind.phone.PhonePackets.ToClient::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
