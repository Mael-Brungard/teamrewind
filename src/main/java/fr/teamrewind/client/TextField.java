package fr.teamrewind.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Zone de saisie d'une ligne pour les ecrans du telephone (pas de selection ; copier-coller avec Ctrl+V). */
final class TextField {
    final int max;
    final boolean digitsOnly;
    String text = "";
    int cursor;
    Runnable onEnter;

    TextField(int max, boolean digitsOnly) {
        this.max = max;
        this.digitsOnly = digitsOnly;
    }

    void set(String s) {
        text = s == null ? "" : s;
        cursor = text.length();
    }

    void clear() {
        set("");
    }

    void insert(String s) {
        for (int i = 0; i < s.length() && text.length() < max; i++) {
            char c = s.charAt(i);
            if (c < 32 || c == 127 || c == '§') continue;
            if (digitsOnly && !Character.isDigit(c)) continue;
            text = text.substring(0, cursor) + c + text.substring(cursor);
            cursor++;
        }
    }

    boolean charTyped(char c) {
        insert(String.valueOf(c));
        return true;
    }

    boolean keyPressed(int key, int mods) {
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0 || (mods & GLFW.GLFW_MOD_SUPER) != 0;
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor > 0) {
                    text = text.substring(0, cursor - 1) + text.substring(cursor);
                    cursor--;
                }
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (cursor < text.length()) text = text.substring(0, cursor) + text.substring(cursor + 1);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                cursor = Math.max(0, cursor - 1);
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                cursor = Math.min(text.length(), cursor + 1);
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> {
                cursor = 0;
                return true;
            }
            case GLFW.GLFW_KEY_END -> {
                cursor = text.length();
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (onEnter != null) onEnter.run();
                return true;
            }
            case GLFW.GLFW_KEY_V -> {
                if (ctrl) {
                    insert(Minecraft.getInstance().keyboardHandler.getClipboard());
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    /** Dessine le texte (defile pour garder le curseur visible) ; {@code focused} : curseur clignotant. */
    void draw(GuiGraphics g, Font f, int x, int y, int w, int color, String placeholder, boolean focused) {
        if (text.isEmpty() && !focused) {
            g.drawString(f, f.plainSubstrByWidth(placeholder, w), x, y, 0xFF6F6672, false);
            return;
        }
        String before = text.substring(0, cursor);
        int skip = 0;
        while (f.width(before.substring(skip)) > w - 3 && skip < before.length()) skip++;
        String shown = f.plainSubstrByWidth(text.substring(skip), w - 2);
        g.drawString(f, shown, x, y, color, false);
        if (focused && (System.currentTimeMillis() / 450) % 2 == 0) {
            int cx = x + f.width(before.substring(skip));
            g.fill(cx, y - 1, cx + 1, y + 9, color);
        }
    }
}
