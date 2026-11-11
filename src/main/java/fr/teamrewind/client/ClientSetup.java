package fr.teamrewind.client;

import fr.teamrewind.TeamRewind;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Evenements du bus "mod" (cote client uniquement). */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent e) {
        e.register(Keys.VOTE);
        e.register(Keys.REPLAY);
        e.register(Keys.SLOWMO);
        e.register(Keys.CAMERA);
        e.register(Keys.STATS);
        e.register(Keys.FILTER);
        e.register(Keys.HUD);
        e.register(Keys.PHONE);
        e.register(Keys.PHONE_HANGUP);
    }

    /** Les fichiers de langue du mod sont relus apres un rechargement des ressources (F3+T, pack de ressources). */
    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) manager -> Tr.reset());
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("hud", HudOverlay::render);
    }
}
