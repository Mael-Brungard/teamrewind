package fr.teamrewind.net;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.client.ClientHooks;
import fr.teamrewind.server.ReplaySession;
import fr.teamrewind.server.RewindServer;
import java.util.ArrayList;
import java.util.List;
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
                               double x, double y, double z, int frames, int chunks, int bytes, boolean victory) {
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
            buf.writeBoolean(victory);
        }

        public static TeamDeathMsg decode(FriendlyByteBuf buf) {
            return new TeamDeathMsg(buf.readUUID(), buf.readUtf(), buf.readComponent(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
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

    /**
     * Serveur -> client : le Directeur prend la parole.
     *
     * Chaque ligne est une cle de traduction de base ("teamrewind.director.roast.lowhp") : le client choisit parmi les
     * variantes "cle.0", "cle.1"... qui existent dans sa langue ({@code variant} sert de graine, pour que le serveur
     * puisse varier sans connaitre le nombre de variantes). Les arguments sont des textes deja prets (noms, nombres) ;
     * un argument "@key:key.teamrewind.stats" devient le nom de la touche, tel que ce joueur l'a configuree.
     * {@code chapter} : numero du chapitre du tutoriel (-1 = simple pique, pas de chapitre).
     */
    public record DirectorMsg(int chapter, List<Line> lines) {
        public static final int MOOD_COLD = 0;  // froid, posé, clinique
        public static final int MOOD_MOCK = 1;  // moqueur
        public static final int MOOD_RAGE = 2;  // furieux
        public static final int MOOD_GLEE = 3;  // ravi de leur malheur

        public static final int MAX_LINES = 6;
        public static final int MAX_ARGS = 6;

        public record Line(String key, int variant, int mood, List<String> args) {}

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(chapter + 1);
            int n = Math.min(lines.size(), MAX_LINES);
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                Line l = lines.get(i);
                buf.writeUtf(l.key(), 96);
                buf.writeVarInt(l.variant());
                buf.writeVarInt(l.mood());
                int a = Math.min(l.args().size(), MAX_ARGS);
                buf.writeVarInt(a);
                for (int k = 0; k < a; k++) buf.writeUtf(l.args().get(k), 64);
            }
        }

        public static DirectorMsg decode(FriendlyByteBuf buf) {
            int chapter = buf.readVarInt() - 1;
            int n = Math.min(buf.readVarInt(), MAX_LINES);
            List<Line> lines = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                String key = buf.readUtf(96);
                int variant = buf.readVarInt();
                int mood = buf.readVarInt();
                int a = Math.min(buf.readVarInt(), MAX_ARGS);
                List<String> args = new ArrayList<>(a);
                for (int k = 0; k < a; k++) args.add(buf.readUtf(64));
                lines.add(new Line(key, variant, mood, args));
            }
            return new DirectorMsg(chapter, lines);
        }

        public static void handle(DirectorMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onDirector(msg)));
            c.setPacketHandled(true);
        }
    }

    /**
     * Serveur -> clients : un acte de la quete du Dragon vient d'etre franchi (bandeau + son). {@code step} = Quest.ordinal(),
     * {@code player} = qui l'a franchi (peut etre vide), {@code ticks} = temps de la run, {@code victory} = le Dragon est tombe.
     */
    public record QuestMsg(int step, String player, int ticks, boolean victory) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(step);
            buf.writeUtf(player, 64);
            buf.writeVarInt(ticks);
            buf.writeBoolean(victory);
        }

        public static QuestMsg decode(FriendlyByteBuf buf) {
            return new QuestMsg(buf.readVarInt(), buf.readUtf(64), buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(QuestMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onQuest(msg)));
            c.setPacketHandled(true);
        }
    }

    /**
     * Serveur -> clients : l'etat des experiences du Directeur (les memes pour toute l'equipe), dans l'ordre de la run.
     * Liste vide = pas d'experiences. {@code state} : 0 = a venir (cle vide : le dossier est scelle), 1 = en cours,
     * 2 = reussie, 3 = abandonnee ; {@code progress} / {@code target} : compteur de l'experience en cours ("abattre 10
     * monstres") ; {@code mask} : pour une experience a liste (objets a reunir, deguisement), les lignes deja cochees
     * (un bit par ligne), -1 si l'experience n'a pas de liste ; {@code by} : qui l'a reussie (vide = toute l'equipe) ;
     * {@code need} : le besoin auquel elle repond (0 faim, 1 soins, 2 lumiere ; -1 si le dossier est scelle) ;
     * {@code tier} : sa difficulte (1 a 3).
     *
     * {@code watch} : la "surveillance" du Directeur, ce qu'il guette pour proposer la suivante (voir {@link Watch}).
     */
    public record ExperimentsMsg(List<Entry> entries, Watch watch) {
        public record Entry(String key, int state, int progress, int target, int mask, String by, int need, int tier) {}

        /**
         * Les trois jauges de besoin (secondes pendant lesquelles chaque besoin dure, de 0 a 15 : a 15 le Directeur
         * s'en mele) et le temps de repit restant avant qu'il puisse proposer quoi que ce soit (secondes ; -1 = rien
         * a attendre : une experience est en cours, ou il n'en reste plus a proposer).
         */
        public record Watch(int food, int heal, int light, int nextIn) {
            public static final Watch NONE = new Watch(0, 0, 0, -1);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(entries.size());
            for (Entry e : entries) {
                buf.writeUtf(e.key(), 32);
                buf.writeVarInt(e.state());
                buf.writeVarInt(e.progress());
                buf.writeVarInt(e.target());
                buf.writeInt(e.mask());
                buf.writeUtf(e.by(), 64);
                buf.writeVarInt(e.need() + 1);
                buf.writeVarInt(e.tier());
            }
            buf.writeVarInt(watch.food());
            buf.writeVarInt(watch.heal());
            buf.writeVarInt(watch.light());
            buf.writeInt(watch.nextIn());
        }

        public static ExperimentsMsg decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > 64) throw new IllegalArgumentException("trop d'experiences : " + n);
            List<Entry> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(new Entry(buf.readUtf(32), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readInt(),
                        buf.readUtf(64), buf.readVarInt() - 1, buf.readVarInt()));
            }
            Watch watch = new Watch(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readInt());
            return new ExperimentsMsg(out, watch);
        }

        public static void handle(ExperimentsMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onExperiments(msg)));
            c.setPacketHandled(true);
        }
    }

    /**
     * Serveur -> clients : ou sont les joueurs en vie, pour la boussole de la barre d'XP. Chaque joueur a une couleur
     * ({@code color}, un numero de 0 a 7 attribue par le serveur) qui est la meme pour tout le monde. Liste vide =
     * rien a afficher.
     */
    public record CompassMsg(List<Entry> players) {
        public record Entry(UUID id, String name, int color, float x, float y, float z, String dim) {}

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(players.size());
            for (Entry e : players) {
                buf.writeUUID(e.id());
                buf.writeUtf(e.name(), 16);
                buf.writeVarInt(e.color());
                buf.writeFloat(e.x());
                buf.writeFloat(e.y());
                buf.writeFloat(e.z());
                buf.writeUtf(e.dim(), 64);
            }
        }

        public static CompassMsg decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > 256) throw new IllegalArgumentException("trop de joueurs : " + n);
            List<Entry> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(new Entry(buf.readUUID(), buf.readUtf(16), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readUtf(64)));
            }
            return new CompassMsg(out);
        }

        public static void handle(CompassMsg msg, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onCompass(msg)));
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
