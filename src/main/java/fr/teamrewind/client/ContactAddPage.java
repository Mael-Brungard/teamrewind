package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Ajouter un contact par numero (ou par nom de joueur). Le serveur verifie que le numero existe. */
final class ContactAddPage extends PhonePage {
    private final TextField who = new TextField(24, false);
    private final TextField alias = new TextField(PhoneProto.MAX_NAME, false);
    private int before;

    @Override
    String title() {
        return Tr.get("teamrewind.phone.contacts.add");
    }

    @Override
    void opened(PhoneScreen s) {
        before = ClientPhone.contacts.size();
        who.onEnter = () -> submit(s);
        alias.onEnter = () -> submit(s);
        s.focus = who;
    }

    private void submit(PhoneScreen s) {
        if (who.text.isBlank()) return;
        ClientPhone.send(PhoneProto.C_CONTACT_ADD, b -> {
            b.writeUtf(who.text.trim(), 40);
            b.writeUtf(alias.text.trim(), 40);
        });
    }

    @Override
    void refresh(PhoneScreen s) {
        if (ClientPhone.contacts.size() > before) s.pop(); // ajoute : retour a la liste
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);
        g.drawString(f, Tr.get("teamrewind.phone.add.who"), 10, 32, Ui.MUTED, false);
        s.field(g, mx, my, 10, 44, w - 20, 18, who, Tr.get("teamrewind.phone.add.who_hint"));
        g.drawString(f, Tr.get("teamrewind.phone.add.alias"), 10, 70, Ui.MUTED, false);
        s.field(g, mx, my, 10, 82, w - 20, 18, alias, Tr.get("teamrewind.phone.add.alias_hint"));
        s.button(g, mx, my, 10, 110, w - 20, 20, Tr.get("teamrewind.phone.add.button"), Fx.BLOOD, () -> submit(s));

        Ui.round(g, 10, 150, w - 20, 44, 5, PhoneUi.PANEL);
        g.drawCenteredString(f, Tr.get("teamrewind.phone.add.mine"), w / 2, 156, Ui.MUTED);
        Ui.big(g, f, ClientPhone.pretty(ClientPhone.number), w / 2, 168, 1.6F, Ui.TEXT);
        s.button(g, mx, my, w / 2 - 30, 200, 60, 16, Tr.get("teamrewind.phone.add.copy"), PhoneUi.PANEL2, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(ClientPhone.pretty(ClientPhone.number));
            PhoneHud.toast(Tr.get("teamrewind.phone.add.copied"), 0);
        });
    }
}
