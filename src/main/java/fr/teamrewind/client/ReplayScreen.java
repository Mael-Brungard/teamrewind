package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Interface du replay : timeline cliquable (partagee avec tous les joueurs), lecture/pause, vitesses,
 * choix du joueur suivi, vote. Glisser dans le decor tourne la camera, la molette zoome.
 */
public final class ReplayScreen extends Screen {
    private enum Drag { NONE, TIMELINE, ORBIT }

    private static final int PANEL_H = 92;
    private static final int LIST_W = 124;
    private static final int ROW_H = 20;
    private static final int PILL_W = 36;

    private Drag drag = Drag.NONE;

    // bouton "Récap" et position de la souris (pour le survol)
    private int recapX;
    private int recapY;
    private int recapW;
    private int lastMx;
    private int lastMy;

    // mise en page (recalculee a chaque image)
    private int panelX;
    private int panelY;
    private int panelW;
    private int trackX;
    private int trackY;
    private int trackW;
    private int btnY;
    private int restartX;
    private int playX;
    private int pillsX;
    private int voteX;
    private int voteY;
    private int voteW;
    private int listX;

    public ReplayScreen() {
        super(Component.translatable("teamrewind.ui.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // Echap ouvre le menu pause (voir keyPressed)
    }

    @Override
    public void tick() {
        RewindPhase p = ClientState.phase;
        if (p == RewindPhase.PLAYING || p == RewindPhase.WAITING) onClose();
    }

    @Override
    public void removed() {
        ReplayClient.cancelScrub();
        drag = Drag.NONE;
    }

    // ================================================================== mise en page

    private void layout() {
        panelW = Math.min(width - 24, 460);
        panelX = (width - panelW) / 2;
        panelY = height - PANEL_H - 12;
        int innerX = panelX + 12;
        trackX = innerX;
        trackW = panelW - 24;
        trackY = panelY + 24;
        btnY = panelY + 38;
        restartX = innerX;
        playX = innerX + 28;
        pillsX = playX + 30 + 12;
        voteX = innerX;
        voteW = trackW;
        voteY = panelY + PANEL_H - 10 - 16;
        listX = width - 12 - LIST_W;
    }

    private double posAt(double mx) {
        return Mth.clamp((mx - trackX) / (double) trackW, 0.0, 1.0) * ReplayClient.length();
    }

    private int visibleRows() {
        return Math.max(0, Math.min(ReplayPlayer.targets().size(), (panelY - 40) / (ROW_H + 2)));
    }

    // ================================================================== rendu

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        layout();
        lastMx = mx;
        lastMy = my;
        Font f = this.font;
        drawDeathCard(g, f);
        drawTargets(g, f, mx, my);
        drawToast(g, f);
        drawHint(g, f);

        Ui.round(g, panelX, panelY, panelW, PANEL_H, 6, Ui.PANEL);
        if (ReplayClient.isReady()) {
            drawTimeline(g, f, mx, my);
            drawControls(g, f, mx, my);
        } else {
            Component status = ReplayClient.isLoading()
                    ? Component.translatable("teamrewind.ui.loading", ReplayClient.loadPercent())
                    : Component.translatable("teamrewind.ui.no_replay");
            g.drawCenteredString(f, status.copy().withStyle(ChatFormatting.GRAY), width / 2, panelY + 34, Ui.MUTED);
        }
        drawVote(g, f, mx, my);
        super.render(g, mx, my, partial);
    }

    private void drawDeathCard(GuiGraphics g, Font f) {
        int x = 12;
        int y = 12;
        int w = Math.max(120, Math.min(280, width - 24 - (visibleRows() > 0 ? LIST_W + 12 : 0)));
        List<FormattedCharSequence> lines = f.split(ClientState.deathMessage, w - 28);
        int shown = Math.min(2, lines.size());
        int h = 30 + shown * 10;

        Ui.round(g, x, y, w, h, 5, Ui.PANEL);
        g.fill(x, y + 5, x + 3, y + h - 5, Ui.ACCENT);
        g.drawString(f, Component.translatable("teamrewind.ui.title").withStyle(ChatFormatting.BOLD), x + 12, y + 9, Ui.ACCENT, false);
        for (int i = 0; i < shown; i++) {
            g.drawString(f, lines.get(i), x + 12, y + 22 + i * 10, Ui.TEXT, false);
        }

        // Bouton "Récap" sous la carte : notes et stats de la run qui vient de se terminer.
        recapX = x;
        recapY = y + h + 6;
        recapW = w;
        Component label = Component.translatable("teamrewind.ui.recap", Keys.STATS.getTranslatedKeyMessage());
        boolean hover = Ui.in(lastMx, lastMy, recapX, recapY, recapW, 18);
        Ui.round(g, recapX, recapY, recapW, 18, 5, hover ? Ui.PANEL_HOVER : Ui.PANEL);
        Icons.item(g, Icons.award("mvp"), recapX + 4, recapY + 1, 0.9F);
        g.drawString(f, label, recapX + 22, recapY + 5, Ui.TEXT, false);
    }

    private void drawTargets(GuiGraphics g, Font f, int mx, int my) {
        int rows = visibleRows();
        if (rows == 0 || !ReplayClient.isReady()) return;
        g.drawString(f, Component.translatable("teamrewind.ui.camera"), listX + 4, 14, Ui.MUTED, false);

        List<ReplayPlayer.Target> targets = ReplayPlayer.targets();
        for (int i = 0; i < rows; i++) {
            ReplayPlayer.Target t = targets.get(i);
            int y = 26 + i * (ROW_H + 2);
            boolean selected = t.uuid().equals(ReplayPlayer.target());
            boolean hover = Ui.in(mx, my, listX, y, LIST_W, ROW_H);
            Ui.round(g, listX, y, LIST_W, ROW_H, 4, selected ? Ui.PANEL_HOVER : (hover ? Ui.PANEL_HI : Ui.PANEL));
            if (selected) g.fill(listX, y + 4, listX + 2, y + ROW_H - 4, Ui.ACCENT);
            Ui.face(g, t.uuid(), listX + 8, y + 2, 16);
            g.drawString(f, f.plainSubstrByWidth(t.name(), LIST_W - 36), listX + 30, y + 6, selected ? Ui.TEXT : Ui.MUTED, false);
        }
    }

    private void drawToast(GuiGraphics g, Font f) {
        Component t = ReplayClient.toast();
        if (t == null) return;
        int w = f.width(t) + 20;
        int x = (width - w) / 2;
        int y = panelY - 30;
        Ui.round(g, x, y, w, 16, 5, Ui.PANEL_HOVER);
        g.drawString(f, t, x + 10, y + 4, Ui.TEXT, false);
    }

    private void drawHint(GuiGraphics g, Font f) {
        if (!ReplayClient.isReady()) return;
        Component hint = Component.translatable("teamrewind.ui.hint");
        if (f.width(hint) + 24 > width) return;
        g.drawString(f, hint, panelX, panelY - 12, Ui.MUTED, false);
    }

    private void drawTimeline(GuiGraphics g, Font f, int mx, int my) {
        double pos = ReplayClient.position();
        int len = Math.max(1, ReplayClient.length());
        String total = Ui.time(len);
        g.drawString(f, Ui.time(pos), trackX, panelY + 10, Ui.TEXT, false);
        g.drawString(f, total, trackX + trackW - f.width(total), panelY + 10, Ui.MUTED, false);

        boolean over = Ui.in(mx, my, trackX, trackY - 7, trackW, 20);
        boolean hot = over || drag == Drag.TIMELINE;

        Ui.round(g, trackX, trackY, trackW, 6, 3, Ui.TRACK);
        int seconds = len / 20;
        if (seconds > 0 && trackW / (double) seconds >= 7.0) { // un repere par seconde
            for (int s = 1; s <= seconds; s++) {
                int x = trackX + (int) (trackW * (s * 20.0 / len));
                if (x < trackX + trackW - 2) g.fill(x, trackY + 1, x + 1, trackY + 5, 0x40FFFFFF);
            }
        }
        int played = (int) (trackW * Mth.clamp(pos / len, 0.0, 1.0));
        if (played >= 2) Ui.round(g, trackX, trackY, played, 6, 3, Ui.ACCENT);
        g.fill(trackX + trackW - 2, trackY - 3, trackX + trackW, trackY + 9, Ui.ACCENT); // l'instant de la mort

        int knob = hot ? 12 : 8;
        Ui.round(g, trackX + played - knob / 2, trackY + 3 - knob / 2, knob, knob, knob / 2, 0xFFFFFFFF);

        if (over && drag != Drag.TIMELINE) { // bulle avec le temps sous la souris
            String label = Ui.time(posAt(mx));
            int w = f.width(label) + 10;
            int bx = Mth.clamp(mx - w / 2, trackX, trackX + trackW - w);
            Ui.round(g, bx, trackY - 24, w, 14, 4, Ui.PANEL_HOVER);
            g.drawString(f, label, bx + 5, trackY - 21, Ui.TEXT, false);
        }
    }

    private void button(GuiGraphics g, int x, int w, boolean hover, boolean selected) {
        Ui.round(g, x, btnY, w, 18, 5, selected ? Ui.ACCENT : (hover ? Ui.PANEL_HOVER : Ui.PANEL_HI));
    }

    private void drawControls(GuiGraphics g, Font f, int mx, int my) {
        button(g, restartX, 24, Ui.in(mx, my, restartX, btnY, 24, 18), false);
        Ui.iconRestart(g, restartX + 12, btnY + 9, 8, Ui.TEXT);

        button(g, playX, 30, Ui.in(mx, my, playX, btnY, 30, 18), false);
        if (ReplayClient.isPlaying()) {
            Ui.iconPause(g, playX + 15, btnY + 9, 8, Ui.TEXT);
        } else {
            Ui.iconPlay(g, playX + 15, btnY + 9, 9, Ui.TEXT);
        }

        for (int i = 0; i < Ui.SPEEDS.length; i++) {
            int x = pillsX + i * (PILL_W + 3);
            boolean selected = Math.abs(ReplayClient.speed() - Ui.SPEEDS[i]) < 0.01;
            button(g, x, PILL_W, Ui.in(mx, my, x, btnY, PILL_W, 18), selected);
            g.drawCenteredString(f, Ui.speed(Ui.SPEEDS[i]) + "×", x + PILL_W / 2, btnY + 5, selected ? 0xFF1A0E10 : Ui.TEXT);
        }
    }

    private void drawVote(GuiGraphics g, Font f, int mx, int my) {
        RewindPhase phase = ClientState.phase;
        boolean canVote = phase == RewindPhase.DEAD && !ClientState.voted;
        boolean hover = canVote && Ui.in(mx, my, voteX, voteY, voteW, 16);

        Component label;
        int border;
        if (phase == RewindPhase.RESTARTING) {
            label = Component.translatable("teamrewind.ui.restarting", ClientState.restartSeconds);
            border = Ui.AMBER;
        } else if (ClientState.voted) {
            label = Component.translatable("teamrewind.ui.voted");
            border = Ui.GREEN;
        } else {
            label = Component.translatable("teamrewind.ui.vote", Keys.VOTE.getTranslatedKeyMessage());
            border = Ui.ACCENT;
        }

        Ui.round(g, voteX, voteY, voteW, 16, 5, border);
        Ui.round(g, voteX + 1, voteY + 1, voteW - 2, 14, 4, hover ? Ui.PANEL_HOVER : Ui.PANEL_HI);
        int fillW;
        if (phase == RewindPhase.RESTARTING) {
            fillW = voteW - 2;
        } else {
            fillW = ClientState.needed <= 0 ? 0 : (int) ((voteW - 2) * (ClientState.votes / (double) ClientState.needed));
        }
        if (fillW >= 4) {
            Ui.round(g, voteX + 1, voteY + 1, fillW, 14, 4, phase == RewindPhase.RESTARTING ? 0x60FFB84D : 0x603DD68C);
        }
        g.drawString(f, label, voteX + 8, voteY + 4, Ui.TEXT, false);
        if (phase != RewindPhase.RESTARTING) {
            String count = ClientState.votes + "/" + ClientState.needed;
            g.drawString(f, count, voteX + voteW - 8 - f.width(count), voteY + 4, Ui.MUTED, false);
        }
    }

    // ================================================================== souris

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        if (button == 0) {
            if (Ui.in(mx, my, recapX, recapY, recapW, 18)) {
                this.minecraft.setScreen(StatsScreen.recap(this));
                return true;
            }
            if (ReplayClient.isReady()) {
                if (Ui.in(mx, my, trackX, trackY - 7, trackW, 20)) {
                    drag = Drag.TIMELINE;
                    ReplayClient.beginScrub(posAt(mx));
                    return true;
                }
                if (Ui.in(mx, my, restartX, btnY, 24, 18)) {
                    ReplayClient.restart();
                    return true;
                }
                if (Ui.in(mx, my, playX, btnY, 30, 18)) {
                    ReplayClient.togglePlay();
                    return true;
                }
                for (int i = 0; i < Ui.SPEEDS.length; i++) {
                    if (Ui.in(mx, my, pillsX + i * (PILL_W + 3), btnY, PILL_W, 18)) {
                        ReplayClient.setSpeed(Ui.SPEEDS[i]);
                        return true;
                    }
                }
                int rows = visibleRows();
                for (int i = 0; i < rows; i++) {
                    if (Ui.in(mx, my, listX, 26 + i * (ROW_H + 2), LIST_W, ROW_H)) {
                        ReplayPlayer.setTarget(ReplayPlayer.targets().get(i).uuid());
                        return true;
                    }
                }
            }
            if (Ui.in(mx, my, voteX, voteY, voteW, 16)) {
                ReplayClient.vote();
                return true;
            }
            if (Ui.in(mx, my, panelX, panelY, panelW, PANEL_H)) return true; // vide du panneau : ne tourne pas la camera
        }
        if (button == 0 || button == 1) {
            drag = Drag.ORBIT;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag == Drag.TIMELINE) {
            ReplayClient.scrubTo(posAt(mx));
            return true;
        }
        if (drag == Drag.ORBIT) {
            double scale = this.minecraft.getWindow().getGuiScale(); // pixels reels : meme sensibilite a toutes les tailles d'interface
            OrbitCamera.drag(dx * scale, dy * scale);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag == Drag.TIMELINE) {
            layout();
            ReplayClient.endScrub(posAt(mx));
        }
        drag = Drag.NONE;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        OrbitCamera.zoom(delta);
        return true;
    }

