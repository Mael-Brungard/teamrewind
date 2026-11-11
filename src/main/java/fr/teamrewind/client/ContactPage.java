package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;

/** La fiche d'un contact : ecrire, appeler, favori, renommer, supprimer. */
final class ContactPage extends PhonePage {
    private final String number;
    private final TextField alias = new TextField(PhoneProto.MAX_NAME, false);

    ContactPage(String number) {
        this.number = number;
    }

    @Override
    String title() {
        return Tr.get("teamrewind.phone.contact.title");
    }

    @Override
    void opened(PhoneScreen s) {
        ClientPhone.Contact c = ClientPhone.contact(number);
        if (c != null) alias.set(c.alias);
        alias.onEnter = () -> save(s);
    }

    private void save(PhoneScreen s) {
        ClientPhone.Contact c = ClientPhone.contact(number);
        if (c == null || alias.text.isBlank()) return;
        ClientPhone.send(PhoneProto.C_CONTACT_EDIT, b -> {
            b.writeUtf(number, 16);
            b.writeUtf(alias.text.trim(), 40);
            b.writeBoolean(c.fav);
        });
        s.focus = null;
    }

    @Override
    void refresh(PhoneScreen s) {
        if (ClientPhone.contact(number) == null) s.pop(); // supprime
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        ClientPhone.Contact c = ClientPhone.contact(number);
        if (c == null) return;
        s.header(g, mx, my, title(), -1, null);
        boolean on = ClientPhone.online.contains(number);
        PhoneUi.avatar(g, f, w / 2 - 20, 32, 40, number, c.alias, on);
        g.drawCenteredString(f, f.plainSubstrByWidth((c.fav ? "★ " : "") + c.alias, w - 12), w / 2, 78, Ui.TEXT);
        g.drawCenteredString(f, ClientPhone.pretty(number), w / 2, 90, Ui.MUTED);
        g.drawCenteredString(f, Tr.get(on ? "teamrewind.phone.online" : "teamrewind.phone.offline"), w / 2, 102, on ? Ui.GREEN : PhoneUi.DIM);

        int y = 120;
        s.button(g, mx, my, 10, y, w - 20, 20, Tr.get("teamrewind.phone.contact.message"), PhoneUi.PANEL2, () -> {
            ClientPhone.sendStr(PhoneProto.C_DM_OPEN, number);
            s.push(new ChatPage(ClientPhone.dmId(number)));
        });
        y += 24;
        if (ClientPhone.feature(PhoneProto.F_CALLS)) {
            s.button(g, mx, my, 10, y, w - 20, 20, Tr.get("teamrewind.phone.contact.call"), 0xFF1F4A2A, () -> ClientPhone.sendStr(PhoneProto.C_CALL_START, number));
            y += 24;
        }
        s.button(g, mx, my, 10, y, w - 20, 20, Tr.get(c.fav ? "teamrewind.phone.contact.unfav" : "teamrewind.phone.contact.fav"), PhoneUi.PANEL2, () ->
                ClientPhone.send(PhoneProto.C_CONTACT_EDIT, b -> {
                    b.writeUtf(number, 16);
                    b.writeUtf(c.alias, 40);
                    b.writeBoolean(!c.fav);
                }));
        y += 28;
        s.field(g, mx, my, 10, y, w - 52, 18, alias, Tr.get("teamrewind.phone.contact.rename"));
        s.button(g, mx, my, w - 38, y, 28, 18, "OK", PhoneUi.PANEL2, () -> save(s));
        y += 26;
        s.button(g, mx, my, 10, y, w - 20, 20, Tr.get("teamrewind.phone.contact.delete"), Fx.BLOOD_DARK, () ->
                s.confirm(Tr.get("teamrewind.phone.contact.delete_ask", c.alias), () -> ClientPhone.sendStr(PhoneProto.C_CONTACT_DEL, number)));
    }
}
