package fr.teamrewind.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Dessins communs aux pages du telephone : palette, icones (faites de rectangles), pastilles, avatars. */
final class PhoneUi {
    private PhoneUi() {}

    static final int BG = 0xFF0C090D;
    static final int PANEL = 0xFF1B1318;
    static final int PANEL2 = 0xFF271B22;
    static final int LINE = 0xFF352630;
    static final int DIM = 0xFF6F6672;
    static final int BUBBLE_ME = 0xFF5C1118;
    static final int BUBBLE_THEM = 0xFF24191F;

    static final int CHAT = 0;
    static final int PERSON = 1;
    static final int PHONE = 2;
    static final int CAMERA = 3;
    static final int GALLERY = 4;
    static final int GEAR = 5;
    static final int PLUS = 6;
    static final int BACK = 7;
    static final int SEND = 8;
    static final int MIC = 9;
    static final int EMOJI = 10;
    static final int TRASH = 11;
    static final int STAR = 12;
    static final int HOME = 13;
    static final int LOCK = 14;
    static final int PLAY = 15;
    static final int PAUSE = 16;
    static final int HANGUP = 17;
    static final int CLOSE = 18;
    static final int GROUP = 19;
    static final int CHECK = 20;
    static final int INFO = 21;

    private static final int[] HUES = {0xFF7A2B33, 0xFF5B3A6B, 0xFF2F5A57, 0xFF6B5A2A, 0xFF3A4C70, 0xFF6B3A52, 0xFF4B6B2F, 0xFF70462A};

    static int hue(String seed) {
        return HUES[Math.floorMod(seed == null ? 0 : seed.hashCode(), HUES.length)];
    }

    /** Rond colore avec l'initiale ; point vert si en ligne. */
    static void avatar(GuiGraphics g, Font f, int x, int y, int size, String seed, String label, boolean online) {
        Ui.round(g, x, y, size, size, size / 2, hue(seed));
        String ini = label == null || label.isEmpty() ? "?" : label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase();
        g.drawString(f, ini, x + (size - f.width(ini)) / 2, y + (size - 8) / 2, 0xFFF2EDE0, false);
        if (online) {
            int d = Math.max(4, size / 4);
            Ui.round(g, x + size - d, y + size - d, d, d, d / 2, 0xFF0C090D);
            Ui.round(g, x + size - d + 1, y + size - d + 1, d - 2, d - 2, Math.max(1, d / 2 - 1), Ui.GREEN);
        }
    }

    /** Pastille rouge avec un nombre. */
    static void badge(GuiGraphics g, Font f, int right, int y, int n) {
        if (n <= 0) return;
        String s = n > 99 ? "99+" : String.valueOf(n);
        int w = Math.max(11, f.width(s) + 6);
        Ui.round(g, right - w, y, w, 11, 5, Fx.BLOOD_BRIGHT);
        g.drawString(f, s, right - w + (w - f.width(s)) / 2, y + 2, 0xFFFFF4E8, false);
    }

