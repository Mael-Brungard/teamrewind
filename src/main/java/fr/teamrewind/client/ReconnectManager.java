package fr.teamrewind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * Apres l'annonce du redemarrage, se reconnecte tout seul au serveur dans le nouveau monde.
 * Annule si le joueur quitte l'ecran de deconnexion (retour au menu), ou apres 4 minutes.
 */
public final class ReconnectManager {
    private ReconnectManager() {}

    private static final int INITIAL_DELAY_TICKS = 20 * 8;
    private static final int RETRY_TICKS = 20 * 5;
    private static final int GIVE_UP_TICKS = 20 * 240;

    private static ServerData target;
    private static int disconnectedTicks;

    public static void arm(ServerData data) {
        if (data == null) return;
        target = data;
        disconnectedTicks = 0;
    }

    public static void disarm() {
        target = null;
        disconnectedTicks = 0;
    }

    public static void tick(Minecraft mc) {
        if (target == null) return;
        if (mc.level != null || mc.player != null) return; // encore connecte (compte a rebours du serveur)

        Screen s = mc.screen;
        if (!isReconnectScreen(s)) { // le joueur est parti ailleurs : on annule
            disarm();
            return;
        }
        if (s instanceof ConnectScreen) return; // connexion en cours

        disconnectedTicks++;
        if (disconnectedTicks > GIVE_UP_TICKS) {
            disarm();
            return;
        }
        if (disconnectedTicks < INITIAL_DELAY_TICKS) return;
        if ((disconnectedTicks - INITIAL_DELAY_TICKS) % RETRY_TICKS != 0) return;

        ConnectScreen.startConnecting(
                new JoinMultiplayerScreen(new TitleScreen()),
                mc,
                ServerAddress.parseString(target.ip),
                target,
                false);
    }

    private static boolean isReconnectScreen(Screen s) {
        return s == null
                || s instanceof DisconnectedScreen
                || s instanceof ConnectScreen
                || s instanceof GenericDirtMessageScreen
                || s instanceof ProgressScreen;
    }
}
