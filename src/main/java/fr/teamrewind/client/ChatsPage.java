package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.gui.GuiGraphics;

/** La liste des conversations. Avec {@code pickPhoto} : on choisit a qui envoyer cette photo. */
final class ChatsPage extends PhonePage {
    private final long pickPhoto;
    private final Scroller scroll = new Scroller();

    ChatsPage(long pickPhoto) {
        this.pickPhoto = pickPhoto;
    }

    @Override
    String title() {
        return Tr.get(pickPhoto != 0 ? "teamrewind.phone.send_to" : "teamrewind.phone.app.messages");
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);
        if (pickPhoto == 0) {
            s.iconButton(g, mx, my, w - 26, 3, 22, 16, PhoneUi.PLUS, PhoneUi.PANEL2, () -> s.push(new ContactsPage(ContactsPage.PICK_DM, null)));
            if (ClientPhone.feature(PhoneProto.F_GROUPS)) {
                s.iconButton(g, mx, my, w - 52, 3, 22, 16, PhoneUi.GROUP, PhoneUi.PANEL2, () -> s.push(new GroupNewPage()));
            }
        }
        int top = 24;
        int viewH = PhoneScreen.PH - top;
        if (ClientPhone.chats.isEmpty()) {
            g.drawCenteredString(f, Tr.get("teamrewind.phone.chats.empty"), w / 2, top + 40, Ui.MUTED);
            g.drawCenteredString(f, Tr.get("teamrewind.phone.chats.empty2"), w / 2, top + 54, PhoneUi.DIM);
            return;
        }
        int rowH = 30;
        scroll.layout(ClientPhone.chats.size() * rowH, viewH);
        s.clip(g, 0, top, w, viewH);
        for (int i = 0; i < ClientPhone.chats.size(); i++) {
            ClientPhone.ChatInfo c = ClientPhone.chats.get(i);
            int y = top + i * rowH - (int) scroll.offset;
            if (y + rowH < top || y > top + viewH) continue;
            boolean over = Ui.in(mx, my, 0, y, w, rowH) && my >= top;
            if (over) g.fill(0, y, w, y + rowH, 0xFF1F151B);
            String title = ClientPhone.title(c);
            boolean online = !c.group && ClientPhone.online.contains(ClientPhone.otherOf(c));
            PhoneUi.avatar(g, f, 6, y + 4, 22, c.group ? c.id : ClientPhone.otherOf(c), title, online);
            g.drawString(f, f.plainSubstrByWidth(title, w - 78), 34, y + 5, Ui.TEXT, false);
            g.drawString(f, f.plainSubstrByWidth(previewOf(c), w - 56), 34, y + 16, c.unread > 0 ? Ui.TEXT : Ui.MUTED, false);
            if (c.lastTime > 0) {
                String t = ClientPhone.clock(c.lastTime);
                g.drawString(f, t, w - 6 - f.width(t), y + 5, PhoneUi.DIM, false);
            }
            PhoneUi.badge(g, f, w - 6, y + 16, c.unread);
            g.fill(34, y + rowH - 1, w - 6, y + rowH, 0xFF1A1218);
            final String id = c.id;
            s.hit(0, y, w, rowH, () -> {
                if (pickPhoto != 0) {
                    ClientPhone.send(PhoneProto.C_SEND_PHOTO, b -> {
                        b.writeUtf(id, 48);
                        b.writeLong(pickPhoto);
                    });
                    PhoneHud.toast(Tr.get("teamrewind.phone.photo.sent"), 0);
                    s.pop();
                    s.pop();
                } else {
                    s.push(new ChatPage(id));
                }
            });
        }
        s.unclip(g);
        drawBar(g, scroll, w, top, viewH);
    }

    static void drawBar(GuiGraphics g, Scroller sc, int w, int top, int viewH) {
        int[] h = sc.handle(viewH);
        if (h != null) g.fill(w - 2, top + h[0], w - 1, top + h[0] + h[1], 0xFF4A3A44);
    }

    static String previewOf(ClientPhone.ChatInfo c) {
        if (c.lastKind < 0) return Tr.get("teamrewind.phone.chats.no_message");
        String body = switch (c.lastKind) {
            case 1 -> Tr.get("teamrewind.phone.preview.photo");
            case 2 -> Tr.get("teamrewind.phone.preview.voice");
            case 3 -> ChatPage.systemText(c.lastText);
            default -> c.lastText;
        };
        if (c.group && c.lastKind != 3 && !c.lastFrom.isEmpty()) return ClientPhone.display(c.lastFrom) + ": " + body;
        if (c.lastKind != 3 && c.lastFrom.equals(ClientPhone.number)) return Tr.get("teamrewind.phone.you") + ": " + body;
        return body;
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }
}