    /** Icone centree en (cx, cy), environ 16x16. {@code dark} : couleur des details creux. */
    static void icon(GuiGraphics g, Font f, int kind, int cx, int cy, int c, int dark) {
        switch (kind) {
            case CHAT -> {
                Ui.round(g, cx - 8, cy - 6, 16, 11, 3, c);
                g.fill(cx - 5, cy + 5, cx - 2, cy + 8, c);
                g.fill(cx - 4, cy - 1, cx - 2, cy + 1, dark);
                g.fill(cx - 1, cy - 1, cx + 1, cy + 1, dark);
                g.fill(cx + 2, cy - 1, cx + 4, cy + 1, dark);
            }
            case PERSON -> {
                Ui.round(g, cx - 3, cy - 8, 7, 7, 3, c);
                Ui.round(g, cx - 7, cy, 15, 8, 4, c);
            }
            case PHONE -> Ui.big(g, f, "☎", cx, cy - 7, 1.9F, c);
            case CAMERA -> {
                Ui.round(g, cx - 8, cy - 4, 16, 11, 2, c);
                g.fill(cx - 4, cy - 7, cx + 1, cy - 4, c);
                Ui.round(g, cx - 3, cy - 2, 7, 7, 3, dark);
                Ui.round(g, cx - 1, cy, 3, 3, 1, c);
            }
            case GALLERY -> {
                Ui.round(g, cx - 8, cy - 6, 16, 13, 2, c);
                Ui.round(g, cx - 6, cy - 4, 12, 9, 1, dark);
                g.fill(cx - 5, cy + 3, cx - 1, cy + 4, c);
                g.fill(cx - 3, cy + 1, cx + 1, cy + 3, c);
                g.fill(cx - 1, cy + 2, cx + 5, cy + 4, c);
                g.fill(cx + 2, cy - 3, cx + 4, cy - 1, c);
            }
            case GEAR -> Ui.big(g, f, "⚙", cx, cy - 7, 1.9F, c);
            case PLUS -> {
                g.fill(cx - 5, cy - 1, cx + 6, cy + 1, c);
                g.fill(cx - 1, cy - 5, cx + 1, cy + 6, c);
            }
            case BACK -> {
                for (int i = 0; i < 5; i++) g.fill(cx - 2 + i / 2, cy - i, cx - 1 + i / 2 + 1, cy - i + 1, c);
                for (int i = 0; i < 5; i++) g.fill(cx - 2 + i / 2, cy + i, cx - 1 + i / 2 + 1, cy + i + 1, c);
            }
            case SEND -> {
                for (int col = 0; col < 9; col++) {
                    int half = (int) Math.round(5.0 * (1.0 - col / 9.0));
                    g.fill(cx - 4 + col, cy - half, cx - 3 + col, cy + half + 1, c);
                }
            }
            case MIC -> {
                Ui.round(g, cx - 2, cy - 7, 5, 9, 2, c);
                g.fill(cx - 4, cy - 2, cx - 3, cy + 2, c);
                g.fill(cx + 4, cy - 2, cx + 5, cy + 2, c);
                g.fill(cx - 4, cy + 2, cx + 5, cy + 3, c);
                g.fill(cx, cy + 3, cx + 1, cy + 6, c);
                g.fill(cx - 2, cy + 6, cx + 3, cy + 7, c);
            }
            case EMOJI -> Ui.big(g, f, "☺", cx, cy - 7, 1.7F, c);
            case TRASH -> {
                g.fill(cx - 5, cy - 5, cx + 6, cy - 4, c);
                g.fill(cx - 2, cy - 7, cx + 3, cy - 5, c);
                Ui.round(g, cx - 4, cy - 3, 9, 10, 1, c);
                g.fill(cx - 2, cy - 1, cx - 1, cy + 5, dark);
                g.fill(cx + 1, cy - 1, cx + 2, cy + 5, dark);
            }
            case STAR -> Ui.big(g, f, "★", cx, cy - 7, 1.7F, c);
            case HOME -> Ui.round(g, cx - 4, cy - 4, 9, 9, 4, c);
            case LOCK -> {
                Ui.round(g, cx - 4, cy - 1, 9, 7, 1, c);
                g.fill(cx - 3, cy - 5, cx - 2, cy, c);
                g.fill(cx + 3, cy - 5, cx + 4, cy, c);
                g.fill(cx - 2, cy - 6, cx + 3, cy - 5, c);
            }
            case PLAY -> Ui.iconPlay(g, cx, cy, 10, c);
            case PAUSE -> Ui.iconPause(g, cx, cy, 10, c);
            case HANGUP -> {
                Ui.big(g, f, "☎", cx, cy - 7, 1.9F, c);
            }
            case CLOSE -> {
                for (int i = -4; i <= 4; i++) {
                    g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c);
                    g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, c);
                }
            }
            case GROUP -> {
                Ui.round(g, cx - 8, cy - 6, 6, 6, 3, c);
                Ui.round(g, cx - 9, cy + 1, 8, 6, 3, c);
                Ui.round(g, cx + 2, cy - 6, 6, 6, 3, c);
                Ui.round(g, cx + 1, cy + 1, 8, 6, 3, c);
                Ui.round(g, cx - 3, cy - 4, 6, 6, 3, c);
                Ui.round(g, cx - 4, cy + 3, 8, 5, 2, c);
            }
            case CHECK -> {
                for (int i = 0; i < 3; i++) g.fill(cx - 5 + i, cy + i, cx - 4 + i, cy + i + 1, c);
                for (int i = 0; i < 7; i++) g.fill(cx - 2 + i, cy + 2 - i, cx - 1 + i, cy + 3 - i, c);
            }
            case INFO -> {
                Ui.round(g, cx - 6, cy - 6, 12, 12, 6, c);
                g.drawString(f, "i", cx - 1, cy - 4, dark, false);
            }
            default -> { }
        }
    }

    /** Texte coupe sur plusieurs lignes dans une largeur donnee (mots entiers, mots trop longs coupes). */
    static java.util.List<String> wrap(Font f, String text, int width) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String para : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                String test = line.length() == 0 ? word : line + " " + word;
                if (f.width(test) <= width) {
                    line.setLength(0);
                    line.append(test);
                    continue;
                }
                if (line.length() > 0) out.add(line.toString());
                line.setLength(0);
                String rest = word;
                while (f.width(rest) > width && rest.length() > 1) {
                    String cut = f.plainSubstrByWidth(rest, width);
                    if (cut.isEmpty()) break;
                    out.add(cut);
                    rest = rest.substring(cut.length());
                }
                line.append(rest);
            }
            out.add(line.toString());
        }
        return out;
    }
}
