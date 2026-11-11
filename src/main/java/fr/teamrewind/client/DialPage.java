package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;

/** L'application Telephone : clavier numerique pour appeler un numero, favoris en raccourci. */
final class DialPage extends PhonePage {
    private final TextField num = new TextField(12, true);

    @Override
    String title() {
        return Tr.get("teamrewind.phone.app.phone");
    }

    @Override
    void opened(PhoneScreen s) {
        num.onEnter = this::call;
        s.focus = num;
    }

    private void call() {
        String n = num.text;
        if (n.length() < 6) {
            PhoneHud.toast(Tr.get("teamrewind.phone.toast.contact.unknown"), 1);
            return;
        }
        ClientPhone.sendStr(PhoneProto.C_CALL_START, n);
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);
        s.field(g, mx, my, 10, 28, w - 20, 20, num, Tr.get("teamrewind.phone.dial.hint"));
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", "<"}};
        int x0 = (w - (3 * 36 + 2 * 6)) / 2;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 3; c++) {
                String k = keys[r][c];
                if (k.isEmpty()) continue;
                int x = x0 + c * 42;
                int y = 54 + r * 26;
                if (k.equals("<")) {
                    s.iconButton(g, mx, my, x, y, 36, 22, PhoneUi.BACK, PhoneUi.PANEL, () -> {
                        if (!num.text.isEmpty()) num.set(num.text.substring(0, num.text.length() - 1));
                    });
                } else {
                    s.button(g, mx, my, x, y, 36, 22, k, PhoneUi.PANEL2, () -> num.insert(k));
                }
            }
        }
        s.iconButton(g, mx, my, x0, 54 + 3 * 26, 36, 22, PhoneUi.PHONE, 0xFF1F4A2A, this::call);

        int y = 166;
        boolean any = false;
        for (ClientPhone.Contact c : ClientPhone.contacts) {
            if (!c.fav) continue;
            if (!any) {
                g.drawString(f, Tr.get("teamrewind.phone.dial.favorites"), 10, y, Ui.MUTED, false);
                y += 12;
                any = true;
            }
            if (y > PhoneScreen.PH - 22) break;
            final String n = c.number;
            s.button(g, mx, my, 10, y, w - 20, 18, "☎ " + c.alias, PhoneUi.PANEL2, () -> ClientPhone.sendStr(PhoneProto.C_CALL_START, n));
            y += 22;
        }
    }
}
