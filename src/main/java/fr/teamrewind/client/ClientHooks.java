package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.net.Packets;
import net.minecraft.client.Minecraft;

/** Appele par les gestionnaires de paquets (thread principal client). */
public final class ClientHooks {
    private ClientHooks() {}

    public static void onPhase(Packets.PhaseMsg msg) {
        ClientState.phase = msg.phase();
        ClientState.restartSeconds = msg.seconds();
        CompassHud.clear(); // les positions des coequipiers ne valent que pendant la partie
        ExpToast.clear();
        switch (msg.phase()) {
            case PLAYING -> {
                ReplayPlayer.stop();
                ReplayClient.reset();
                ClientState.resetVotes();
                Minecraft mc = Minecraft.getInstance();
                if (mc.screen instanceof ReplayScreen) mc.setScreen(null);
            }
            case RESTARTING -> ReconnectManager.arm(Minecraft.getInstance().getCurrentServer());
            case DEAD, WAITING -> { }
        }
    }

    public static void onTeamDeath(Packets.TeamDeathMsg msg) {
        ClientState.phase = RewindPhase.DEAD;
        ClientState.victim = msg.victim();
        ClientState.victimName = msg.victimName();
        ClientState.deathMessage = Tr.localize(msg.message());
        ClientState.deathX = msg.x();
        ClientState.deathY = msg.y();
        ClientState.deathZ = msg.z();
        ClientState.deathAt = System.nanoTime();
        ClientState.victory = msg.victory();
        QuestBanner.clear();
        CompassHud.clear();
        ExpToast.clear();
        ClientState.resetVotes();
        HorrorFx.reset();
        DirectorPopup.clear(); // les piques de la partie n'ont plus de sens devant le replay

        // Le replay arrive en morceaux juste apres ce message (voir ReplayClient).
        ReplayPlayer.stop();
        ReplayClient.begin(msg);
    }

    public static void onReplayChunk(Packets.ReplayChunkMsg msg) {
        ReplayClient.onChunk(msg);
    }

    public static void onReplayState(Packets.ReplayStateMsg msg) {
        ReplayClient.onState(msg);
    }

    public static void onStats(Packets.StatsMsg msg) {
        ClientStats.onMessage(msg.data());
    }

    public static void onScare(Packets.ScareMsg msg) {
        HorrorFx.scare(msg);
    }

    public static void onDirector(Packets.DirectorMsg msg) {
        DirectorPopup.push(msg);
    }

    public static void onQuest(Packets.QuestMsg msg) {
        QuestBanner.show(msg);
    }

    public static void onExperiments(Packets.ExperimentsMsg msg) {
        ExpToast.detect(ClientStats.experiments, msg.entries());
        ClientStats.setExperiments(msg);
    }

    public static void onCompass(Packets.CompassMsg msg) {
        CompassHud.onMessage(msg);
    }

    public static void onVotes(Packets.VotesMsg msg) {
        ClientState.votes = msg.votes();
        ClientState.needed = msg.needed();
        ClientState.voted = msg.voted();
    }
}
