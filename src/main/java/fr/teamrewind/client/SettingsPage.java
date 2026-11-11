package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;

/** Reglages : mon numero, code de verrouillage, rappel des touches. */
final class SettingsPage extends PhonePage {
    @Override
    String title() {
        return Tr.get("teamrewind.phone.app.settings");
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);

        Ui.round(g, 8, 28, w - 16, 44, 5, PhoneUi.PANEL);
        g.drawCenteredString(f, Tr.get("teamrewind.phone.settings.mine"), w / 2, 34, Ui.MUTED);
        Ui.big(g, f, ClientPhone.pretty(ClientPhone.number), w / 2, 46, 1.7F, Ui.TEXT);
        g.drawCenteredString(f, f.plainSubstrByWidth(ClientPhone.name, w - 24), w / 2, 60, PhoneUi.DIM);

        int y = 82;
        g.drawString(f, Tr.get("teamrewind.phone.settings.lock"), 10, y, Ui.MUTED, false);
        y += 12;
        if (ClientPhone.hasPin) {
            g.drawString(f, Tr.get("teamrewind.phone.settings.lock_on"), 10, y + 3, Ui.GREEN, false);
            y += 16;
            int bw = (w - 24) / 2;
            s.button(g, mx, my, 8, y, bw, 18, Tr.get("teamrewind.phone.settings.change"), PhoneUi.PANEL2, () -> s.push(new LockPage(true)));
            s.button(g, mx, my, 16 + bw, y, bw, 18, Tr.get("teamrewind.phone.settings.remove"), Fx.BLOOD_DARK, () -> ClientPhone.sendStr(PhoneProto.C_SET_PIN, ""));
        } else {
            s.button(g, mx, my, 8, y, w - 16, 18, Tr.get("teamrewind.phone.settings.set"), PhoneUi.PANEL2, () -> s.push(new LockPage(true)));
        }
        y += 30;

        g.drawString(f, Tr.get("teamrewind.phone.settings.keys"), 10, y, Ui.MUTED, false);
        y += 12;
        String open = Keys.PHONE.getTranslatedKeyMessage().getString();
        String hang = Keys.PHONE_HANGUP.getTranslatedKeyMessage().getString();
        for (String line : PhoneUi.wrap(f, Tr.get("teamrewind.phone.settings.keys_text", open, hang), w - 20)) {
            g.drawString(f, line, 10, y, PhoneUi.DIM, false);
            y += 10;
        }
        y += 8;
        boolean voice = ClientPhone.feature(PhoneProto.F_SVC);
        g.drawString(f, Tr.get(voice ? "teamrewind.phone.settings.voice_on" : "teamrewind.phone.settings.voice_off"), 10, y, voice ? Ui.GREEN : Ui.AMBER, false);
    }
}
