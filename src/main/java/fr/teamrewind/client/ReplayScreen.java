package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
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
 * Interface du replay, en "images retrouvees" : un camescope qui rejoue la mort de l'equipe.
 * Cinematique de deces (electrocardiogramme qui s'aplatit, tampon), filtres de camera (touche V),
 * timeline en sang, bougies pour le vote, compte a rebours dramatique, sons partout.
 * La timeline reste partagee avec tous les joueurs ; glisser dans le decor tourne la camera, la molette zoome.
 */
public final class ReplayScreen extends Screen {
    private enum Drag { NONE, TIMELINE, ORBIT }

    private static final int PANEL_H = 92;
    private static final int LIST_W = 124;
    private static final int ROW_H = 20;
    private static final int PILL_W = 36;

    private static final double CINEMA_END = 4.8;
    private static final double CINEMA_FADE = 3.7;
    private static final double EKG_SPAN = 2.6;
    private static final double EKG_FLAT = 1.5;
    private static final double STAMP_AT = 1.65;

    private static long skippedFor;
    private static long soundedFor;
    private static long stampedFor;

    private Drag drag = Drag.NONE;

    // bouton "Recap" et position de la souris (pour le survol)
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

    // petits etats d'ambiance
    private boolean ambience;
    private int lastVotes;
    private int lastSecond = -1;
    private long secondAt;
    private long ownVoteAt;
    private Component lastToast;
    private Component filterToast;
    private Component filterTip;
    private long filterToastUntil;
    /** Jusqu'a cet instant, la barre des filtres attire l'oeil (une fois par replay). */
    private long filterHintUntil;
    private static long filterHintedFor;
    private int filterBarX;
    private int filterBarY;
    private int filterBarW;
    private int filterKeyW;

    public ReplayScreen() {
        super(Component.translatable("teamrewind.ui.title"));
    }

    @Override
    protected void init() {
        super.init();
        lastVotes = ClientState.votes;
        Jumpscare.maybe(30);
        if (filterHintedFor != ClientState.deathAt) { // la barre des filtres clignote 12 s la premiere fois
            filterHintedFor = ClientState.deathAt;
            filterHintUntil = System.nanoTime() + 12_000_000_000L + (long) (CINEMA_END * 1.0e9);
        }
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
        if (p == RewindPhase.PLAYING || p == RewindPhase.WAITING) {
            onClose();
            return;
        }
        if (!ambience && cinemaTime() > 3.2) {
            ambience = true;
            UiSound.startAmbience();
        }
        // chaque bougie qui s'allume : un petit rituel sonore (sauf notre propre clic, deja joue)
        if (ClientState.votes > lastVotes) {
            if (System.nanoTime() - ownVoteAt > 1_200_000_000L) UiSound.play(ModSounds.UI_VOTE, 0.9F, UiSound.jitter(0.05F));
            if (ClientState.needed > 0 && ClientState.votes >= ClientState.needed) {
                UiSound.play(ModSounds.UI_VOTE_ALL, 1.0F, 1.0F);
            }
        }
        lastVotes = ClientState.votes;
        // compte a rebours : un coup sourd par seconde, de plus en plus aigu
        if (p == RewindPhase.RESTARTING && ClientState.restartSeconds != lastSecond) {
            lastSecond = ClientState.restartSeconds;
            secondAt = System.nanoTime();
            float k = 1.0F - Math.min(1.0F, lastSecond / 6.0F);
            UiSound.play(ModSounds.UI_COUNTDOWN, 1.0F, 0.8F + 0.5F * k);
        }
    }

    @Override
    public void removed() {
        ReplayClient.cancelScrub();
        drag = Drag.NONE;
        UiSound.resetHover();
        UiSound.stopAmbience();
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

    // ================================================================== cinematique de deces

    /** Secondes depuis la mort ; tres grand si la cinematique est finie, passee ou sans objet. */
    private static double cinemaTime() {
        if (ClientState.deathAt == 0L || ClientState.phase != RewindPhase.DEAD) return 1.0e9;
        if (skippedFor == ClientState.deathAt) return 1.0e9;
        return (System.nanoTime() - ClientState.deathAt) / 1.0e9;
    }

    private static boolean cinemaActive() {
        return cinemaTime() < CINEMA_END;
    }

    private static void skipCinema() {
        skippedFor = ClientState.deathAt;
    }

    private static double gauss(double x, double c, double w, double a) {
        double d = (x - c) / w;
        return a * Math.exp(-d * d);
    }

    /** Un battement de coeur d'electrocardiogramme (P, QRS, T), puis plus rien. */
    private static double beat(double tt) {
        if (tt >= EKG_FLAT && !ClientState.victory) return 0.0; // en cas de victoire, le coeur continue de battre
        double p = (tt % 0.62) / 0.62;
        return gauss(p, 0.14, 0.035, 0.14) + gauss(p, 0.27, 0.008, -0.14) + gauss(p, 0.30, 0.011, 1.0)
                + gauss(p, 0.335, 0.010, -0.28) + gauss(p, 0.58, 0.05, 0.22);
    }

    private void drawCinema(GuiGraphics g, Font f) {
        double t = cinemaTime();
        if (t >= CINEMA_END) return;
        if (soundedFor != ClientState.deathAt) {
            soundedFor = ClientState.deathAt;
            UiSound.play(ClientState.victory ? ModSounds.UI_QUEST : ModSounds.DEATH_FLATLINE, 0.9F, 1.0F);
        }
        float cover = t < CINEMA_FADE ? 1.0F : (float) (1.0 - (t - CINEMA_FADE) / (CINEMA_END - CINEMA_FADE));
        g.fill(0, 0, width, height, Ui.alpha(0xFF000000, 0.97 * cover));
        Fx.vignette(g, width, height, 0.5F, 0.0F, 0.02F, 0.9F * cover);

        // electrocardiogramme
        int midY = (int) (height * 0.40);
        int amp = Math.max(18, height / 9);
        int head = (int) Math.min(width, t / EKG_SPAN * width);
        int prev = midY;
        int tone = ClientState.victory ? Ui.GOLD : Fx.BLOOD_BRIGHT;
        int line = Ui.alpha(tone, cover);
        int glow = Ui.alpha(ClientState.victory ? Ui.shade(Ui.GOLD, -0.4) : Fx.BLOOD, 0.35 * cover);
        for (int x = 0; x <= head && x < width; x++) {
            int y = midY - (int) Math.round(beat(x / (double) width * EKG_SPAN) * amp);
            int lo = Math.min(prev, y);
            int hi = Math.max(prev, y);
            g.fill(x, lo - 1, x + 1, hi + 2, glow);
            g.fill(x, lo, x + 1, hi + 1, line);
            prev = y;
        }
        if (head < width) {
            g.fill(head - 1, prev - 2, head + 3, prev + 3, Ui.alpha(0xFFFFE0E0, cover));
        }

        // tampon
        int cx = width / 2;
        int sy = midY + amp + 40;
        if (t >= STAMP_AT) {
            if (stampedFor != ClientState.deathAt) {
                stampedFor = ClientState.deathAt;
                UiSound.play(ModSounds.UI_STAMP, 1.0F, 0.9F);
            }
            String text = Component.translatable(ClientState.victory ? "teamrewind.cinema.victory" : "teamrewind.cinema.pronounced").getString();
            float finalScale = Mth.clamp((width - 60) / (float) (f.width(text) + 14), 1.0F, 2.4F);
            double slam = Math.max(0.0, 1.0 - (t - STAMP_AT) / 0.14);
            float scale = finalScale * (1.0F + (Fx.calm() ? 0.0F : (float) (2.0 * slam)));
            Fx.stamp(g, f, text, cx, sy, scale, -6.0F, tone, cover);
        }
        // le nom, le message, l'epitaphe
        int ty = sy + 38;
        if (t >= 2.2) {
            float a = (float) Math.min(1.0, (t - 2.2) / 0.5) * cover;
            String name = ClientState.victimName.isEmpty() ? "???" : ClientState.victimName;
            Fx.bleeding(g, f, name, cx, ty, 2.0F, Ui.alpha(Ui.TEXT, a));
            List<FormattedCharSequence> lines = f.split(ClientState.deathMessage, Math.max(120, width - 80));
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                FormattedCharSequence seq = lines.get(i);
                g.drawString(f, seq, cx - f.width(seq) / 2, ty + 24 + i * 11, Ui.alpha(Ui.MUTED, a), false);
            }
        }
        if (t >= 2.9) {
            float a = (float) Math.min(1.0, (t - 2.9) / 0.6) * cover;
            Component epitaph = epitaph().copy().withStyle(ChatFormatting.ITALIC);
            g.drawCenteredString(f, epitaph, cx, ty + 52, Ui.alpha(tone, a));
        }
        if (t >= 0.8 && t < CINEMA_FADE) {
            g.drawCenteredString(f, Component.translatable("teamrewind.cinema.skip"), cx, height - 22, Ui.alpha(Ui.MUTED, 0.55));
        }
        Fx.noise(g, width, height, 0.10F * cover);
        Fx.scanlines(g, width, height, 0.18F * cover);
    }

    private static Component epitaph() {
        int n = Math.abs(ClientState.victimName.hashCode()) % (ClientState.victory ? 3 : 8);
        return Component.translatable(ClientState.victory ? "teamrewind.epitaph.v." + n : "teamrewind.epitaph." + n);
    }

    // ================================================================== filtres

    /** Voile de fond propre a chaque filtre ; la vraie utilite des filtres est dans ReplayPlayer (nuit, contours...). */
    private void drawFilter(GuiGraphics g) {
        boolean vhs = Config.VHS_NOISE.get();
        switch (ReplayFilter.current) {
            case RAW -> {
                Fx.vignette(g, width, height, 0.0F, 0.0F, 0.0F, 0.35F);
                if (vhs) Fx.scanlines(g, width, height, 0.08F);
            }
            case NIGHT -> {
                Fx.tint(g, width, height, 0x00FF55, 0.10F);
                Fx.vignette(g, width, height, 0.0F, 0.06F, 0.0F, 0.75F);
                if (vhs) {
                    Fx.scanlines(g, width, height, 0.16F);
                    Fx.noise(g, width, height, 0.10F);
                }
            }
            case THREAT -> {
                Fx.tint(g, width, height, 0x8A0000, 0.10F);
                Fx.vignette(g, width, height, 0.45F, 0.0F, 0.0F, 0.60F);
                if (vhs) Fx.scanlines(g, width, height, 0.10F);
            }
            case AUTOPSY -> {
                Fx.tint(g, width, height, 0x14141C, 0.22F);
                Fx.vignette(g, width, height, 0.0F, 0.0F, 0.0F, 0.65F);
                if (vhs) Fx.noise(g, width, height, 0.08F);
            }
        }
    }

    private void setFilter(ReplayFilter next) {
        if (next == ReplayFilter.current) return;
        ReplayFilter.current = next;
        ReplayPlayer.refreshFilter();
        filterToast = Component.translatable("teamrewind.toast.filter",
                Component.translatable(next.nameKey()), Component.translatable(next.descKey()));
        filterToastUntil = System.nanoTime() + 3_500_000_000L;
        filterHintUntil = 0L;
        UiSound.play(ModSounds.UI_FILTER, 0.9F, UiSound.jitter(0.05F));
    }

    private void cycleFilter(int dir) {
        setFilter(ReplayFilter.step(ReplayFilter.current, dir));
    }

    /**
     * La barre des filtres, juste au-dessus de la timeline : la touche, les quatre filtres (cliquables), le filtre
     * actif en rouge. Elle clignote au debut du replay pour qu'on sache qu'on peut en changer.
     */
    private void drawFilterBar(GuiGraphics g, Font f, int mx, int my) {
        if (!ReplayClient.isReady()) return;
        ReplayFilter[] all = ReplayFilter.values();
        filterBarX = panelX;
        filterBarY = panelY - 32;
        filterBarW = panelW;
        String key = Keys.FILTER.getTranslatedKeyMessage().getString();
        filterKeyW = Math.max(20, f.width(key) + 12);
        int gap = 3;
        int pillsW = filterBarW - filterKeyW - gap;
        int pillW = (pillsW - gap * (all.length - 1)) / all.length;

        boolean hint = System.nanoTime() < filterHintUntil && !cinemaActive();
        double pulse = hint ? 0.5 + 0.5 * Math.sin(Fx.now() * 5.0) : 0.0;
        int keyColor = hint ? Ui.shade(Fx.BLOOD_BRIGHT, 0.1 * pulse) : Ui.PANEL_HI;
        Ui.round(g, filterBarX, filterBarY, filterKeyW, 18, 5, keyColor);
        g.drawCenteredString(f, key, filterBarX + filterKeyW / 2, filterBarY + 5, hint ? 0xFFFFF4E8 : Ui.TEXT);

        for (int i = 0; i < all.length; i++) {
            int x = filterBarX + filterKeyW + gap + i * (pillW + gap);
            boolean selected = all[i] == ReplayFilter.current;
            boolean over = Ui.in(mx, my, x, filterBarY, pillW, 18);
            Ui.round(g, x, filterBarY, pillW, 18, 5, selected ? Fx.BLOOD : (over ? Ui.PANEL_HOVER : Ui.PANEL_HI));
            if (selected) g.fill(x + 4, filterBarY + 17, x + pillW - 4, filterBarY + 18, Fx.BLOOD_BRIGHT);
            else if (hint) g.fill(x + 4, filterBarY + 17, x + pillW - 4, filterBarY + 18, Ui.alpha(Fx.BLOOD_BRIGHT, 0.3 + 0.5 * pulse));
            String label = f.plainSubstrByWidth(Component.translatable(all[i].nameKey()).getString(), pillW - 6);
            g.drawCenteredString(f, label, x + pillW / 2, filterBarY + 5, selected ? 0xFFFFF4E8 : (over ? Ui.TEXT : Ui.MUTED));
            if (over && !selected) {
                this.filterTip = Component.translatable(all[i].descKey());
            }
        }
        if (hint) {
            Component h = Component.translatable("teamrewind.ui.filter_hint", key);
            int hw = f.width(h);
            if (hw + 8 < width - 24) {
                int hx = Mth.clamp(filterBarX + filterBarW / 2 - hw / 2, 8, width - hw - 8);
                g.drawString(f, h, hx, filterBarY - 12, Ui.alpha(Fx.BLOOD_BRIGHT, 0.6 + 0.4 * pulse), true);
            }
        }
    }

    private int filterAt(double mx, double my) {
        if (!ReplayClient.isReady() || !Ui.in(mx, my, filterBarX, filterBarY, filterBarW, 18)) return -1;
        ReplayFilter[] all = ReplayFilter.values();
        int gap = 3;
        int pillW = (filterBarW - filterKeyW - gap - gap * (all.length - 1)) / all.length;
        for (int i = 0; i < all.length; i++) {
            int x = filterBarX + filterKeyW + gap + i * (pillW + gap);
            if (Ui.in(mx, my, x, filterBarY, pillW, 18)) return i;
        }
        return -2; // sur la touche : filtre suivant
    }

    // ================================================================== rendu

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        layout();
        lastMx = mx;
        lastMy = my;
        Font f = this.font;
        boolean cinema = cinemaActive();
        UiSound.hover(cinema ? null : hoverKey(mx, my));

        filterTip = null;
        drawFilter(g);
        drawDeathCard(g, f);
        drawTargets(g, f, mx, my);
        drawAutopsyLog(g, f, mx, my);
        drawToast(g, f);
        drawHint(g, f);
        drawOsd(g, f);
        drawFilterBar(g, f, mx, my);

        Fx.frame(g, panelX, panelY, panelW, PANEL_H, 7);
        if (ReplayClient.isReady()) {
            drawTimeline(g, f, mx, my);
            drawControls(g, f, mx, my);
            drawCandles(g);
        } else {
            Component status = ReplayClient.isLoading()
                    ? Component.translatable("teamrewind.ui.loading", ReplayClient.loadPercent())
                    : Component.translatable("teamrewind.ui.no_replay");
            g.drawCenteredString(f, status.copy().withStyle(ChatFormatting.GRAY), width / 2, panelY + 34, Ui.MUTED);
        }
        drawVote(g, f, mx, my);
        drawRestarting(g, f);
        drawCinema(g, f);
        DirectorPopup.render(g, f, width, height, 12, 30, visibleRows() > 0 ? listX - 10 : width - 12, panelY - 56, false);
        Jumpscare.render(g, f, width, height);
        super.render(g, mx, my, partial);
        if (filterTip != null && !cinemaActive()) g.renderTooltip(f, f.split(filterTip, Math.max(120, Math.min(220, width / 2))), mx, my);
    }

    private String hoverKey(int mx, int my) {
        if (Ui.in(mx, my, recapX, recapY, recapW, 18)) return "recap";
        if (ReplayClient.isReady()) {
            int fa = filterAt(mx, my);
            if (fa >= 0) return "filter" + fa;
            if (fa == -2) return "filterkey";
            if (autopsyRowAt(mx, my) >= 0) return "hit" + autopsyRowAt(mx, my);
            if (Ui.in(mx, my, trackX, trackY - 7, trackW, 20)) return "track";
            if (Ui.in(mx, my, restartX, btnY, 24, 18)) return "restart";
            if (Ui.in(mx, my, playX, btnY, 30, 18)) return "play";
            for (int i = 0; i < Ui.SPEEDS.length; i++) {
                if (Ui.in(mx, my, pillsX + i * (PILL_W + 3), btnY, PILL_W, 18)) return "speed" + i;
            }
            int rows = visibleRows();
            for (int i = 0; i < rows; i++) {
                if (Ui.in(mx, my, listX, 26 + i * (ROW_H + 2), LIST_W, ROW_H)) return "cam" + i;
            }
        }
        if (ClientState.phase == RewindPhase.DEAD && !ClientState.voted && Ui.in(mx, my, voteX, voteY, voteW, 16)) return "vote";
        return null;
    }

    private void drawDeathCard(GuiGraphics g, Font f) {
        int x = 12;
        int y = 12;
        int w = Math.max(120, Math.min(290, width - 24 - (visibleRows() > 0 ? LIST_W + 12 : 0)));
        List<FormattedCharSequence> lines = f.split(ClientState.deathMessage, w - 42);
        int shown = Math.min(2, lines.size());
        int h = 34 + shown * 10;

        Fx.frame(g, x, y, w, h, 3);
        Fx.tomb(g, x + 10, y + 11, 12, 17, 0xFF6C6470, 0xFF3A343C, true);
        Component title = Component.translatable(ClientState.victory ? "teamrewind.ui.title.victory" : "teamrewind.ui.title");
        Fx.glitch(g, f, title.getString(), x + 30, y + 10, 1.0F, ClientState.victory ? Ui.GOLD : Fx.BLOOD_BRIGHT, 0.35F);
        for (int i = 0; i < shown; i++) {
            g.drawString(f, lines.get(i), x + 30, y + 24 + i * 10, Ui.TEXT, false);
        }

        // Bouton "Recap" sous la carte : notes et stats de la run qui vient de se terminer.
        recapX = x;
        recapY = y + h + 6;
        recapW = w;
        Component label = Component.translatable("teamrewind.ui.recap", Keys.STATS.getTranslatedKeyMessage());
        boolean hover = Ui.in(lastMx, lastMy, recapX, recapY, recapW, 18);
        Ui.round(g, recapX, recapY, recapW, 18, 5, hover ? Ui.PANEL_HOVER : Ui.PANEL);
        g.fill(recapX, recapY + 4, recapX + 2, recapY + 14, hover ? Fx.BLOOD_BRIGHT : Fx.BLOOD);
        Fx.pixels(g, Fx.SKULL, recapX + 7, recapY + 3, 1, hover ? 0xFFFFF4E8 : 0xFFD8CFC0, 0xFF1A0E10, 0);
        g.drawString(f, label, recapX + 24, recapY + 5, Ui.TEXT, false);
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
            if (selected) g.fill(listX, y + 4, listX + 2, y + ROW_H - 4, Fx.BLOOD_BRIGHT);
            Ui.face(g, t.uuid(), listX + 8, y + 2, 16);
            g.drawString(f, f.plainSubstrByWidth(t.name(), LIST_W - 36), listX + 30, y + 6, selected ? Ui.TEXT : Ui.MUTED, false);
        }
    }

    // ================================================================== filtre "Autopsie"

    private static final int LOG_W = 150;
    private static final int LOG_ROWS = 7;

    /** Les derniers coups, du plus recent au plus ancien : (indice dans ReplayPlayer.hits()). */
    private int[] logRows() {
        List<ReplayPlayer.Hit> hits = ReplayPlayer.hits();
        int n = Math.min(LOG_ROWS, hits.size());
        int[] rows = new int[n];
        for (int i = 0; i < n; i++) rows[i] = hits.size() - 1 - i;
        return rows;
    }

    private int logX() {
        return 12;
    }

    private int logY() {
        return recapY + 18 + 6;
    }

    private int autopsyRowAt(double mx, double my) {
        if (!ReplayFilter.current.marksHits() || !ReplayClient.isReady()) return -1;
        int[] rows = logRows();
        for (int i = 0; i < rows.length; i++) {
            if (Ui.in(mx, my, logX(), logY() + 14 + i * 11, LOG_W, 11)) return rows[i];
        }
        return -1;
    }

    private int hitMarkerAt(double mx, double my) {
        if (!ReplayFilter.current.marksHits() || !ReplayClient.isReady()) return -1;
        if (!Ui.in(mx, my, trackX - 3, trackY - 9, trackW + 6, 24)) return -1;
        int len = Math.max(1, ReplayClient.length());
        List<ReplayPlayer.Hit> hits = ReplayPlayer.hits();
        for (int i = 0; i < hits.size(); i++) {
            int x = trackX + (int) (trackW * Mth.clamp(hits.get(i).frame() / (double) len, 0.0, 1.0));
            if (Math.abs(mx - x) <= 3) return i;
        }
        return -1;
    }

    private void jumpToHit(ReplayPlayer.Hit hit) {
        double pos = Math.max(0, hit.frame() - 20); // une seconde avant le coup, pour voir d'ou il vient
        UiSound.play(ModSounds.UI_SEEK, 0.8F, UiSound.jitter(0.05F));
        ReplayPlayer.setTarget(hit.uuid());
        ReplayClient.beginScrub(pos);
        ReplayClient.endScrub(pos);
    }

    /** Journal des coups (filtre "Autopsie") : l'heure, qui, et une tete de mort sur le dernier. */
    private void drawAutopsyLog(GuiGraphics g, Font f, int mx, int my) {
        if (!ReplayFilter.current.marksHits() || !ReplayClient.isReady() || cinemaActive()) return;
        int x = logX();
        int y = logY();
        int[] rows = logRows();
        int h = 18 + Math.max(1, rows.length) * 11 + 4;
        Ui.round(g, x, y, LOG_W, h, 5, Ui.PANEL);
        g.fill(x, y + 4, x + 2, y + h - 4, Fx.BLOOD);
        g.drawString(f, Component.translatable("teamrewind.autopsy.title", ReplayPlayer.hits().size()), x + 7, y + 5, Ui.TEXT, false);
        if (rows.length == 0) {
            g.drawString(f, Component.translatable("teamrewind.autopsy.none"), x + 7, y + 17, Ui.MUTED, false);
            return;
        }
        int last = ReplayPlayer.hits().size() - 1;
        for (int i = 0; i < rows.length; i++) {
            ReplayPlayer.Hit hit = ReplayPlayer.hits().get(rows[i]);
            int ry = y + 14 + i * 11;
            boolean over = Ui.in(mx, my, x, ry, LOG_W, 11);
            if (over) g.fill(x + 3, ry, x + LOG_W - 3, ry + 11, 0x30FFFFFF);
            String line = Ui.time(hit.frame()) + "  " + f.plainSubstrByWidth(hit.name(), LOG_W - 52);
            g.drawString(f, line, x + 7, ry + 2, rows[i] == last ? Fx.BLOOD_BRIGHT : Ui.MUTED, false);
            if (rows[i] == last) Fx.pixels(g, Fx.SKULL, x + LOG_W - 16, ry + 1, 1, 0xFFD8CFC0, 0xFF1A0E10, 0);
        }
    }

    /** Reperes des coups sur la timeline (filtre "Autopsie"). */
    private void drawHitMarkers(GuiGraphics g) {
        if (!ReplayFilter.current.marksHits()) return;
        int len = Math.max(1, ReplayClient.length());
        List<ReplayPlayer.Hit> hits = ReplayPlayer.hits();
        for (int i = 0; i < hits.size(); i++) {
            int x = trackX + (int) (trackW * Mth.clamp(hits.get(i).frame() / (double) len, 0.0, 1.0));
            boolean fatal = i == hits.size() - 1;
            g.fill(x - 1, trackY - 5, x + 2, trackY + 11, fatal ? 0xFFFFE0E0 : Fx.BLOOD_BRIGHT);
            g.fill(x - 3, trackY - 5, x + 4, trackY - 3, fatal ? 0xFFFFE0E0 : Fx.BLOOD_BRIGHT);
        }
    }

    private void drawToast(GuiGraphics g, Font f) {
        Component t = ReplayClient.toast();
        if (t != null && t != lastToast) UiSound.play(ModSounds.UI_TOAST, 0.7F, UiSound.jitter(0.05F));
        lastToast = t;
        if (t == null && filterToast != null && System.nanoTime() < filterToastUntil) t = filterToast;
        if (t == null) return;
        int maxText = Math.max(40, width - 48);
        List<FormattedCharSequence> one = f.split(t, maxText); // une seule ligne : le surplus est coupe
        if (one.isEmpty()) return;
        int w = Math.min(f.width(t), maxText) + 24;
        int x = (width - w) / 2;
        int y = panelY - 54;
        Ui.round(g, x, y, w, 16, 5, Ui.PANEL_HOVER);
        g.fill(x, y + 3, x + 2, y + 13, Fx.BLOOD_BRIGHT);
        g.drawString(f, one.get(0), x + 12, y + 4, Ui.TEXT, false);
    }

    private void drawHint(GuiGraphics g, Font f) {
        if (!ReplayClient.isReady()) return;
        Component hint = Component.translatable("teamrewind.ui.hint");
        if (f.width(hint) + 24 > width) return;
        g.drawString(f, hint, panelX, panelY - 12, Ui.MUTED, false);
    }

    /** Indicateur de camescope en haut de l'ecran, s'il y a la place : lecture, vitesse, camera suivie. */
    private void drawOsd(GuiGraphics g, Font f) {
        if (!ReplayClient.isReady()) return;
        String mode = ReplayClient.isPlaying() ? "PLAY " + Ui.speed(ReplayClient.speed()) + "×" : "PAUSE";
        String cam = "";
        for (ReplayPlayer.Target t : ReplayPlayer.targets()) {
            if (t.uuid().equals(ReplayPlayer.target())) cam = "  CAM " + f.plainSubstrByWidth(t.name(), 90);
        }
        String text = mode + cam;
        int tw = f.width(text);
        int freeL = 12 + Math.max(120, Math.min(290, width - 24 - (visibleRows() > 0 ? LIST_W + 12 : 0))) + 12;
        int freeR = (visibleRows() > 0 ? listX : width) - 12;
        if (freeR - freeL < tw + 8) return;
        int x = freeL + (freeR - freeL - tw) / 2;
        boolean blink = Fx.calm() || (int) (Fx.now() * 1.6) % 2 == 0;
        g.drawString(f, text, x, 14, blink ? Ui.TEXT : Ui.MUTED, true);
        if (ReplayFilter.current.highlightsThreats()) { // filtre "Menaces" : combien de monstres autour du joueur suivi
            int n = ReplayPlayer.threatCount(24.0);
            Component threat = Component.translatable("teamrewind.threat.count", n);
            int w = f.width(threat);
            if (freeR - freeL >= w + 8) {
                g.drawString(f, threat, freeL + (freeR - freeL - w) / 2, 26, n > 0 ? Fx.BLOOD_BRIGHT : Ui.MUTED, true);
            }
        }
    }

    private void drawTimeline(GuiGraphics g, Font f, int mx, int my) {
        double pos = ReplayClient.position();
        int len = Math.max(1, ReplayClient.length());
        String total = Ui.time(len);
        String now = Ui.time(pos);

        // "REC" qui clignote + temps courant ; temps total a droite ; filtre au milieu
        boolean on = Fx.calm() || (int) (Fx.now() * 1.2) % 2 == 0;
        int hy = panelY + 10;
        if (on) Ui.round(g, trackX, hy + 1, 6, 6, 3, Fx.BLOOD_BRIGHT);
        g.drawString(f, "REC", trackX + 10, hy, Fx.BLOOD_BRIGHT, false);
        int nowX = trackX + 10 + f.width("REC") + 8;
        g.drawString(f, now, nowX, hy, Ui.TEXT, false);
        g.drawString(f, total, trackX + trackW - f.width(total), hy, Ui.MUTED, false);

        boolean over = Ui.in(mx, my, trackX, trackY - 7, trackW, 20);
        boolean hot = over || drag == Drag.TIMELINE;

        int played = (int) (trackW * Mth.clamp(pos / len, 0.0, 1.0));
        Fx.bloodBar(g, trackX, trackY, trackW, 6, (float) Mth.clamp(pos / len, 0.0, 1.0), Fx.BLOOD);
        int seconds = len / 20;
        if (seconds > 0 && trackW / (double) seconds >= 7.0) { // un repere par seconde
            for (int s = 1; s <= seconds; s++) {
                int x = trackX + (int) (trackW * (s * 20.0 / len));
                if (x < trackX + trackW - 2) g.fill(x, trackY + 1, x + 1, trackY + 5, 0x40FFFFFF);
            }
        }
        drawHitMarkers(g);
        // l'instant de la mort : une petite croix au bout de la bande
        g.fill(trackX + trackW - 1, trackY - 4, trackX + trackW, trackY + 10, Ui.TEXT);
        g.fill(trackX + trackW - 4, trackY - 1, trackX + trackW + 3, trackY, Ui.TEXT);

        int knob = hot ? 12 : 8;
        Ui.round(g, trackX + played - knob / 2, trackY + 3 - knob / 2, knob, knob, knob / 2, 0xFFEDE4D0);
        if (hot) Ui.round(g, trackX + played - 2, trackY + 1, 4, 4, 2, Fx.BLOOD);

        if (over && drag != Drag.TIMELINE) { // bulle avec le temps sous la souris
            String label = Ui.time(posAt(mx));
            int w = f.width(label) + 10;
            int bx = Mth.clamp(mx - w / 2, trackX, trackX + trackW - w);
            Ui.round(g, bx, trackY - 24, w, 14, 4, Ui.PANEL_HOVER);
            g.drawString(f, label, bx + 5, trackY - 21, Ui.TEXT, false);
        }
    }

    private void button(GuiGraphics g, int x, int w, boolean hover, boolean selected) {
        Ui.round(g, x, btnY, w, 18, 5, selected ? Fx.BLOOD : (hover ? Ui.PANEL_HOVER : Ui.PANEL_HI));
        if (selected) g.fill(x + 4, btnY + 17, x + w - 4, btnY + 18, Fx.BLOOD_BRIGHT);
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
            g.drawCenteredString(f, Ui.speed(Ui.SPEEDS[i]) + "×", x + PILL_W / 2, btnY + 5, selected ? 0xFFFFF4E8 : Ui.TEXT);
        }
    }

    /** Une bougie par joueur necessaire au vote : elle s'allume a chaque vote (s'il y a la place). */
    private void drawCandles(GuiGraphics g) {
        int n = ClientState.needed;
        if (n <= 0) return;
        int pitch = 14;
        int left = trackX + trackW - (n * pitch - 4);
        int minLeft = pillsX + Ui.SPEEDS.length * (PILL_W + 3) + 12;
        if (left < minLeft) return;
        boolean all = ClientState.phase == RewindPhase.RESTARTING;
        for (int i = 0; i < n; i++) {
            Fx.candle(g, left + i * pitch, btnY + 2, all || i < ClientState.votes, i * 7 + 3);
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
            border = canVote && !hover ? Ui.shade(Fx.BLOOD_BRIGHT, -0.35 + 0.35 * Fx.pulse(1.4)) : Fx.BLOOD_BRIGHT;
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
            Ui.round(g, voteX + 1, voteY + 1, fillW, 14, 4, phase == RewindPhase.RESTARTING ? 0x70FFB84D : 0x80B3121B);
        }
        g.drawString(f, label, voteX + 8, voteY + 4, Ui.TEXT, false);
        if (phase != RewindPhase.RESTARTING) {
            String count = ClientState.votes + "/" + ClientState.needed;
            g.drawString(f, count, voteX + voteW - 8 - f.width(count), voteY + 4, Ui.MUTED, false);
        }
    }

    /** Compte a rebours avant la fermeture du monde : l'ecran rougit et le chiffre tremble. */
    private void drawRestarting(GuiGraphics g, Font f) {
        if (ClientState.phase != RewindPhase.RESTARTING) return;
        int s = Math.max(0, ClientState.restartSeconds);
        float k = 1.0F - Math.min(1.0F, s / 6.0F);
        Fx.tint(g, width, height, 0x1A0000, 0.30F + 0.35F * k);
        Fx.vignette(g, width, height, 0.55F, 0.0F, 0.0F, 0.55F + 0.45F * k);
        Fx.noise(g, width, height, 0.08F + 0.30F * k);
        Fx.tracking(g, width, height, k);

        double since = Mth.clamp((System.nanoTime() - secondAt) / 1.0e9, 0.0, 1.0);
        float punch = Fx.calm() ? 0.0F : (float) Math.pow(1.0 - since, 3.0);
        float scale = 6.0F + 3.0F * punch;
        int cx = width / 2;
        int top = height / 2 - (int) (4 * scale) - 10;
        Fx.glitchCentered(g, f, String.valueOf(s), cx, top, scale, Fx.BLOOD_BRIGHT, 0.4F + 0.6F * k);
        Fx.glitchCentered(g, f, Component.translatable("teamrewind.ui.world_closing").getString(), cx,
                top + (int) (8 * scale) + 14, 1.5F, Ui.TEXT, 0.5F + 0.5F * k);
    }

    // ================================================================== actions (avec leurs sons)

    private void doRestart() {
        UiSound.play(ModSounds.UI_PLAY, 0.8F, 1.15F);
        ReplayClient.restart();
    }

    private void doToggle() {
        UiSound.play(ReplayClient.isPlaying() ? ModSounds.UI_PAUSE : ModSounds.UI_PLAY, 0.9F, 1.0F);
        ReplayClient.togglePlay();
    }

    private void doSpeed(double s) {
        UiSound.play(ModSounds.UI_SPEED, 0.8F, 0.85F + (float) Math.min(0.5, s * 0.2));
        ReplayClient.setSpeed(s);
    }

    private void doCycleSpeed() {
        UiSound.play(ModSounds.UI_SPEED, 0.8F, UiSound.jitter(0.1F));
        ReplayClient.cycleSpeed();
    }

    private void doVote() {
        if (ClientState.phase == RewindPhase.DEAD && !ClientState.voted) {
            UiSound.play(ModSounds.UI_VOTE, 1.0F, 1.0F);
            ownVoteAt = System.nanoTime();
            ReplayClient.vote();
        } else if (ClientState.phase == RewindPhase.DEAD) {
            UiSound.play(ModSounds.UI_ERROR, 0.5F, 1.0F);
        }
    }

    private void openRecap() {
        UiSound.click();
        this.minecraft.setScreen(StatsScreen.recap(this));
    }

    // ================================================================== souris

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        if (cinemaActive()) {
            skipCinema(); // un clic suffit pour passer la cinematique
            return true;
        }
        if (button == 0) {
            if (DirectorPopup.click(mx, my)) return true;
            if (Ui.in(mx, my, recapX, recapY, recapW, 18)) {
                openRecap();
                return true;
            }
            if (ReplayClient.isReady()) {
                int fa = filterAt(mx, my);
                if (fa >= 0) {
                    setFilter(ReplayFilter.values()[fa]);
                    return true;
                }
                if (fa == -2) {
                    cycleFilter(1);
                    return true;
                }
                int hit = autopsyRowAt(mx, my);
                if (hit >= 0) {
                    jumpToHit(ReplayPlayer.hits().get(hit));
                    return true;
                }
                int mark = hitMarkerAt(mx, my);
                if (mark >= 0) {
                    jumpToHit(ReplayPlayer.hits().get(mark));
                    return true;
                }
                if (Ui.in(mx, my, trackX, trackY - 7, trackW, 20)) {
                    drag = Drag.TIMELINE;
                    UiSound.tick();
                    ReplayClient.beginScrub(posAt(mx));
                    return true;
                }
                if (Ui.in(mx, my, restartX, btnY, 24, 18)) {
                    doRestart();
                    return true;
                }
                if (Ui.in(mx, my, playX, btnY, 30, 18)) {
                    doToggle();
                    return true;
                }
                for (int i = 0; i < Ui.SPEEDS.length; i++) {
                    if (Ui.in(mx, my, pillsX + i * (PILL_W + 3), btnY, PILL_W, 18)) {
                        doSpeed(Ui.SPEEDS[i]);
                        return true;
                    }
                }
                int rows = visibleRows();
                for (int i = 0; i < rows; i++) {
                    if (Ui.in(mx, my, listX, 26 + i * (ROW_H + 2), LIST_W, ROW_H)) {
                        UiSound.tab();
                        ReplayPlayer.setTarget(ReplayPlayer.targets().get(i).uuid());
                        return true;
                    }
                }
            }
            if (Ui.in(mx, my, voteX, voteY, voteW, 16)) {
                doVote();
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
            UiSound.play(ModSounds.UI_SEEK, 0.8F, UiSound.jitter(0.05F));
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
        if (cinemaActive()) {
            skipCinema();
            return true;
        }

        if (Keys.STATS.matches(keyCode, scanCode)) {
            openRecap();
        } else if (Keys.VOTE.matches(keyCode, scanCode)) {
            doVote();
        } else if (Keys.REPLAY.matches(keyCode, scanCode)) {
            doRestart();
        } else if (Keys.SLOWMO.matches(keyCode, scanCode)) {
            doCycleSpeed();
        } else if (Keys.CAMERA.matches(keyCode, scanCode)) {
            UiSound.tab();
            ReplayPlayer.cycleTarget((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
        } else if (Keys.FILTER.matches(keyCode, scanCode)) {
            cycleFilter((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
        } else if (keyCode == GLFW.GLFW_KEY_SPACE) {
            doToggle();
        } else if (keyCode == GLFW.GLFW_KEY_LEFT) {
            UiSound.tick();
            ReplayClient.seekBy((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? -100 : -20);
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            UiSound.tick();
            ReplayClient.seekBy((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 100 : 20);
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }
}
