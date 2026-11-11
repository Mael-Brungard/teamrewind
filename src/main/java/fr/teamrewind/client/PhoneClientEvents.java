package fr.teamrewind.client;

import fr.teamrewind.TeamRewind;
import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Evenements du telephone cote client : touches, appareil photo, vocaux, sonneries, deconnexion. */
@Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PhoneClientEvents {
    private PhoneClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        PhoneTex.tick();
        VoiceRec.tick();
        if (mc.level == null || mc.player == null) return;
        if (PhoneCamera.active && mc.screen != null) PhoneCamera.stop();

        while (Keys.PHONE.consumeClick()) {
            if (mc.screen != null) continue;
            ClientPhone.CallInfo call = ClientPhone.call;
            if (PhoneCamera.active) {
                PhoneCamera.stop();
                ClientPhone.requestOpen();
            } else if (call != null && call.view == PhoneProto.VIEW_INCOMING) {
                ClientPhone.sendLong(PhoneProto.C_CALL_ANSWER, call.id);
            } else {
                ClientPhone.requestOpen();
            }
        }
        while (Keys.PHONE_HANGUP.consumeClick()) {
            if (mc.screen != null) continue;
            ClientPhone.CallInfo call = ClientPhone.call;
            if (call == null) continue;
            if (call.view == PhoneProto.VIEW_INCOMING) ClientPhone.sendLong(PhoneProto.C_CALL_DECLINE, call.id);
            else if (call.view == PhoneProto.VIEW_OUTGOING || call.view == PhoneProto.VIEW_ACTIVE) ClientPhone.sendLong(PhoneProto.C_CALL_HANGUP, call.id);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientPhone.reset();
    }

    // ---- appareil photo

    /** La photo est prise ici : le monde est dessine, l'interface pas encore. */
    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre e) {
        PhoneCamera.capture();
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered e) {
        if (!PhoneCamera.active) return;
        if (e.isUseItem()) {
            PhoneCamera.shoot();
            e.setCanceled(true);
            e.setSwingHand(false);
        } else if (e.isAttack()) {
            PhoneCamera.toggleSelfie();
            e.setCanceled(true);
            e.setSwingHand(false);
        } else if (e.isPickBlock()) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent e) {
        if (!PhoneCamera.active) return;
        PhoneCamera.zoomBy(e.getScrollDelta());
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        if (PhoneCamera.active && PhoneCamera.zoom > 1.0F) e.setFOV(e.getFOV() / PhoneCamera.zoom);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (PhoneCamera.active) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre e) {
        if (PhoneCamera.active && e.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()) e.setCanceled(true);
    }
}
