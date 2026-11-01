package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.TeamRewind;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModList;

/**
 * L'ecran d'accueil de Team Rewind : la salle d'observation du Directeur.
 *
 * <p>C'est une sous-classe de {@link TitleScreen} : les boutons de Minecraft (et ceux que d'autres mods y ajoutent)
 * existent toujours et gardent leur action ; on les cache et on les remplace par des lignes de menu au style du mod,
 * rangees a gauche sous le logo. A droite, le Directeur sort de l'ombre et ses yeux suivent la souris. De temps en temps
 * il parle (en bas), la lumiere vacille, le logo "rembobine", et plus rarement tout s'eteint une seconde.</p>
 *
 * <p>Tout est dessine avec les outils de {@link Fx} : aucune texture en plus. Accessibilite : {@code reduceFlashing}
 * supprime clignotements, glitchs et frayeurs.</p>
 */
public final class HorrorTitleScreen extends TitleScreen {
    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private static final String SERVER_KEY = "rewind_server";
    /** Bouton de Minecraft -> nom court du mod (textes {@code teamrewind.title.btn.*} et {@code teamrewind.title.hover.*}). */
    private static final Map<String, String> IDS = Map.of(
            "menu.singleplayer", "solo",
            "menu.multiplayer", "multi",
            "fml.menu.mods", "mods",
            "menu.options", "options",
            "menu.quit", "quit");

    private static final double CHAR_S = 0.032; // vitesse d'ecriture de la phrase du Directeur
    private static final double HOLD_S = 5.5; // elle reste affichee un moment une fois ecrite
    private static final double FADE_S = 0.6;
    private static final double SCARE_S = 0.85;
    private static final double REWIND_S = 0.6;
    private static final int MAX_LINES = 4;

    /** Pupilles : deux cases a gauche, un carre de 2 x 2 a droite (le blanc de l'oeil du portrait). */
    private static final int[][] PUPIL_LEFT = {{7, 13}, {8, 13}};
    private static final int[][] PUPIL_RIGHT = {{14, 13}, {15, 13}, {14, 14}, {15, 14}};

    // ---- memoire de la session de jeu (survit a l'ouverture de l'ecran suivant)
    private static final Set<String> SPOKEN = new HashSet<>();
    private static final Map<String, Integer> LAST_PICK = new HashMap<>();
    private static long greetedAt;

    private final long openedAt = System.nanoTime();
    private final Set<Button> adopted = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<MenuItem> items = new ArrayList<>();
    private int seenChildren = -1;

    // ---- temps
    private double t;
    private double dt;
    private double lastT;
    private int musicTick;

    // ---- geometrie, recalculee a chaque image
    private float k = 1.0F;
    private float ts = 1.0F;
    private int lx;
    private int yRec;
    private int yTeam;
    private int yBig;
    private int bigBottom;
    private int yTagline;
    private int yPack;
    private int menuTop;
    private int menuRight;
    private float sTeam;
    private float sBig;

    // ---- souris
    private int lastMx = Integer.MIN_VALUE;
    private int lastMy = Integer.MIN_VALUE;
    private double lastMoveT;
    private MenuItem hoverItem;
    private double hoverSince;

    // ---- le Directeur
    private String whisper;
    private double whisperStart;
    private double whisperEnd;
    private int voiced;
    private double lastBlip = -10.0;
    private double laughUntil;
    private List<String> wrapped = List.of();
    private int wrapW = -1;
    private double nextIdle = 20.0;
    private boolean greeted;

    // ---- evenements
    private double nextScare = 35.0 + Math.random() * 35.0;
    private double scareStart = -10.0;
    private double nextRewind = 9.0 + Math.random() * 8.0;
    private double rewindStart = -10.0;

    public HorrorTitleScreen() {
        super(false);
        greeted = System.currentTimeMillis() - greetedAt < 5L * 60L * 1000L; // pas de bienvenue a chaque retour au menu
    }

    // ==================================================================================
    //  Cycle de vie
    // ==================================================================================

    @Override
    protected void init() {
        super.init(); // les boutons de Minecraft (et des autres mods)
        items.clear();
        adopted.clear();
        seenChildren = -1;
        if (!serverAddress().isEmpty()) {
            MenuItem srv = new MenuItem(this, null, SERVER_KEY, "server", -1, true, this::joinServer);
            addRenderableWidget(srv);
            items.add(srv);
        }
        adopt();
        if (ambience()) UiSound.startAmbience();
    }

