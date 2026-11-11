package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Ecran de verrouillage (code a 4 chiffres) ; sert aussi a choisir un nouveau code depuis les reglages. */
final class LockPage extends PhonePage {
    private final boolean setting;
    private final StringBuilder pin = new StringBuilder();

    /** Deverrouillage. */
    LockPage() {
        this(false);
    }

    /** @param setting true : on choisit un nouveau code (et non on deverrouille). */
    LockPage(boolean setting) {
        this.setting = setting;
    }

    @Override
    String title() {
        return null;
    }

    private void digit(PhoneScreen s, int d) {
        if (pin.length() >= 4) return;
        pin.append(d);
        if (pin.length() == 4) {
            String code = pin.toString();
            pin.setLength(0);
            if (setting) {
                ClientPhone.sendStr(PhoneProto.C_SET_PIN, code);
                s.pop();
            } else {
                ClientPhone.sendStr(PhoneProto.C_UNLOCK, code);
            }
        }
    }

    @Override
    boolean typed(PhoneScreen s, char c) {
        if (c >= '0' && c <= '9') {
            digit(s, c - '0');
            return true;
        }
        return false;
    }

    @Override
    boolean key(PhoneScreen s, int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && pin.length() > 0) {
            pin.setLength(pin.length() - 1);
            return true;
        }
        return false;
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        Fx.pixels(g, Fx.SKULL, PhoneScreen.PW / 2 - 22, 16, 4, 0xFF2A1A20, 0xFF120C10, 0);
        g.drawCenteredString(f, Tr.get(setting ? "teamrewind.phone.pin.new" : "teamrewind.phone.pin.locked"), PhoneScreen.PW / 2, 68, Ui.TEXT);
        for (int i = 0; i < 4; i++) {
            int x = PhoneScreen.PW / 2 - 28 + i * 15;
            Ui.round(g, x, 84, 10, 10, 5, i < pin.length() ? Fx.BLOOD_BRIGHT : PhoneUi.PANEL2);
        }
        int[][] keys = {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}, {-1, 0, -2}};
        int x0 = (PhoneScreen.PW - (3 * 36 + 2 * 6)) / 2;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 3; c++) {
                int k = keys[r][c];
                int x = x0 + c * 42;
                int y = 104 + r * 28;
                if (k == -1) continue;
                if (k == -2) {
                    s.iconButton(g, mx, my, x, y, 36, 22, PhoneUi.BACK, PhoneUi.PANEL, () -> {
                        if (pin.length() > 0) pin.setLength(pin.length() - 1);
                    });
                } else {
                    final int digit = k;
                    s.button(g, mx, my, x, y, 36, 22, String.valueOf(k), PhoneUi.PANEL2, () -> digit(s, digit));
                }
            }
        }
    }
}
