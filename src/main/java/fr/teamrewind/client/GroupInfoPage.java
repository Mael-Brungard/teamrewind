package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;

/** Un groupe : nom, membres (administrateurs), ajouter / retirer, appel de groupe, quitter. */
final class GroupInfoPage extends PhonePage {
    private final String chatId;
    private final TextField name = new TextField(PhoneProto.MAX_NAME, false);
    private final Scroller scroll = new Scroller();

    GroupInfoPage(String chatId) {
        this.chatId = chatId;
    }

    @Override
    String title() {
        return Tr.get("teamrewind.phone.group.info");
    }

    @Override
    void opened(PhoneScreen s) {
        ClientPhone.ChatInfo c = ClientPhone.chat(chatId);
        if (c != null) name.set(c.name);
        name.onEnter = () -> rename(s);
    }

    private void rename(PhoneScreen s) {
        if (name.text.isBlank()) return;
        ClientPhone.send(PhoneProto.C_GROUP_RENAME, b -> {
            b.writeUtf(chatId, 48);
            b.writeUtf(name.text.trim(), 64);
        });
        s.focus = null;
    }

    @Override
    void refresh(PhoneScreen s) {
        if (ClientPhone.chat(chatId) == null) { // on a quitte le groupe (ou il a disparu) : retour a la liste
            s.pop();
            s.pop();
        }
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        ClientPhone.ChatInfo c = ClientPhone.chat(chatId);
        s.header(g, mx, my, title(), -1, null);
        if (c == null) return;
        boolean admin = c.admins.contains(ClientPhone.number);

        if (admin) {
            s.field(g, mx, my, 8, 28, w - 48, 18, name, Tr.get("teamrewind.phone.group.name_hint"));
            s.button(g, mx, my, w - 36, 28, 28, 18, "OK", PhoneUi.PANEL2, () -> rename(s));
        } else {
            g.drawString(f, f.plainSubstrByWidth(c.name, w - 16), 10, 33, Ui.TEXT, false);
        }
        g.drawString(f, Tr.get("teamrewind.phone.group.members", c.members.size(), ClientPhone.groupMax), 10, 52, Ui.MUTED, false);
        if (admin && c.members.size() < ClientPhone.groupMax) {
            s.iconButton(g, mx, my, w - 34, 48, 26, 14, PhoneUi.PLUS, PhoneUi.PANEL2, () -> s.push(new ContactsPage(ContactsPage.ADD_MEMBER, chatId)));
        }

        int top = 66;
        int missing = 0; // membres (hors vous) qui ne sont pas encore dans vos contacts
        for (String m : c.members) if (!m.equals(ClientPhone.number) && ClientPhone.contact(m) == null) missing++;
        int bottomH = 26 + (ClientPhone.feature(PhoneProto.F_CALLS) ? 22 : 0) + (missing > 0 ? 22 : 0);
        int viewH = PhoneScreen.PH - top - bottomH;
        int rowH = 22;
        scroll.layout(c.members.size() * rowH, viewH);
        s.clip(g, 0, top, w, viewH);
        for (int i = 0; i < c.members.size(); i++) {
            String m = c.members.get(i);
            int y = top + i * rowH - (int) scroll.offset;
            if (y + rowH < top || y > top + viewH) continue;
            boolean memberAdmin = c.admins.contains(m);
            PhoneUi.avatar(g, f, 6, y + 2, 18, m, ClientPhone.display(m), ClientPhone.online.contains(m));
            g.drawString(f, f.plainSubstrByWidth(ClientPhone.display(m), w - 84), 30, y + 3, Ui.TEXT, false);
            g.drawString(f, memberAdmin ? Tr.get("teamrewind.phone.group.admin") : ClientPhone.pretty(m), 30, y + 12, memberAdmin ? Ui.GOLD : PhoneUi.DIM, false);
            if (admin && !m.equals(ClientPhone.number) && !m.equals(c.creator)) {
                final String num = m;
                s.iconButton(g, mx, my, w - 22, y + 3, 16, 16, PhoneUi.CLOSE, 0xFF3A1A20, () ->
                        s.confirm(Tr.get("teamrewind.phone.group.kick_ask", ClientPhone.display(num)), () -> ClientPhone.send(PhoneProto.C_GROUP_KICK, b -> {
                            b.writeUtf(chatId, 48);
                            b.writeUtf(num, 16);
                        })));
                s.iconButton(g, mx, my, w - 42, y + 3, 16, 16, PhoneUi.STAR, memberAdmin ? 0xFF6B5A1A : PhoneUi.PANEL2, () ->
                        ClientPhone.send(PhoneProto.C_GROUP_ADMIN, b -> {
                            b.writeUtf(chatId, 48);
                            b.writeUtf(num, 16);
                            b.writeBoolean(!memberAdmin);
                        }));
            }
        }
        s.unclip(g);
        ChatsPage.drawBar(g, scroll, w, top, viewH);

        int y = PhoneScreen.PH - bottomH + 2;
        if (missing > 0) {
            s.button(g, mx, my, 8, y, w - 16, 20, Tr.get("teamrewind.phone.group.add_contacts", missing), PhoneUi.PANEL2, () -> ClientPhone.sendStr(PhoneProto.C_GROUP_CONTACTS, chatId));
            y += 22;
        }
        if (ClientPhone.feature(PhoneProto.F_CALLS)) {
            s.button(g, mx, my, 8, y, w - 16, 20, Tr.get("teamrewind.phone.group.call"), 0xFF1F4A2A, () -> ClientPhone.sendStr(PhoneProto.C_CALL_START, chatId));
            y += 22;
        }
        s.button(g, mx, my, 8, y, w - 16, 20, Tr.get("teamrewind.phone.group.leave"), Fx.BLOOD_DARK, () ->
                s.confirm(Tr.get("teamrewind.phone.group.leave_ask"), () -> ClientPhone.sendStr(PhoneProto.C_GROUP_LEAVE, chatId)));
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }
}