    // ================================================================== clavier

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.minecraft.setScreen(new PauseScreen(true));
            return true;
        }
        if (this.minecraft.options.keyChat.matches(keyCode, scanCode)) {
            this.minecraft.setScreen(new ChatScreen(""));
            return true;
        }
        if (this.minecraft.options.keyCommand.matches(keyCode, scanCode)) {
            this.minecraft.setScreen(new ChatScreen("/"));
            return true;
        }

        if (Keys.STATS.matches(keyCode, scanCode)) {
            this.minecraft.setScreen(StatsScreen.recap(this));
        } else if (Keys.VOTE.matches(keyCode, scanCode)) {
            ReplayClient.vote();
        } else if (Keys.REPLAY.matches(keyCode, scanCode)) {
            ReplayClient.restart();
        } else if (Keys.SLOWMO.matches(keyCode, scanCode)) {
            ReplayClient.cycleSpeed();
        } else if (Keys.CAMERA.matches(keyCode, scanCode)) {
            ReplayPlayer.cycleTarget((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
        } else if (keyCode == GLFW.GLFW_KEY_SPACE) {
            ReplayClient.togglePlay();
        } else if (keyCode == GLFW.GLFW_KEY_LEFT) {
            ReplayClient.seekBy((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -100 : -20);
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            ReplayClient.seekBy((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 100 : 20);
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }
}