    @Override
    public void tick() {
        super.tick();
        // la nappe angoissante remplace la musique douce du menu : on la coupe a mesure qu'elle veut demarrer
        if (ambience() && ++musicTick % 20 == 0) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
        }
    }

    @Override
    public void removed() {
        super.removed();
        UiSound.stopAmbience();
        UiSound.resetHover();
    }

    /**
     * Prend en charge les boutons ajoutes par Minecraft ou par d'autres mods : ils sont caches, remplaces par une ligne
     * de menu qui declenche leur action. Rappelee quand de nouveaux composants apparaissent.
     */
    private void adopt() {
        List<GuiEventListener> copy = new ArrayList<>(children());
        for (GuiEventListener c : copy) {
            if (!(c instanceof Button) || c instanceof MenuItem) continue;
            Button b = (Button) c;
            if (!adopted.add(b)) continue;
            if (b instanceof ImageButton) continue; // langue, accessibilite : on les range seulement
            String key = keyOf(b);
            if (key == null && b.getMessage().getString().isBlank()) continue;
            if ("menu.online".equals(key) && hideRealms()) {
                b.visible = false;
                b.active = false;
                continue;
            }
            MenuItem it = new MenuItem(this, b, key, key == null ? null : IDS.get(key), b.getY() * 4096 + b.getX(), false, b::onPress);
            b.visible = false;
            addRenderableWidget(it);
            items.add(it);
        }
        items.sort(Comparator.comparingInt(i -> i.order));
        seenChildren = children().size();
    }

    private static String keyOf(Button b) {
        return b.getMessage().getContents() instanceof TranslatableContents tc ? tc.getKey() : null;
    }

    private void joinServer() {
        String addr = serverAddress();
        if (addr.isEmpty() || minecraft == null) return;
        String name = str(Config.TITLE_SERVER_NAME);
        ServerData data = new ServerData(name.isEmpty() ? addr : name, addr, false);
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(addr), data, false);
    }

    // ==================================================================================
    //  Rendu
    // ==================================================================================

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (children().size() != seenChildren) adopt();
        t = (System.nanoTime() - openedAt) / 1.0e9;
        dt = Math.max(0.0, Math.min(0.1, t - lastT));
        lastT = t;
        if (mx != lastMx || my != lastMy) {
            lastMx = mx;
            lastMy = my;
            lastMoveT = t;
        }
        arrange();
        updateEvents();
        updateDirector();

        g.fill(0, 0, width, height, Fx.VOID);
        drawDirector(g, mx, my);

        // l'ombre se referme sur les bords, le rouge respire
        Fx.vignette(g, width, height, 0.0F, 0.0F, 0.0F, 0.92F);
        Fx.vignette(g, width, height, 0.55F, 0.0F, 0.02F, 0.20F + 0.22F * Fx.pulse(4.2));
        int panel = (int) (width * 0.52F);
        for (int i = 0; i < 12; i++) { // un voile sombre a gauche, pour lire le menu
            g.fill(panel * i / 12, 0, panel * (i + 1) / 12, height, Ui.alpha(Fx.VOID, 0.78 * (1.0 - i / 12.0)));
        }
        Fx.noise(g, width, height, 0.05F);
        Fx.scanlines(g, width, height, 0.10F);
        Fx.tracking(g, width, height, 0.8F);

        // decor : sang, taches, glyphes
        Fx.splat(g, 2, (int) (width * 0.64F), (int) (height * 0.20F), (int) (90 * k), 20.0F, 0.10F);
        Fx.splat(g, 5, width - 30, height - 50, (int) (100 * k), -40.0F, 0.10F);
        Fx.drips(g, 0, 0, width, 11, Ui.alpha(Fx.BLOOD, 0.85), Math.max(14, height / 6));
        Fx.runes(g, font, (int) (width * 0.46F), 3, (int) (width * 0.54F) - 8, 5, Ui.alpha(Fx.BLOOD_DARK, 0.8), 5.0);

        drawHeader(g);
        drawLogo(g);

        // les lignes de menu et les autres composants
        List<GuiEventListener> copy = new ArrayList<>(children());
        for (GuiEventListener c : copy) {
            if (!(c instanceof Renderable)) continue;
            boolean icon = c instanceof ImageButton;
            if (icon) g.setColor(0.85F, 0.35F, 0.35F, 1.0F);
            ((Renderable) c).render(g, mx, my, pt);
            if (icon) g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        MenuItem hot = null;
        for (MenuItem it : items) {
            if (it.visible && it.active && it.isHoveredOrFocused()) {
                hot = it;
                break;
            }
        }
        UiSound.hover(hot);
        if (hot != hoverItem) {
            hoverItem = hot;
            hoverSince = t;
        }

        drawWhisper(g);
        drawFooter(g);

        // evenements plein ecran : la lumiere qui saute, puis la fin du fondu d'ouverture
        double sc = t - scareStart;
        if (sc >= 0.0 && sc < SCARE_S) {
            if (sc < 0.10) {
                g.fill(0, 0, width, height, 0xF2000000);
            } else {
                float f = (float) (1.0 - (sc - 0.10) / (SCARE_S - 0.10));
                Fx.tint(g, width, height, 0xB3121B, 0.22F * f);
                Fx.noise(g, width, height, 0.30F * f);
                Fx.vignette(g, width, height, 0.8F, 0.0F, 0.0F, 0.9F * f);
            }
        }
        double fade = Fx.calm() ? Math.min(1.0, t / 0.4) : Math.min(1.0, t / 1.4);
        if (fade < 1.0) g.fill(0, 0, width, height, Ui.alpha(0xFF000000, 1.0 - fade));
    }

    /** Positions du logo, du menu et des petits boutons (langue, accessibilite), selon la taille de la fenetre. */
    private void arrange() {
        k = Mth.clamp(Math.min(width / 320.0F, height / 190.0F), 0.85F, 2.4F);
        ts = Math.min(2.5F, Math.max(1.0F, Math.round(k * 2.4F) / 2.0F));
        lx = Math.max(10, (int) (width * 0.06F));
        sTeam = 1.6F * k;
        sBig = 3.6F * k;
        yRec = Math.max(6, (int) (height * 0.035F));
        yTeam = yRec + 14;
        yBig = yTeam + (int) (8 * sTeam) + 3;
        bigBottom = yBig + (int) (8 * sBig);
        yTagline = bigBottom + 5;
        yPack = yTagline + 11;
        int logoBottom = packLine().isEmpty() ? yPack : yPack + 10;
        menuTop = Math.max(logoBottom + 14, (int) (height * 0.46F));

        int n = Math.max(1, items.size());
        int ih = (int) (8 * ts) + 5;
        int pitch = Math.max(ih + 2, Math.min(26, (int) (height * 0.062F)));
        int avail = height - 20 - menuTop;
        if (n * pitch > avail) pitch = Math.max(ih + 1, avail / n);
        menuRight = lx;
        int row = 0;
        for (MenuItem it : items) {
            String label = labelOf(it);
            if (!it.getMessage().getString().equals(label)) it.setMessage(Component.literal(label));
            it.index = row;
            it.active = it.source == null || it.source.active;
            it.place(lx, menuTop + row * pitch, (int) (font.width(label) * ts) + 32, ih);
            menuRight = Math.max(menuRight, lx + it.getWidth());
            row++;
        }
        // les petits boutons ronds de Minecraft passent en bas a droite, au-dessus du copyright
        int slot = 0;
        for (GuiEventListener c : children()) {
            if (c instanceof ImageButton) {
                ImageButton ib = (ImageButton) c;
                ib.setX(width - 28 - slot * 24);
                ib.setY(height - 36);
                slot++;
            }
        }
    }

    private String labelOf(MenuItem it) {
        String s;
        if (SERVER_KEY.equals(it.key)) {
            String name = str(Config.TITLE_SERVER_NAME);
            s = Tr.get("teamrewind.title.btn.server", name.isEmpty() ? serverAddress() : name);
        } else if (it.id != null) {
            s = Tr.get("teamrewind.title.btn." + it.id);
        } else {
            s = it.source == null ? "" : it.source.getMessage().getString();
        }
        return s.toUpperCase(Locale.ROOT);
    }

    // ---- le Directeur dans l'ombre

    private void drawDirector(GuiGraphics g, int mx, int my) {
        boolean calm = Fx.calm();
        double sc = t - scareStart;
        boolean scaring = sc >= 0.0 && sc < SCARE_S;
        if (scaring && sc < 0.10) return; // lumiere coupee

        int bs = Math.max(3, (int) (height * 0.80F / DirectorArt.H));
        if (scaring) bs += 2; // il s'est rapproche pendant que c'etait noir
        int pw = DirectorArt.W * bs;
        int ph = DirectorArt.H * bs;
        int parallax = (int) ((width / 2.0F - mx) / width * 10.0F);
        int px = width - pw - Math.max(14, width / 16) + parallax;
        int py = height - ph - Math.max(2, height / 40);
        int cx = px + pw / 2;
        int cy = py + ph / 2;

        // halo derriere lui, qui vacille avec la lumiere
        float fl = Fx.flicker(3, 5.0);
        double glow = 0.035 + 0.025 * Fx.pulse(3.2);
        for (int i = 0; i < 5; i++) {
            int rw = (int) (pw * (0.95 - i * 0.14));
            int rh = (int) (ph * (0.62 - i * 0.09));
            Ui.round(g, cx - rw / 2, cy - rh / 2 - ph / 12, rw, rh, 8, Ui.alpha(Fx.BLOOD, glow * (i + 1) * fl));
        }

        // plus la souris s'approche de lui, plus on le voit
        float near = Mth.clamp((mx - width * 0.45F) / (width * 0.55F), 0.0F, 1.0F);
        double dim = scaring ? -0.12 : -0.64 + 0.22 * near;
        dim -= (1.0 - fl) * 0.9; // la lumiere qui vacille le plonge presque dans le noir un instant
        final double dimF = Math.max(-0.95, Math.min(0.0, dim));
        IntUnaryOperator pal = c -> Ui.shade(DirectorArt.color((char) c), dimF);

        IntUnaryOperator shear = null;
        boolean glitch = !calm && ((t % 6.3) < 0.12 || scaring);
        if (glitch) {
            int band = (int) (Fx.rnd((int) (t * 30.0) * 7 + 3) * 22.0F);
            int dir = Fx.rnd((int) (t * 30.0) * 11 + 1) > 0.5F ? 1 : -1;
            shear = row -> row >= band && row < band + 5 ? dir : 0;
            Fx.paint(g, DirectorArt.BASE, px - bs, py, bs, c -> Ui.alpha(Ui.shade(0xFFFF2A3A, -0.5), 0.7), shear, 1.0);
            Fx.paint(g, DirectorArt.BASE, px + bs, py, bs, c -> Ui.alpha(Ui.shade(0xFF2AD6FF, -0.6), 0.5), shear, 1.0);
        }
        Fx.paint(g, DirectorArt.BASE, px, py, bs, pal, shear, 1.0);

        // ses yeux suivent la souris ; quand elle ne bouge plus, ils se baladent
        int gx;
        int gy;
        if (t - lastMoveT > 5.0) {
            int bucket = (int) (t * 1.1);
            float r1 = Fx.rnd(bucket * 7 + 1);
            float r2 = Fx.rnd(bucket * 13 + 5);
            gx = r1 < 0.33F ? -1 : r1 > 0.66F ? 1 : 0;
            gy = r2 < 0.2F ? -1 : r2 > 0.8F ? 1 : 0;
        } else {
            double ddx = lastMx - (px + 12.0 * bs);
            double ddy = lastMy - (py + 13.0 * bs);
            gx = ddx < -width * 0.10 ? -1 : ddx > width * 0.10 ? 1 : 0;
            gy = ddy < -height * 0.15 ? -1 : ddy > height * 0.20 ? 1 : 0;
        }
        int eye = 0xFFFF3A3A;
        for (int[] c : PUPIL_LEFT) cell(g, px, py, bs, c[0] + gx, c[1] + gy, eye);
        for (int[] c : PUPIL_RIGHT) cell(g, px, py, bs, c[0] + gx, c[1] + gy, eye);
        if (scaring) { // les yeux s'ouvrent en grand : tout le blanc devient rouge
            for (int y = 11; y <= 15; y++) {
                for (int x = 5; x <= 18; x++) cell(g, px, py, bs, x, y, Ui.alpha(eye, 0.85));
            }
        }

        // la bouche : fermee au repos, elle bouge quand il parle, elle ricane quand il rit
        boolean laughing = t < laughUntil;
        boolean speaking = whisper != null && t - lastBlip < 0.12 && t < whisperStart + whisper.length() * CHAR_S + 0.1;
        int mouth = 0;
        if (laughing) mouth = 2 - (int) ((t * 11.0) % 2.0);
        else if (speaking) mouth = 1 + ((int) (t * 9.0) & 1);
        else if (scaring) mouth = 2;
        Fx.paint(g, DirectorArt.MOUTH[mouth], px, py, bs, pal, shear, 1.0);

        // il sort de l'obscurite : le bas se fond dans le noir
        g.fillGradient(px - 8, py + ph * 6 / 10, px + pw + 8, py + ph + 2, 0x00050407, 0xFF050407);
    }

    /** Une case de pupille, seulement si elle tombe sur le blanc de l'oeil (le reste du visage ne bouge pas). */
    private static void cell(GuiGraphics g, int px, int py, int bs, int x, int y, int color) {
        if (x < 0 || y < 0 || y >= DirectorArt.H || x >= DirectorArt.W) return;
        if (DirectorArt.BASE[y].charAt(x) != 'W') return;
        int x0 = px + x * bs;
        int y0 = py + y * bs;
        g.fill(x0 - bs / 2, y0 - bs / 2, x0 + bs + bs / 2, y0 + bs + bs / 2, Ui.alpha(Fx.BLOOD_BRIGHT, 0.10)); // lueur
        g.fill(x0, y0, x0 + bs, y0 + bs, color);
    }

    // ---- en-tete, logo, pied de page

    private void drawHeader(GuiGraphics g) {
        double rt = t - rewindStart;
        boolean rewinding = rt >= 0.0 && rt < REWIND_S && !Fx.calm();
        int c = Ui.alpha(Fx.BONE_DIM, 0.85);
        if (rewinding) {
            rewindGlyph(g, lx + 2, yRec, 7, Fx.BLOOD_BRIGHT);
            LocalTime back = LocalTime.now().minusSeconds((long) (rt * 7200.0));
            Ui.text(g, font, "REW  " + clock(back), lx + 20, yRec, 1.0F, c);
        } else {
            boolean on = Fx.calm() || (int) (t * 1.6) % 2 == 0;
            if (on) g.fill(lx + 2, yRec + 1, lx + 7, yRec + 6, Fx.BLOOD_BRIGHT);
            Ui.text(g, font, "REC  " + clock(LocalTime.now()), lx + 12, yRec, 1.0F, c);
        }
    }

    private static String clock(LocalTime time) {
        return String.format("%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond());
    }

    private void drawLogo(GuiGraphics g) {
        double a = Ui.ease((t - 0.2) / 0.6);
        if (a <= 0.01) return;
        String team = "T E A M";
        Ui.text(g, font, team, lx + 2, yTeam, sTeam, Ui.alpha(Fx.BONE_DIM, a));
        int ruleX = lx + 2 + (int) (font.width(team) * sTeam) + 8;
        g.fill(ruleX, yTeam + (int) (4 * sTeam), Math.max(ruleX, menuRight + 10), yTeam + (int) (4 * sTeam) + 1, Ui.alpha(Fx.BLOOD_DARK, a));

        double rt = t - rewindStart;
        float intensity = rt >= 0.0 && rt < REWIND_S ? 1.0F : 0.22F;
        String big = "REWIND";
        Ui.text(g, font, big, lx + 2 + (int) sBig / 2, yBig + (int) sBig / 2, sBig, Ui.alpha(Fx.BLOOD_DARK, a));
        Fx.glitch(g, font, big, lx, yBig, sBig, Ui.alpha(Fx.BLOOD_BRIGHT, a), intensity);
        int bigW = (int) (font.width(big) * sBig);
        rewindGlyph(g, lx + bigW + 10, yBig + (int) (8 * sBig) / 2 - (int) (2 * k) - 3, (int) (6 * k) | 1, Ui.alpha(Fx.BONE_DIM, a * 0.8));
        Fx.drips(g, lx, bigBottom - 2, bigW, 7, Ui.alpha(Fx.BLOOD, 0.9 * a), (int) (14 * k));

        Ui.text(g, font, tagline(), lx + 2, yTagline, Math.max(1.0F, k * 0.9F), Ui.alpha(Fx.BONE_DIM, a * 0.9));
        String pack = packLine();
        if (!pack.isEmpty()) Ui.text(g, font, "- " + pack + " -", lx + 2, yPack, 1.0F, Ui.alpha(Fx.BLOOD, a * 0.9));
    }

    private void drawFooter(GuiGraphics g) {
        String mc = SharedConstants.getCurrentVersion().getName();
        String ver = ModList.get().getModContainerById(TeamRewind.MOD_ID).map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        String foot = Tr.get("teamrewind.title.footer", mc, Integer.toString(ModList.get().size()), ver);
        g.drawString(font, foot, 8, height - 10, Ui.alpha(Fx.BONE_DIM, 0.55), false);
        g.drawString(font, COPYRIGHT, width - font.width(COPYRIGHT) - 2, height - 10, Ui.alpha(Fx.BONE_DIM, 0.45), false);
    }

    private String tagline() {
        String s = str(Config.TITLE_TAGLINE);
        return s.isEmpty() ? Tr.get("teamrewind.title.tagline") : s;
    }

    private static String packLine() {
        return (str(Config.TITLE_PACK_NAME) + " " + str(Config.TITLE_PACK_VERSION)).trim();
    }

    /** Deux triangles pointant a gauche : le symbole du rembobinage. */
    private static void rewindGlyph(GuiGraphics g, int x, int y, int h, int color) {
        int w = h / 2 + 1;
        int mid = Math.max(1, h / 2);
        for (int n = 0; n < 2; n++) {
            int ox = x + n * (w + 1);
            for (int r = 0; r < h; r++) {
                int start = Math.abs(r - mid) * w / mid;
                if (start < w) g.fill(ox + start, y + r, ox + w, y + r + 1, color);
            }
        }
    }

    /** Un triangle qui pointe a droite : le curseur du menu. */
    private static void playGlyph(GuiGraphics g, int x, int y, int h, int color) {
        int w = h / 2 + 1;
        int mid = Math.max(1, h / 2);
        for (int r = 0; r < h; r++) {
            int len = w - Math.abs(r - mid) * w / mid;
            if (len > 0) g.fill(x, y + r, x + len, y + r + 1, color);
        }
    }

    // ---- une ligne du menu

    private void drawItem(GuiGraphics g, MenuItem it) {
        double appear = Ui.ease((t - 0.45 - it.index * 0.11) / 0.45);
        if (appear <= 0.01) return;
        boolean hot = it.active && it.isHoveredOrFocused();
        it.hover += ((hot ? 1.0F : 0.0F) - it.hover) * (float) Math.min(1.0, dt * 14.0);
        float hv = it.hover;
        String label = it.getMessage().getString();
        int x = it.getX();
        int y = it.getY();
        int w = it.getWidth();
        int ih = it.getHeight();
        int th = (int) (8 * ts);
        int ty = y + (ih - th) / 2 + 1;
        int tx = x + 14 + (int) (hv * 3.0F);

        int base = it.primary ? Fx.BLOOD_BRIGHT : Fx.BONE_DIM;
        int top = it.primary ? 0xFFFF7A7A : Fx.BONE;
        int col = it.active ? mix(base, top, hv) : 0xFF4A4448;
        if (hv > 0.02F) g.fill(x, y, x + (int) (w * Ui.ease(hv)), y + ih, Ui.alpha(Fx.BLOOD, 0.16 * hv * appear));
        if (it.active && (it.primary || hv > 0.02F)) {
            int h7 = (int) (ts * 4.0F) | 1;
            playGlyph(g, x + 3, y + (ih - h7) / 2, h7, Ui.alpha(Fx.BLOOD_BRIGHT, Math.max(it.primary ? 0.7F : 0.0F, hv) * appear));
        }
        int c = Ui.alpha(col, appear);
        if (hot && !Fx.calm()) Fx.glitch(g, font, label, tx, ty, ts, c, 0.35F * hv);
        else Ui.text(g, font, label, tx, ty, ts, c);
        int lw = (int) (font.width(label) * ts);
        if (hv > 0.02F) {
            int len = (int) (lw * Ui.ease(hv));
            g.fill(tx, y + ih - 1, tx + len, y + ih, Ui.alpha(Fx.BLOOD, appear));
            if (hv > 0.9F) g.fill(tx + len - 1, y + ih, tx + len, y + ih + 2 + (int) (Fx.pulse(1.3) * 3.0F), Ui.alpha(Fx.BLOOD, appear));
        }
    }

    private static int mix(int a, int b, float f) {
        f = Math.max(0.0F, Math.min(1.0F, f));
        int r = (int) (((a >> 16) & 0xFF) * (1.0F - f) + ((b >> 16) & 0xFF) * f);
        int gr = (int) (((a >> 8) & 0xFF) * (1.0F - f) + ((b >> 8) & 0xFF) * f);
        int bl = (int) ((a & 0xFF) * (1.0F - f) + (b & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }

    // ==================================================================================
    //  Le Directeur parle
    // ==================================================================================

    private void updateEvents() {
        if (Fx.calm()) return;
        if (t >= nextRewind) { // le logo rembobine
            rewindStart = t;
            nextRewind = t + 11.0 + Math.random() * 14.0;
            UiSound.play(ModSounds.UI_GLITCH, 0.45F, 1.0F);
        }
        if (jumpscares() && t >= nextScare) { // la lumiere saute, il est plus pres
            scareStart = t;
            nextScare = t + 50.0 + Math.random() * 60.0;
            UiSound.play(ModSounds.UI_STATIC, 0.7F, 1.0F);
            UiSound.voice(ModSounds.DIRECTOR_APPEAR, 0.7F, 1.0F);
        }
    }

    private void updateDirector() {
        if (!directorLines()) return;
        if (whisper != null && t > whisperEnd) {
            whisper = null;
            wrapped = List.of();
        }
        boolean canSpeak = whisper == null || t > whisperStart + whisper.length() * CHAR_S + 0.8;
        if (!greeted && t > 1.8 && whisper == null) {
            greeted = true;
            greetedAt = System.currentTimeMillis();
            greet();
            return;
        }
        // il commente le bouton sur lequel on s'attarde (une fois par session)
        if (canSpeak && hoverItem != null && hoverItem.id != null && t - hoverSince > 1.1) {
            String key = "teamrewind.title.hover." + hoverItem.id;
            if (Tr.has(key) && SPOKEN.add(key)) {
                say(Tr.get(key));
                if ("quit".equals(hoverItem.id)) {
                    laughUntil = t + 1.4;
                    UiSound.voice(ModSounds.DIRECTOR_LAUGH, 0.7F, 1.0F);
                }
                return;
            }
        }
        if (whisper == null && t >= nextIdle && t > 4.0) {
            String text = pick("teamrewind.title.idle");
            if (text != null) say(text);
            else nextIdle = t + 60.0;
        }
    }

    private void greet() {
        String name = Minecraft.getInstance().getUser().getName();
        LocalTime now = LocalTime.now();
        String text = null;
        if (now.getHour() < 6) { // en pleine nuit, il s'en etonne
            text = pick("teamrewind.title.night", name, String.format("%02d:%02d", now.getHour(), now.getMinute()));
        }
        if (text == null) text = pick("teamrewind.title.greet", name);
        if (text != null) say(text);
    }

    private void say(String text) {
        whisper = text;
        whisperStart = t;
        whisperEnd = t + text.length() * CHAR_S + HOLD_S;
        voiced = 0;
        wrapW = -1;
        nextIdle = whisperEnd + 22.0 + Math.random() * 25.0;
    }

    /** Une phrase au hasard parmi base.0, base.1... (jamais deux fois la meme de suite). */
    private static String pick(String base, Object... args) {
        int n = 0;
        while (n < 32 && Tr.has(base + "." + n)) n++;
        if (n == 0) return null;
        int i = (int) (Math.random() * n);
        Integer last = LAST_PICK.get(base);
        if (n > 1 && last != null && last == i) i = (i + 1) % n;
        LAST_PICK.put(base, i);
        return Tr.get(base + "." + i, args);
    }

    private void drawWhisper(GuiGraphics g) {
        if (whisper == null) return;
        int bx1 = width - 12;
        int bx0 = Math.max(menuRight + 16, (int) (width * 0.40F));
        int tw = bx1 - bx0 - 18;
        if (tw < 90) return; // fenetre trop etroite : on ne dessine rien
        if (wrapW != tw) {
            List<String> out = new ArrayList<>();
            for (FormattedText part : font.getSplitter().splitLines(whisper, tw, Style.EMPTY)) out.add(part.getString());
            wrapped = out;
            wrapW = tw;
        }
        int n = Math.min(MAX_LINES, wrapped.size());
        int bh = 13 + n * 10 + 4;
        int by1 = height - 40;
        int by0 = by1 - bh;
        double age = t - whisperStart;
        double fade = t > whisperEnd - FADE_S ? Math.max(0.0, (whisperEnd - t) / FADE_S) : 1.0;
        double a = Math.min(1.0, fade * Ui.ease(age / 0.18));
        if (a <= 0.02) return;

        Ui.round(g, bx0, by0, bx1 - bx0, bh, 4, Ui.alpha(0xB00B0508, a));
        g.fill(bx0 + 1, by0 + 4, bx0 + 3, by1 - 4, Ui.alpha(Fx.BLOOD, a * 0.9));
        int tx = bx0 + 9;
        if (Fx.calm() || (int) (t * 1.6) % 2 == 0) g.fill(tx, by0 + 5, tx + 3, by0 + 8, Ui.alpha(Fx.BLOOD_BRIGHT, a));
        g.drawString(font, Tr.t("teamrewind.director.name").withStyle(net.minecraft.ChatFormatting.BOLD), tx + 7, by0 + 3,
                Ui.alpha(Fx.BLOOD_BRIGHT, a), false);

        int reveal = (int) Math.max(0.0, age / CHAR_S);
        // un borborygme toutes les deux lettres, comme dans la fenetre du jeu
        boolean play = false;
        while (voiced < reveal && voiced < whisper.length()) {
            char ch = whisper.charAt(voiced++);
            if (ch != ' ' && Character.isLetterOrDigit(ch) && (voiced & 1) == 0) play = true;
        }
        if (play) {
            lastBlip = t;
            UiSound.voice(ModSounds.DIRECTOR_BLIP, 0.35F, 0.9F + (float) Math.random() * 0.25F);
        }
        int shown = 0;
        int ty = by0 + 15;
        for (int i = 0; i < n; i++) {
            String s = wrapped.get(i);
            int cnt = Math.min(s.length(), reveal - shown);
            if (cnt <= 0) break;
            g.drawString(font, s.substring(0, cnt), tx, ty + i * 10, Ui.alpha(0xFFCFC8BA, a), false);
            shown += s.length();
        }
    }

    // ==================================================================================
    //  Options (avec une valeur par defaut si la config n'est pas encore chargee)
    // ==================================================================================

    private static boolean on(ForgeConfigSpec.BooleanValue v, boolean def) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return def;
        }
    }

    private static String str(ForgeConfigSpec.ConfigValue<String> v) {
        try {
            String s = v.get();
            return s == null ? "" : s.trim();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static boolean hideRealms() {
        return on(Config.TITLE_HIDE_REALMS, true);
    }

    private static boolean directorLines() {
        return on(Config.TITLE_DIRECTOR_LINES, true);
    }

    private static boolean jumpscares() {
        return on(Config.JUMPSCARES, true) && !Fx.calm();
    }

    /** La nappe angoissante remplace la musique du menu (sauf si son volume est a 0 : alors on ne touche a rien). */
    private static boolean ambience() {
        try {
            return Config.TITLE_AMBIENCE.get() && Config.AMBIENCE_VOLUME.get() > 0.001;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String serverAddress() {
        return str(Config.TITLE_SERVER_ADDRESS);
    }

    // ==================================================================================
    //  Une ligne de menu
    // ==================================================================================

    /** Remplace un bouton de Minecraft : meme action, autre habit (et nos propres sons de clic). */
    private static final class MenuItem extends Button {
        private final HorrorTitleScreen owner;
        final String key;
        final String id;
        final int order;
        final boolean primary;
        final Button source;
        float hover;
        int index;

        MenuItem(HorrorTitleScreen owner, Button source, String key, String id, int order, boolean primary, Runnable action) {
            super(0, 0, 100, 12, Component.empty(), b -> action.run(), DEFAULT_NARRATION);
            this.owner = owner;
            this.source = source;
            this.key = key;
            this.id = id;
            this.order = order;
            this.primary = primary;
        }

        void place(int x, int y, int w, int h) {
            setX(x);
            setY(y);
            this.width = w;
            this.height = h;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            owner.drawItem(g, this);
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            UiSound.click();
        }
    }
}
