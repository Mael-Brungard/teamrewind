package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public final class HudOverlay {
    private HudOverlay() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        if (ClientState.phase == RewindPhase.PLAYING) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int cx = w / 2;

        // Nouveau monde : on attend que tout le monde soit reconnecte
        if (ClientState.phase == RewindPhase.WAITING) {
            int cy = h / 2;
            g.fill(0, cy - 26, w, cy + 26, 0x99000000);
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.waiting").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                    cx, cy - 15, 0xFFFFFF);
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.players", ClientState.votes, ClientState.needed),
                    cx, cy + 3, 0xFFFFFF);
            return;
        }

        // Bandeau du haut : titre + cause de la mort
        boolean replay = ReplayPlayer.isActive();
        g.fill(0, 0, w, replay ? 50 : 40, 0x99000000);
        g.drawCenteredString(font,
                Component.translatable("teamrewind.hud.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                cx, 8, 0xFFFFFF);
        g.drawCenteredString(font, ClientState.deathMessage, cx, 22, 0xFFFFFF);
        if (replay) {
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.camera", ReplayPlayer.cameraLabel()).withStyle(ChatFormatting.GRAY),
                    cx, 36, 0xFFFFFF);
        }

        // Panneau du bas
        int baseY = h - 58;
        g.fill(0, baseY, w, h, 0x99000000);

        if (ClientState.phase == RewindPhase.RESTARTING) {
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.restarting", ClientState.restartSeconds).withStyle(ChatFormatting.YELLOW),
                    cx, baseY + 22, 0xFFFFFF);
            return;
        }

        if (ReplayPlayer.isActive()) {
            int bw = Math.min(200, w - 40);
            int bx = cx - bw / 2;
            int by = baseY + 6;
            g.fill(bx, by, bx + bw, by + 4, 0xFF444444);
            g.fill(bx, by, bx + (int) (bw * ReplayPlayer.progress()), by + 4, 0xFFE04040);
        } else {
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.no_replay").withStyle(ChatFormatting.GRAY),
                    cx, baseY + 4, 0xFFFFFF);
        }

        Component voteLine = ClientState.voted
                ? Component.translatable("teamrewind.hud.voted").withStyle(ChatFormatting.GREEN)
                : Component.translatable("teamrewind.hud.vote", Keys.VOTE.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW);
        g.drawCenteredString(font, voteLine, cx, baseY + 16, 0xFFFFFF);
        g.drawCenteredString(font,
                Component.translatable("teamrewind.hud.votes", ClientState.votes, ClientState.needed),
                cx, baseY + 28, 0xFFFFFF);

        if (ReplayPlayer.isActive()) {
            double s = ReplayPlayer.speed();
            String speed = s == Math.rint(s) ? String.valueOf((int) s) : String.valueOf(s);
            g.drawCenteredString(font,
                    Component.translatable("teamrewind.hud.help",
                            Keys.REPLAY.getTranslatedKeyMessage(),
                            Keys.SLOWMO.getTranslatedKeyMessage(), speed,
                            Keys.CAMERA.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY),
                    cx, baseY + 42, 0xFFFFFF);
        }
    }
}
