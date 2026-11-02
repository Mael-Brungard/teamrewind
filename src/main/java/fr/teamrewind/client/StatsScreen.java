package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.stats.RunRecord;
import javax.annotation.Nullable;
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
    static final int QUEST = 1;
    static final int RECAP = 2;
    static final int HISTORY = 3;
    static final int BOARD = 4;

    private static final String[] TAB_KEYS = {
            "teamrewind.tab.live", "teamrewind.tab.quest", "teamrewind.tab.recap", "teamrewind.tab.history", "teamrewind.tab.board"};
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
    private final int[] tabX = new int[5];
    private final int[] tabW = new int[5];
    /** Fenetre etroite : le titre cede sa place aux onglets. */
    private boolean titleHidden;

    // petits secrets : cliquer 5 fois sur le crane, ou le code Konami
    private static final int[] KONAMI = {
            GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_DOWN,
            GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT,
            GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_A};
    private int konami;
    private boolean cursed;
    private int skullClicks;
    private long skullAt;

    public StatsScreen(@Nullable Screen parent, int startTab) {
        super(Tr.t("teamrewind.stats.title"));
        this.parent = parent;
        this.tabs = new StatsTab[] {new LiveTab(), new QuestTab(), new RecapTab(this), new HistoryTab(this), new BoardTab()};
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
    protected void init() {
        super.init();
        UiSound.startAmbience();
        Jumpscare.maybe(40);
    }

    @Override
    public void removed() {
        UiSound.resetHover();
        UiSound.stopAmbience();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        UiSound.back();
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
        Fx.vignette(g, width, height, 0.0F, 0.0F, 0.0F, 0.75F);
        if (cursed) {
            Fx.tint(g, width, height, 0x700000, 0.20F);
            Fx.noise(g, width, height, 0.16F);
            Fx.tracking(g, width, height, 1.0F);
        }

        Fx.frame(g, px, py, pw, ph, 11);
        Fx.pixels(g, Fx.SKULL, px + 14, py + 9, 1, cursed ? Fx.BLOOD_BRIGHT : 0xFFD8CFC0, 0xFF1A0E10, 0);
        String title = Tr.t("teamrewind.stats.title").getString();
        int tabsWidth = 0;
        for (String key : TAB_KEYS) tabsWidth += f.width(Tr.t(key)) + 20;
        titleHidden = px + 31 + f.width(title) + 18 + tabsWidth > closeX() - 6;
        if (!titleHidden) Fx.glitch(g, f, title, px + 31, py + 12, 1.0F, Ui.TEXT, cursed ? 1.0F : 0.22F);
        String hoverKey = drawTabs(g, f, mx, my);
        String closeKey = drawClose(g, f, mx, my);
        if (Ui.in(mx, my, px + 12, py + 6, 16, 16)) hoverKey = "skull";

        double anim = Ui.ease((System.nanoTime() - tabSince) / (double) ANIM_NANOS);
        StatsTab t = tabs[tab];
        t.hover = null;
        t.bounds(px + 12, py + 38, pw - 24, ph - 38 - 12);
        t.render(g, f, mx, my, anim);
        Fx.runes(g, f, px + 14, py + ph - 11, pw - 28, 5, Ui.alpha(Fx.BLOOD_DARK, 0.85), 4.0);

        UiSound.hover(hoverKey != null ? hoverKey : closeKey != null ? closeKey : t.hover);
        if (t.tip != null) {
            g.renderComponentTooltip(f, t.tip, mx, my);
            t.tip = null;
        }
        DirectorPopup.render(g, f, width, height, 8, 8, width - 8, height - 8, true, false);
        Jumpscare.render(g, f, width, height);
        super.render(g, mx, my, partial);
    }

    /** @return la cle de l'onglet survole, ou null */
    private String drawTabs(GuiGraphics g, Font f, int mx, int my) {
        String over = null;
        int x = titleHidden ? px + 31 : px + 31 + f.width(Tr.t("teamrewind.stats.title")) + 18;
        for (int i = 0; i < tabs.length; i++) {
            Component label = Tr.t(TAB_KEYS[i]);
            int w = f.width(label) + 16;
            tabX[i] = x;
            tabW[i] = w;
            boolean selectedTab = i == tab;
            boolean hover = Ui.in(mx, my, x, py + 7, w, 17);
            if (hover) over = "tab" + i;
            Ui.round(g, x, py + 7, w, 17, 6, selectedTab ? Fx.BLOOD : (hover ? Ui.PANEL_HOVER : Ui.PANEL_HI));
            if (selectedTab) g.fill(x + 5, py + 22, x + w - 5, py + 23, Fx.BLOOD_BRIGHT);
            g.drawString(f, label, x + 8, py + 12, selectedTab ? 0xFFFFF4E8 : (hover ? Ui.TEXT : Ui.MUTED), false);
            if (i == QUEST && !selectedTab && ClientStats.activeExperiment() != null) { // une expérience attend : point qui bat
                g.fill(x + w - 6, py + 9, x + w - 2, py + 13, Ui.shade(Fx.BLOOD_BRIGHT, 0.3 * Fx.pulse(1.0)));
            }
            x += w + 4;
        }
        return over;
    }

    private String drawClose(GuiGraphics g, Font f, int mx, int my) {
        int x = closeX();
        boolean hover = Ui.in(mx, my, x, py + 7, 17, 17);
        Ui.round(g, x, py + 7, 17, 17, 6, hover ? Fx.BLOOD : Ui.PANEL_HI);
        g.drawCenteredString(f, "x", x + 9, py + 12, Ui.TEXT);
        return hover ? "close" : null;
    }

    private int closeX() {
        return px + pw - 12 - 17;
    }

    // ================================================================== entrées

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        if (button == 0) {
            if (DirectorPopup.click(mx, my)) return true;
            if (Ui.in(mx, my, closeX(), py + 7, 17, 17)) {
                onClose();
                return true;
            }
            for (int i = 0; i < tabs.length; i++) {
                if (Ui.in(mx, my, tabX[i], py + 7, tabW[i], 17)) {
                    if (i != tab) {
                        UiSound.tab();
                        switchTo(i);
                    }
                    return true;
                }
            }
            if (Ui.in(mx, my, px + 12, py + 6, 16, 16)) {
                skullClick();
                return true;
            }
            if (tabs[tab].click(mx, my)) {
                UiSound.click();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    /** Cinq clics rapides sur le crane : surprise. */
    private void skullClick() {
        long now = System.nanoTime();
        skullClicks = now - skullAt < 900_000_000L ? skullClicks + 1 : 1;
        skullAt = now;
        UiSound.play(ModSounds.UI_GLITCH, 0.6F, 0.8F + 0.12F * skullClicks);
        if (skullClicks >= 5) {
            skullClicks = 0;
            Jumpscare.trigger();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return tabs[tab].scroll(mx, my, delta) || super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // code Konami : active ou coupe le "mode maudit"
        konami = keyCode == KONAMI[konami] ? konami + 1 : (keyCode == KONAMI[0] ? 1 : 0);
        if (konami == KONAMI.length) {
            konami = 0;
            cursed = !cursed;
            UiSound.play(cursed ? ModSounds.UI_REC : ModSounds.UI_STATIC, 1.0F, 1.0F);
            if (cursed) UiSound.play(ModSounds.AMB_WHISPER, 0.8F, 0.9F);
        }

        if (Keys.STATS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        if (tabs[tab].key(keyCode)) return true;
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            UiSound.tab();
            switchTo(keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            UiSound.tab();
            switchTo(tab - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_TAB) {
            UiSound.tab();
            switchTo(tab + 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
