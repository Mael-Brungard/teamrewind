package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.RewindPhase;
import fr.teamrewind.TeamRewind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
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

        // Touches de la partie (avec un écran ouvert, c'est l'écran qui les gère).
        while (Keys.STATS.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new StatsScreen(null, 0));
        }
        while (Keys.HUD.consumeClick()) {
            try {
                Config.SHOW_HUD.set(!Config.SHOW_HUD.get());
                Config.SHOW_HUD.save();
            } catch (RuntimeException ignored) {
                // la config client n'est pas encore chargée : tant pis
            }
        }

        RewindPhase phase = ClientState.phase;
        if (phase == RewindPhase.DEAD || phase == RewindPhase.RESTARTING) {
            // L'interface du replay reste a l'ecran (on la rouvre apres le chat ou le menu pause).
            if (mc.screen == null) mc.setScreen(new ReplayScreen());
            ReplayPlayer.tick();
        }
    }

    /**
     * L'ecran d'accueil de Minecraft devient celui de Team Rewind. Priorite basse : si un autre mod (ou le modpack) a deja
     * remplace l'ecran d'accueil par le sien, on le laisse tranquille (on ne remplace que le TitleScreen d'origine).
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onScreenOpening(ScreenEvent.Opening e) {
        Screen next = e.getNewScreen();
        if (next == null || next.getClass() != TitleScreen.class) return;
        try {
            if (!Config.TITLE_ENABLED.get()) return;
        } catch (RuntimeException ex) {
            return; // la config client n'est pas encore chargee : l'ecran d'origine
        }
        e.setNewScreen(new HorrorTitleScreen());
    }

    /** Les messages du mod envoyes par le serveur (commandes, annonces) arrivent dans la langue choisie pour le mod. */
    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent e) {
        e.setMessage(Tr.localize(e.getMessage()));
    }

    /** Chaque image, avant le rendu : place la camera a la 3e personne. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        OrbitCamera.render(Minecraft.getInstance(), e.renderTickTime);
    }

    /** Pas de viseur au milieu de l'ecran pendant le replay. */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Pre e) {
        if (OrbitCamera.isActive() && e.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()) {
            e.setCanceled(true);
        }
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
        ReplayClient.reset();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut e) {
        ReplayPlayer.stop();
        ReplayClient.reset();
        ClientState.reset();
        ClientStats.reset();
    }
}
