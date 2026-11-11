package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;

/** La liste des contacts (favoris en premier). Selon le mode : ouvrir la fiche, ecrire a quelqu'un, ajouter a un groupe. */
final class ContactsPage extends PhonePage {
    static final int LIST = 0;
    static final int PICK_DM = 1;
    static final int ADD_MEMBER = 2;

    private final int mode;
    @Nullable
    private final String chatId;
    private final Scroller scroll = new Scroller();

    ContactsPage(int mode, @Nullable String chatId) {
        this.mode = mode;
        this.chatId = chatId;
    }

    @Override
    String title() {
        return Tr.get(mode == LIST ? "teamrewind.phone.app.contacts" : mode == PICK_DM ? "teamrewind.phone.contacts.pick" : "teamrewind.phone.contacts.add_member");
    }

    private List<ClientPhone.Contact> rows() {
        List<ClientPhone.Contact> out = new ArrayList<>();
        ClientPhone.ChatInfo chat = chatId == null ? null : ClientPhone.chat(chatId);
        for (ClientPhone.Contact c : ClientPhone.contacts) {
            if (mode == ADD_MEMBER && chat != null && chat.members.contains(c.number)) continue;
            out.add(c);
        }
        out.sort((a, b) -> a.fav != b.fav ? (a.fav ? -1 : 1) : a.alias.toLowerCase(Locale.ROOT).compareTo(b.alias.toLowerCase(Locale.ROOT)));
        return out;
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), mode == LIST ? PhoneUi.PLUS : -1, mode == LIST ? () -> s.push(new ContactAddPage()) : null);
        int top = 24;
        int viewH = PhoneScreen.PH - top;
        List<ClientPhone.Contact> rows = rows();
        if (rows.isEmpty()) {
            g.drawCenteredString(f, Tr.get("teamrewind.phone.contacts.empty"), w / 2, top + 40, Ui.MUTED);
            s.button(g, mx, my, w / 2 - 45, top + 60, 90, 18, Tr.get("teamrewind.phone.contacts.add"), Fx.BLOOD, () -> s.push(new ContactAddPage()));
            return;
        }
        int rowH = 26;
        scroll.layout(rows.size() * rowH, viewH);
        s.clip(g, 0, top, w, viewH);
        for (int i = 0; i < rows.size(); i++) {
            ClientPhone.Contact c = rows.get(i);
            int y = top + i * rowH - (int) scroll.offset;
            if (y + rowH < top || y > top + viewH) continue;
            boolean over = Ui.in(mx, my, 0, y, w, rowH) && my >= top;
            if (over) g.fill(0, y, w, y + rowH, 0xFF1F151B);
            PhoneUi.avatar(g, f, 6, y + 3, 20, c.number, c.alias, ClientPhone.online.contains(c.number));
            g.drawString(f, f.plainSubstrByWidth((c.fav ? "★ " : "") + c.alias, w - 44), 32, y + 5, Ui.TEXT, false);
            g.drawString(f, ClientPhone.pretty(c.number), 32, y + 15, PhoneUi.DIM, false);
            g.fill(32, y + rowH - 1, w - 6, y + rowH, 0xFF1A1218);
            final String n = c.number;
            s.hit(0, y, w, rowH, () -> {
                switch (mode) {
                    case PICK_DM -> {
                        ClientPhone.sendStr(PhoneProto.C_DM_OPEN, n);
                        s.replaceTop(new ChatPage(ClientPhone.dmId(n)));
                    }
                    case ADD_MEMBER -> {
                        ClientPhone.send(PhoneProto.C_GROUP_ADD, b -> {
                            b.writeUtf(chatId, 48);
                            b.writeUtf(n, 16);
                        });
                        s.pop();
                    }
                    default -> s.push(new ContactPage(n));
                }
            });
        }
        s.unclip(g);
        ChatsPage.drawBar(g, scroll, w, top, viewH);
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }
}
