package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.net.Packets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/**
 * La fenetre du Directeur : un vieux moniteur de surveillance dans lequel un docteur fou (pixel-art) vous parle.
 *
 * - le moniteur s'allume comme un tube cathodique (une ligne blanche qui s'ouvre) puis s'eteint de la meme facon ;
 * - le texte s'ecrit lettre par lettre, chaque lettre est un borborygme, la bouche et les yeux suivent ;
 * - l'humeur change son allure : froid, moqueur, furieux, ravi de votre malheur ;
 * - un clic sur la fenetre (dans les ecrans de replay / statistiques) accelere ou passe a la phrase suivante ;
 * - chaque phrase est aussi copiee dans le chat, pour pouvoir la relire.
 *
 * Le serveur n'envoie que des cles de traduction : tout est dans la langue du joueur ({@code teamrewind.director.*}).
 */
final class DirectorPopup {
    private DirectorPopup() {}

    private static final int COLD = Packets.DirectorMsg.MOOD_COLD;
    private static final int MOCK = Packets.DirectorMsg.MOOD_MOCK;
    private static final int RAGE = Packets.DirectorMsg.MOOD_RAGE;
    private static final int GLEE = Packets.DirectorMsg.MOOD_GLEE;

    private static final long APPEAR_NS = 450_000_000L;
    private static final long LEAVE_NS = 380_000_000L;
    private static final long GAP_NS = 500_000_000L;
    private static final long LAUGH_NS = 1_000_000_000L;
    private static final long MOUTH_NS = 150_000_000L;
    private static final int MAX_QUEUE = 3;
    private static final int MAX_LINES = 8;

    private static final IntUnaryOperator PAL = c -> DirectorArt.color((char) c);
    private static final IntUnaryOperator GHOST_RED = c -> 0x59FF2A3A;
    private static final IntUnaryOperator GHOST_CYAN = c -> 0x402AD6FF;

    /** Une phrase : le texte deja traduit, et l'humeur avec laquelle elle est dite. */
    private static final class Beat {
        final String text;
        final int mood;
        List<String> lines = List.of();
        int wrapWidth = -1;

        Beat(String text, int mood) {
            this.text = text;
            this.mood = mood;
        }

        double cps() {
            return switch (mood) {
                case RAGE -> 46.0;
                case GLEE -> 34.0;
                case MOCK -> 31.0;
                default -> 25.0;
            };
        }

        long typeNs() {
            return (long) (text.length() / cps() * 1.0e9);
        }

        long holdNs() {
            return Math.max(2_400_000_000L, text.length() * 58_000_000L);
        }

        long totalNs() {
            return typeNs() + holdNs();
        }
    }

    private static final class Speech {
        final int chapter;
        final List<Beat> beats;

        Speech(int chapter, List<Beat> beats) {
            this.chapter = chapter;
            this.beats = beats;
        }
    }

    private static final ArrayDeque<Speech> QUEUE = new ArrayDeque<>();
    /** Derniere variante utilisee pour chaque phrase : on evite de dire deux fois la meme de suite. */
    private static final Map<String, Integer> LAST_VARIANT = new HashMap<>();

    private static Speech cur;
    private static int beat;
    private static long speechAt;
    private static long beatAt;
    private static long leaveAt;
    private static boolean announced;
    private static int voiced;
    private static int blips;
    private static long lastBlipAt;
    private static long laughUntil;

    /** Dernier rectangle dessine (pour les clics). */
    private static int boxX;
    private static int boxY;
    private static int boxW;
    private static int boxH;

    // ------------------------------------------------------------------ entree

    static void push(Packets.DirectorMsg msg) {
        List<Beat> beats = new ArrayList<>();
        for (Packets.DirectorMsg.Line line : msg.lines()) {
            Beat b = resolve(line);
            if (!b.text.isBlank()) beats.add(b);
        }
        if (beats.isEmpty()) return;
        if (!Config.DIRECTOR_POPUP.get()) { // pas de fenetre : le chat seul
            for (Beat b : beats) chat(b);
            return;
        }
        while (QUEUE.size() >= MAX_QUEUE) QUEUE.pollFirst();
        QUEUE.addLast(new Speech(msg.chapter(), beats));
    }

    /** Fait taire le Directeur : file videe, la phrase en cours se termine par l'extinction du moniteur. */
    static void clear() {
        QUEUE.clear();
        if (cur != null && leaveAt == 0L) leaveAt = System.nanoTime();
    }

