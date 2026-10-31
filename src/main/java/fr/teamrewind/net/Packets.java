package fr.teamrewind.net;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.client.ClientHooks;
import fr.teamrewind.server.ReplaySession;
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

    /**
     * Serveur -> clients : l'equipe est morte. Annonce aussi le replay qui suit :
     * {@code chunks} paquets {@link ReplayChunkMsg} (0 = pas de replay), {@code frames} images, {@code bytes} octets.
     */
    public record TeamDeathMsg(UUID victim, String victimName, Component message,
                               double x, double y, double z, int frames, int chunks, int bytes) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(victim);
            buf.writeUtf(victimName);
            buf.writeComponent(message);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeVarInt(frames);
            buf.writeVarInt(chunks);
            buf.writeVarInt(bytes);
        }

        public static TeamDeathMsg decode(FriendlyByteBuf buf) {
            return new TeamDeathMsg(buf.readUUID(), buf.readUtf(), buf.readComponent(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(TeamDeathMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onTeamDeath(msg)));
            c.setPacketHandled(true);
        }
    }

    /** Serveur -> clients : un morceau du replay compresse (un paquet ne doit pas depasser ~1 Mo). */
    public record ReplayChunkMsg(int index, byte[] data) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(index);
            buf.writeByteArray(data);
        }

        public static ReplayChunkMsg decode(FriendlyByteBuf buf) {
            return new ReplayChunkMsg(buf.readVarInt(), buf.readByteArray());
        }

        public static void handle(ReplayChunkMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onReplayChunk(msg)));
            c.setPacketHandled(true);
        }
    }

    /**
     * Serveur -> clients : etat de l'horloge PARTAGEE du replay (position en ticks, lecture/pause, vitesse).
     * {@code by} = joueur qui vient de la modifier (vide = automatique).
     */
    public record ReplayStateMsg(float position, boolean playing, float speed, String by) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeFloat(position);
            buf.writeBoolean(playing);
            buf.writeFloat(speed);
            buf.writeUtf(by, 64);
        }

        public static ReplayStateMsg decode(FriendlyByteBuf buf) {
            return new ReplayStateMsg(buf.readFloat(), buf.readBoolean(), buf.readFloat(), buf.readUtf(64));
        }

        public static void handle(ReplayStateMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onReplayState(msg)));
            c.setPacketHandled(true);
        }
    }

    /** Client -> serveur : un joueur agit sur l'horloge partagee. */
    public record ReplayControlMsg(int action, float value) {
        public static final int PLAY_PAUSE = 0; // value : 1 = lecture, 0 = pause
        public static final int SEEK = 1;       // value : position en ticks
        public static final int SPEED = 2;      // value : vitesse
        public static final int RESTART = 3;    // retour au debut + lecture

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(action);
            buf.writeFloat(value);
        }

        public static ReplayControlMsg decode(FriendlyByteBuf buf) {
            return new ReplayControlMsg(buf.readVarInt(), buf.readFloat());
        }

        public static void handle(ReplayControlMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer sender = c.getSender();
            c.enqueueWork(() -> {
                if (sender != null) ReplaySession.handle(sender, msg.action(), msg.value());
            });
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

    /** Serveur -> client : statistiques des runs (JSON compressé, voir StatsCodec / StatsPayload). */
    public record StatsMsg(byte[] data) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeByteArray(data);
        }

        public static StatsMsg decode(FriendlyByteBuf buf) {
            return new StatsMsg(buf.readByteArray(900_000));
        }

        public static void handle(StatsMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onStats(msg)));
            c.setPacketHandled(true);
        }
    }

    /**
     * Serveur -> client : une frayeur du Directeur de la Peur (purement visuelle ; les sons arrivent a part,
     * en positionnel). {@code param} sert a choisir une variante (ex. quel chuchotement).
     */
    public record ScareMsg(int type, int param) {
        public static final int FLICKER = 0; // la lumiere vacille
        public static final int STATIC = 1;  // neige de camescope
        public static final int EYES = 2;    // deux yeux rouges dans le noir
        public static final int WHISPER = 3; // une phrase qui s'efface
        public static final int JUMP = 4;    // l'image-choc
        public static final int SHAKE = 5;   // secousse + grondement

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(type);
            buf.writeVarInt(param);
        }

        public static ScareMsg decode(FriendlyByteBuf buf) {
            return new ScareMsg(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(ScareMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onScare(msg)));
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
