package fr.teamrewind.client;

import fr.teamrewind.stats.RunRecord;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Écran des statistiques : EN DIRECT, RÉCAP, HISTORIQUE, CLASSEMENT.
 * Ouvert avec H (partout) ou depuis le bouton "Récap" du replay.
 */
public final class StatsScreen extends Screen {
    static final int LIVE = 0;
    static final int RECAP = 1;
    static final int HISTORY = 2;
    static final int BOARD = 3;

    private static final String[] TAB_KEYS = {
            "teamrewind.tab.live", "teamrewind.tab.recap", "teamrewind.tab.history", "teamrewind.tab.board"};
    private static final long ANIM_NANOS = 650_000_000L;

    @Nullable
    private final Screen parent;
    private final StatsTab[] tabs;
    private int tab;
    private long tabSince;

    /** Run affichée dans le récap ; null = la dernière. */
    @Nullable
    private RunRecord selected;

    private int px;
    private int py;
    private int pw;
    private int ph;
    private final int[] tabX = new int[4];
    private final int[] tabW = new int[4];

    public StatsScreen(@Nullable Screen parent, int startTab) {
        super(Component.translatable("teamrewind.stats.title"));
        this.parent = parent;
        this.tabs = new StatsTab[] {new LiveTab(), new RecapTab(this), new HistoryTab(this), new BoardTab()};
        switchTo(startTab);
    }

    /** Ouvre le récap d'une run précise (ou de la dernière) depuis le replay. */
    public static StatsScreen recap(@Nullable Screen parent) {
        return new StatsScreen(parent, RECAP);
    }

    @Nullable
    RunRecord selectedRun() {
        return selected != null ? selected : ClientStats.last();
    }

    void select(RunRecord run, boolean showRecap) {
        selected = run;
        if (showRecap) switchTo(RECAP);
    }

    private void switchTo(int index) {
        tab = Math.floorMod(index, tabs.length);
        tabSince = System.nanoTime();
        tabs[tab].opened();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    // ================================================================== rendu

    private void layout() {
        pw = Math.min(width - 16, 540);
        ph = Math.min(height - 16, 330);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        layout();
        Font f = this.font;
        renderBackground(g);

        Ui.round(g, px, py, pw, ph, 8, 0xF0101319);
        g.fill(px + 14, py + 8, px + 17, py + 22, Ui.ACCENT);
        g.drawString(f, Component.translatable("teamrewind.stats.title").withStyle(ChatFormatting.BOLD),
                px + 22, py + 11, Ui.TEXT, false);
        drawTabs(g, f, mx, my);
        drawClose(g, f, mx, my);

        double anim = Ui.ease((System.nanoTime() - tabSince) / (double) ANIM_NANOS);
        StatsTab t = tabs[tab];
        t.bounds(px + 12, py + 38, pw - 24, ph - 38 - 12);
        t.render(g, f, mx, my, anim);

        if (t.tip != null) {
            g.renderComponentTooltip(f, t.tip, mx, my);
            t.tip = null;
        }
        super.render(g, mx, my, partial);
    }

    private void drawTabs(GuiGraphics g, Font f, int mx, int my) {
        int x = px + 22 + f.width(Component.translatable("teamrewind.stats.title")) + 18;
        for (int i = 0; i < tabs.length; i++) {
            Component label = Component.translatable(TAB_KEYS[i]);
            int w = f.width(label) + 16;
            tabX[i] = x;
            tabW[i] = w;
            boolean selectedTab = i == tab;
            boolean hover = Ui.in(mx, my, x, py + 7, w, 17);
            Ui.round(g, x, py + 7, w, 17, 6, selectedTab ? Ui.ACCENT : (hover ? Ui.PANEL_HOVER : Ui.PANEL_HI));
            g.drawString(f, label, x + 8, py + 12, selectedTab ? 0xFF1A0E10 : Ui.TEXT, false);
            x += w + 4;
        }
    }

    private void drawClose(GuiGraphics g, Font f, int mx, int my) {
        int x = closeX();
        boolean hover = Ui.in(mx, my, x, py + 7, 17, 17);
        Ui.round(g, x, py + 7, 17, 17, 6, hover ? Ui.ACCENT : Ui.PANEL_HI);
        g.drawCenteredString(f, "x", x + 9, py + 12, Ui.TEXT);
    }

    private int closeX() {
        return px + pw - 12 - 17;
    }

    // ================================================================== entrées

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        if (button == 0) {
            if (Ui.in(mx, my, closeX(), py + 7, 17, 17)) {
                onClose();
                return true;
            }
            for (int i = 0; i < tabs.length; i++) {
                if (Ui.in(mx, my, tabX[i], py + 7, tabW[i], 17)) {
                    if (i != tab) switchTo(i);
                    return true;
                }
            }
            if (tabs[tab].click(mx, my)) return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return tabs[tab].scroll(mx, my, delta) || super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (Keys.STATS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_4) {
            switchTo(keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            switchTo(tab - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_TAB) {
            switchTo(tab + 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