    /** Un clic sur la fenetre : termine l'ecriture de la phrase, puis passe a la suivante. */
    static boolean click(double mx, double my) {
        if (cur == null || leaveAt != 0L || !Ui.in(mx, my, boxX, boxY, boxW, boxH)) return false;
        long now = System.nanoTime();
        Beat b = cur.beats.get(Math.min(beat, cur.beats.size() - 1));
        if (now - beatAt < b.typeNs()) beatAt = now - b.typeNs();
        else beatAt = now - b.totalNs();
        UiSound.tick();
        return true;
    }

    /**
     * Choisit une variante "cle.N" qui existe dans la langue du joueur et remplace les arguments.
     * Le texte peut commencer par une etiquette d'humeur : [c] froid, [m] moqueur, [r] furieux, [g] ravi.
     */
    private static Beat resolve(Packets.DirectorMsg.Line line) {
        String base = line.key();
        int n = 0;
        while (n < 64 && I18n.exists(base + "." + n)) n++;
        String key = base;
        if (n > 0) {
            int idx = Math.floorMod(line.variant(), n);
            Integer last = LAST_VARIANT.get(base);
            if (n > 1 && last != null && last == idx) idx = (idx + 1) % n;
            LAST_VARIANT.put(base, idx);
            key = base + "." + idx;
        }
        Object[] args = new Object[line.args().size()];
        for (int i = 0; i < args.length; i++) {
            String a = line.args().get(i);
            if (a.startsWith("@key:")) args[i] = Component.keybind(a.substring(5)).getString();
            else if (a.startsWith("@lang:")) args[i] = I18n.get(a.substring(6));
            else args[i] = a;
        }
        String text = I18n.get(key, args);
        int mood = Math.max(0, Math.min(3, line.mood()));
        if (text.length() >= 3 && text.charAt(0) == '[' && text.charAt(2) == ']') {
            switch (Character.toLowerCase(text.charAt(1))) {
                case 'c' -> mood = COLD;
                case 'm' -> mood = MOCK;
                case 'r' -> mood = RAGE;
                case 'g' -> mood = GLEE;
                default -> { }
            }
            text = text.substring(3);
        }
        return new Beat(text.strip(), mood);
    }

