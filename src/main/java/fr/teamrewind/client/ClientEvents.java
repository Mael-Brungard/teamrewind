package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Evenements du bus Forge (cote client uniquement). */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();

        ReconnectManager.tick(mc);
        if (mc.level == null || mc.player == null) return;

        handleKeys();

        if (ClientState.phase == RewindPhase.PLAYING) {
            Recorder.tick(mc);
        } else {
            ReplayPlayer.tick();
        }
    }

    private static void handleKeys() {
        while (Keys.VOTE.consumeClick()) {
            if (ClientState.phase == RewindPhase.DEAD && !ClientState.voted) {
                ClientState.voted = true;
                Net.CHANNEL.sendToServer(new Packets.VoteMsg());
            }
        }
        while (Keys.REPLAY.consumeClick()) ReplayPlayer.restart();
        while (Keys.SLOWMO.consumeClick()) ReplayPlayer.cycleSpeed();
        while (Keys.CAMERA.consumeClick()) ReplayPlayer.cycleCamera();
    }

    /**
     * Hors partie (replay, vote, attente) : aucun clic ne passe. En spectateur, cliquer sur une entite
     * change la camera cote serveur, ce qui casserait le replay.
     */
    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered e) {
        if (ClientState.phase != RewindPhase.PLAYING) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    /**
     * Pendant le replay, on cache toutes les entites vivantes "reelles" (figees a leur position finale) :
     * seuls les fantomes du replay sont affiches.
     */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> e) {
        if (ReplayPlayer.isActive() && !ReplayPlayer.isGhost(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn e) {
        ReconnectManager.disarm();
        ClientState.reset();
        Recorder.clear();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut e) {
        ReplayPlayer.stop();
        Recorder.clear();
        ClientState.reset();
    }
}
