package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.net.Packets;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Appele par les gestionnaires de paquets (thread principal client). */
public final class ClientHooks {
    private ClientHooks() {}

    public static void onPhase(Packets.PhaseMsg msg) {
        ClientState.phase = msg.phase();
        ClientState.restartSeconds = msg.seconds();
        switch (msg.phase()) {
            case PLAYING -> {
                ReplayPlayer.stop();
                Recorder.clear();
                ClientState.resetVotes();
            }
            case RESTARTING -> ReconnectManager.arm(Minecraft.getInstance().getCurrentServer());
            case DEAD, WAITING -> { }
        }
    }

    public static void onTeamDeath(Packets.TeamDeathMsg msg) {
        ClientState.phase = RewindPhase.DEAD;
        ClientState.victim = msg.victim();
        ClientState.victimName = msg.victimName();
        ClientState.deathMessage = msg.message();
        ClientState.resetVotes();

        // On fige le buffer et on lance la lecture locale.
        List<Recorder.Frame> frames = Recorder.snapshot();
        ReplayPlayer.start(frames);
    }

    public static void onVotes(Packets.VotesMsg msg) {
        ClientState.votes = msg.votes();
        ClientState.needed = msg.needed();
        ClientState.voted = msg.voted();
    }
}