    private static void chat(Beat b) {
        if (!Config.DIRECTOR_CHAT.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        Component line = Component.empty()
                .append(Component.translatable("teamrewind.director.name").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Component.literal(" » ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(b.text).withStyle(s -> s.withItalic(true).withColor(0xC9B8B8)));
        mc.gui.getChat().addMessage(line);
    }

    // ------------------------------------------------------------------ deroulement

    /** Fait avancer la scene. @return true s'il y a quelque chose a dessiner. */
    private static boolean update(long now) {
        if (cur == null) {
            if (QUEUE.isEmpty() || Jumpscare.active()) return false;
            cur = QUEUE.pollFirst();
            beat = 0;
            leaveAt = 0L;
            speechAt = now;
            beatAt = now + APPEAR_NS;
            announced = false;
            voiced = 0;
            UiSound.voice(ModSounds.DIRECTOR_APPEAR, 0.9F, 1.0F);
        }
        if (leaveAt != 0L) {
            if (now - leaveAt >= LEAVE_NS) {
                cur = null;
                leaveAt = 0L;
                return false;
            }
            return true;
        }
        Beat b = cur.beats.get(beat);
        if (!announced && now >= beatAt) {
            announced = true;
            chat(b);
            boolean last = beat == cur.beats.size() - 1;
            if (b.mood == GLEE || (b.mood == MOCK && last)) {
                UiSound.voice(ModSounds.DIRECTOR_LAUGH, 0.85F, b.mood == GLEE ? 1.08F : 0.95F);
                laughUntil = now + LAUGH_NS;
            }
            if (b.mood == RAGE) HorrorFx.bump(0.4F);
        }
        if (now >= beatAt + b.totalNs()) {
            beat++;
            voiced = 0;
            announced = false;
            if (beat >= cur.beats.size()) {
                leaveAt = now;
                UiSound.voice(ModSounds.DIRECTOR_LEAVE, 0.8F, 1.0F);
            } else {
                beatAt = now + GAP_NS;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ rendu

    /**
     * Dessine la fenetre dans la zone donnee.
     *
     * @param right true : collee a droite de la zone et centree en hauteur (en jeu) ;
     *              false : collee a gauche et en bas de la zone (ecrans de replay)
     */
    static void render(GuiGraphics g, Font f, int w, int h, int l, int t, int r, int b, boolean right) {
        long now = System.nanoTime();
        if (!update(now) || cur == null) return;
        Speech sp = cur;
        Beat bt = sp.beats.get(Math.min(beat, sp.beats.size() - 1));

        int areaW = r - l;
        int bs = areaW >= 340 ? 3 : 2;
        int monW = DirectorArt.W * bs + 6;
        int monH = DirectorArt.H * bs + 6;
        int pw = Math.min(areaW, bs == 3 ? 336 : 262);
        int textX = 6 + monW + 8;
        int textW = pw - textX - 8;
        if (textW < 70) return; // trop etroit : il parle quand meme (chat), mais on ne dessine rien

        int maxLines = 4;
        for (Beat x : sp.beats) {
            wrap(x, f, textW);
            maxLines = Math.max(maxLines, Math.min(MAX_LINES, x.lines.size()));
        }
        int ph = Math.max(monH + 26, 14 + maxLines * 10 + 22);
        int x0 = right ? r - pw : l;
        int y0 = right ? t + Math.max(0, (b - t - ph) / 2) : Math.max(t, b - ph);
        boxX = x0;
        boxY = y0;
        boxW = pw;
        boxH = ph;

        // ---- allumage / extinction : une ligne blanche qui s'ouvre
        double open = leaveAt != 0L ? 1.0 - Ui.ease((now - leaveAt) / (double) LEAVE_NS)
                : Ui.ease((now - speechAt) / (double) APPEAR_NS);
        double o1 = Math.min(1.0, open / 0.35);
        double o2 = Math.max(0.0, (open - 0.35) / 0.65);
        int vw = Math.max(8, (int) (pw * o1));
        int vh = Math.max(2, (int) (ph * o2));
        int cx = x0 + pw / 2;
        int cy = y0 + ph / 2;
        g.enableScissor(cx - vw / 2, cy - vh / 2, cx + (vw + 1) / 2, cy + (vh + 1) / 2);

        boolean typing = now >= beatAt && now - beatAt < bt.typeNs();
        boolean calm = Fx.calm();
        int frame = (int) (Fx.now() * 30.0);
        if (bt.mood == RAGE && typing && !calm) { // il tremble de rage
            x0 += (int) ((Fx.rnd(frame * 3 + 1) - 0.5F) * 3.0F);
            y0 += (int) ((Fx.rnd(frame * 5 + 2) - 0.5F) * 3.0F);
        }
        drawBody(g, f, sp, bt, x0, y0, pw, ph, bs, monW, monH, textX, textW, now, frame);

        if (!calm && o2 < 0.4) { // la ligne blanche du tube cathodique
            g.fill(cx - vw / 2, cy - 1, cx + (vw + 1) / 2, cy + 1, Ui.alpha(0xFFEAF2FF, 0.9 * (1.0 - o2)));
        }
        g.disableScissor();
    }

    private static void wrap(Beat b, Font f, int textW) {
        if (b.wrapWidth == textW) return;
        List<String> out = new ArrayList<>();
        for (FormattedText part : f.getSplitter().splitLines(b.text, textW, Style.EMPTY)) out.add(part.getString());
        b.lines = out;
        b.wrapWidth = textW;
    }

    private static void drawBody(GuiGraphics g, Font f, Speech sp, Beat bt, int x0, int y0, int pw, int ph, int bs,
                                 int monW, int monH, int textX, int textW, long now, int frame) {
        boolean calm = Fx.calm();
        boolean rage = bt.mood == RAGE;

        // ---- cadre et bandeau
        Fx.frame(g, x0, y0, pw, ph, 3 + Math.max(0, sp.chapter));
        if (rage && !calm) {
            Fx.border(g, x0, y0, x0 + pw, y0 + ph, 1, Ui.alpha(Fx.BLOOD_BRIGHT, 0.35 + 0.5 * Fx.pulse(0.45)));
        }
        g.fill(x0 + 5, y0 + 4, x0 + pw - 5, y0 + 15, 0xFF14090C);
        boolean rec = calm || (now / 600_000_000L) % 2 == 0;
        if (rec) g.fill(x0 + 8, y0 + 7, x0 + 12, y0 + 11, Fx.BLOOD_BRIGHT);
        Component name = Component.translatable("teamrewind.director.name").withStyle(ChatFormatting.BOLD);
        g.drawString(f, name, x0 + 16, y0 + 5, Fx.BLOOD_BRIGHT, false);
        Component tag = sp.chapter >= 0
                ? Component.translatable("teamrewind.director.chapter." + sp.chapter)
                : Component.translatable("teamrewind.director.tag");
        int tagMax = pw - 16 - f.width(name) - 22;
        String tagText = f.plainSubstrByWidth(tag.getString(), Math.max(0, tagMax));
        g.drawString(f, tagText, x0 + pw - 9 - f.width(tagText), y0 + 5, Ui.MUTED, false);
        // le sang du cadre recoule par-dessus le bandeau (memes gouttes que Fx.frame, redessinees au premier plan)
        Fx.drips(g, x0 + 12, y0 + 1, pw - 24, 3 + Math.max(0, sp.chapter), Ui.alpha(Fx.BLOOD, 0.9), 11);

        // ---- moniteur
        int mx = x0 + 6;
        int my = y0 + 18;
        g.fill(mx, my, mx + monW, my + monH, 0xFF050407);
        g.fillGradient(mx + 1, my + 1, mx + monW - 1, my + monH - 1, 0xFF2A0A10, 0xFF050407);

        boolean laughing = now < laughUntil;
        boolean speaking = now - lastBlipAt < MOUTH_NS && leaveAt == 0L;
        int bobX = 0;
        int bobY = 0;
        if (!calm) {
            if (laughing) {
                bobY = (now / 70_000_000L) % 2 == 0 ? 1 : -1;
                bobX = (now / 110_000_000L) % 2 == 0 ? 1 : 0;
            } else if (speaking) {
                bobY = (int) Math.round(Math.sin(Fx.now() * 14.0) * 0.6);
            }
        }
        int px = mx + 3 + bobX;
        int py = my + 3 + bobY;

        // dechirure du signal de temps en temps (et en continu quand il hurle)
        IntUnaryOperator shear = null;
        boolean glitch = !calm && ((Fx.now() % 4.7) < 0.14 || (rage && typing(bt, now) && Fx.rnd(frame) > 0.8F));
        if (glitch) {
            int band = (int) (Fx.rnd(frame * 7 + 3) * 22.0F);
            int dir = Fx.rnd(frame * 11 + 1) > 0.5F ? 1 : -1;
            shear = row -> row >= band && row < band + 5 ? dir * (1 + (row & 1)) : 0;
            Fx.paint(g, DirectorArt.BASE, px - 1, py, bs, GHOST_RED, shear, 1.0);
            Fx.paint(g, DirectorArt.BASE, px + 1, py, bs, GHOST_CYAN, shear, 1.0);
        }
        Fx.paint(g, DirectorArt.BASE, px, py, bs, PAL, shear, 1.0);

        // yeux : ils partent dans tous les sens
        int bucket = (int) (Fx.now() * (rage ? 3.0 : 1.2));
        float r1 = Fx.rnd(bucket * 7 + 1);
        float r2 = Fx.rnd(bucket * 13 + 5);
        int gx = r1 < 0.33F ? -1 : r1 > 0.66F ? 1 : 0;
        int gy = r2 < 0.15F ? -1 : r2 > 0.85F ? 1 : 0;
        int pupil = 0xFFFF3A3A;
        for (int[] c : PUPIL_LEFT) cell(g, px, py, bs, c[0] + gx, c[1] + gy, pupil);
        for (int[] c : PUPIL_RIGHT) cell(g, px, py, bs, c[0] + gx, c[1] + gy, pupil);

        // bouche : ferme au repos, s'ouvre a chaque borborygme, ricane quand il rit
        int mouth = 0;
        if (laughing) mouth = 2 - (int) ((now / 90_000_000L) % 2);
        else if (speaking) mouth = rage ? (blips % 3 == 0 ? 1 : 2) : 1 + (blips & 1);
        Fx.paint(g, DirectorArt.MOUTH[mouth], px, py + 0, bs, PAL, shear, 1.0);

        if (rage) g.fill(mx + 1, my + 1, mx + monW - 1, my + monH - 1, Ui.alpha(0xFFFF0000, 0.10 + 0.10 * Fx.pulse(0.5)));
        for (int yy = my + 1; yy < my + monH - 1; yy += 2) { // lignes de balayage
            g.fill(mx + 1, yy, mx + monW - 1, yy + 1, 0x30000000);
        }
        if (glitch || (!calm && Fx.rnd(frame * 3 + 9) > 0.93F)) { // neige
            for (int i = 0; i < 12; i++) {
                int sx = mx + 1 + (int) (Fx.rnd(frame * 17 + i) * (monW - 3));
                int sy = my + 1 + (int) (Fx.rnd(frame * 29 + i * 3) * (monH - 3));
                g.fill(sx, sy, sx + 2, sy + 1, 0x80C8C8C8);
            }
        }
        Fx.border(g, mx, my, mx + monW, my + monH, 1, 0xFF3A3A30);
        g.fill(mx + 3, my + monH - 4, mx + 5, my + monH - 3, 0xFF4CAF50); // petit voyant du moniteur

        // ---- texte : il s'ecrit lettre par lettre
        int tx = x0 + textX;
        int ty = y0 + 20;
        int color = switch (bt.mood) {
            case RAGE -> 0xFFFF6A6A;
            case GLEE -> 0xFFE8C65A;
            case MOCK -> 0xFFE9E0CC;
            default -> 0xFFCFC8BA;
        };
        long since = now - beatAt;
        double frac = since <= 0L ? 0.0 : Math.min(1.0, since / (double) Math.max(1L, bt.typeNs()));
        if (leaveAt != 0L) frac = 1.0;
        blip(bt, (int) (frac * bt.text.length()), now);

        int total = 0;
        for (String s : bt.lines) total += s.length();
        int reveal = (int) Math.round(frac * total);
        int shown = 0;
        int lastLine = -1;
        String lastText = "";
        for (int i = 0; i < bt.lines.size() && i < MAX_LINES; i++) {
            String s = bt.lines.get(i);
            int n = Math.min(s.length(), reveal - shown);
            if (n <= 0) break;
            String part = s.substring(0, n);
            int jx = rage && !calm ? (int) ((Fx.rnd(frame * 3 + i) - 0.5F) * 2.0F) : 0;
            g.drawString(f, part, tx + jx, ty + i * 10, color, false);
            lastLine = i;
            lastText = part;
            shown += s.length();
        }
        if (lastLine >= 0 && (calm || (now / 450_000_000L) % 2 == 0)) { // curseur
            int cxp = tx + f.width(lastText) + 1;
            g.fill(cxp, ty + lastLine * 10, cxp + 5, ty + lastLine * 10 + 8, Ui.alpha(color, 0.75));
        }

        // ---- electrocardiogramme : il s'emballe quand il s'enerve
        int ey = y0 + ph - 10;
        double speed = rage ? 2.2 : laughing ? 1.6 : 0.8;
        int ecg = Ui.alpha(Fx.BLOOD, 0.85);
        for (int i = 0; i < textW; i += 2) {
            double p = (((Fx.now() * speed - i * 0.012) % 1.0) + 1.0) % 1.0;
            int dy = p < 0.04 ? -5 : p < 0.07 ? 3 : p < 0.11 ? -1 : 0;
            int a = Math.min(dy, 0);
            int bb = Math.max(dy, 0);
            g.fill(tx + i, ey + a, tx + i + 2, ey + bb + 1, ecg);
        }
    }

    private static boolean typing(Beat bt, long now) {
        return now >= beatAt && now - beatAt < bt.typeNs();
    }

    /** Un borborygme toutes les deux lettres (au plus un par image). */
    private static void blip(Beat bt, int typedChars, long now) {
        boolean play = false;
        while (voiced < typedChars && voiced < bt.text.length()) {
            char c = bt.text.charAt(voiced++);
            if (c != ' ' && Character.isLetterOrDigit(c) && (voiced & 1) == 0) play = true;
        }
        if (!play) return;
        blips++;
        lastBlipAt = now;
        float base = switch (bt.mood) {
            case RAGE -> 0.72F;
            case GLEE -> 1.15F;
            case MOCK -> 1.0F;
            default -> 0.86F;
        };
        UiSound.voice(ModSounds.DIRECTOR_BLIP, 0.5F, base * (0.9F + (float) Math.random() * 0.25F));
    }

    /** Pupilles : deux cases a gauche, un carre de 2 x 2 a droite (centre du blanc de l'oeil). */
    private static final int[][] PUPIL_LEFT = {{7, 13}, {8, 13}};
    private static final int[][] PUPIL_RIGHT = {{14, 13}, {15, 13}, {14, 14}, {15, 14}};

    /** Une case de pupille, seulement si elle tombe sur le blanc de l'oeil (le reste du visage ne bouge pas). */
    private static void cell(GuiGraphics g, int px, int py, int bs, int x, int y, int color) {
        if (x < 0 || y < 0 || y >= DirectorArt.H || x >= DirectorArt.W) return;
        if (DirectorArt.BASE[y].charAt(x) != 'W') return;
        g.fill(px + x * bs, py + y * bs, px + (x + 1) * bs, py + (y + 1) * bs, color);
    }
}
