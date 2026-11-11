package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;

/** Creer un groupe : un nom, puis on coche des contacts. */
final class GroupNewPage extends PhonePage {
    private final TextField name = new TextField(PhoneProto.MAX_NAME, false);
    private final Set<String> picked = new LinkedHashSet<>();
    private final Scroller scroll = new Scroller();
    private Set<String> before;

    @Override
    String title() {
        return Tr.get("teamrewind.phone.group.new");
    }

    @Override
    void opened(PhoneScreen s) {
        s.focus = name;
    }

    private void create() {
        if (picked.isEmpty()) {
            PhoneHud.toast(Tr.get("teamrewind.phone.toast.group.min"), 1);
            return;
        }
        before = new HashSet<>();
        for (ClientPhone.ChatInfo c : ClientPhone.chats) before.add(c.id);
        List<String> members = new ArrayList<>(picked);
        ClientPhone.send(PhoneProto.C_GROUP_NEW, b -> {
            b.writeUtf(name.text.trim(), 64);
            b.writeVarInt(members.size());
            for (String m : members) b.writeUtf(m, 64);
        });
    }

    @Override
    void refresh(PhoneScreen s) {
        if (before == null) return;
        for (ClientPhone.ChatInfo c : ClientPhone.chats) {
            if (c.group && !before.contains(c.id)) {
                s.replaceTop(new ChatPage(c.id)); // le groupe vient d'etre cree : on l'ouvre
                return;
            }
        }
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);
        s.field(g, mx, my, 8, 28, w - 16, 18, name, Tr.get("teamrewind.phone.group.name_hint"));
        g.drawString(f, Tr.get("teamrewind.phone.group.pick", picked.size(), ClientPhone.groupMax - 1), 10, 52, Ui.MUTED, false);
        int top = 64;
        int viewH = PhoneScreen.PH - top - 28;
        List<ClientPhone.Contact> rows = new ArrayList<>(ClientPhone.contacts);
        rows.sort((a, b) -> a.alias.toLowerCase(Locale.ROOT).compareTo(b.alias.toLowerCase(Locale.ROOT)));
        if (rows.isEmpty()) {
            g.drawCenteredString(f, Tr.get("teamrewind.phone.contacts.empty"), w / 2, top + 30, PhoneUi.DIM);
        }
        int rowH = 20;
        scroll.layout(rows.size() * rowH, viewH);
        s.clip(g, 0, top, w, viewH);
        for (int i = 0; i < rows.size(); i++) {
            ClientPhone.Contact c = rows.get(i);
            int y = top + i * rowH - (int) scroll.offset;
            if (y + rowH < top || y > top + viewH) continue;
            boolean on = picked.contains(c.number);
            boolean over = Ui.in(mx, my, 0, y, w, rowH) && my >= top;
            if (over) g.fill(0, y, w, y + rowH, 0xFF1F151B);
            Ui.round(g, 8, y + 4, 12, 12, 3, on ? Fx.BLOOD : PhoneUi.PANEL2);
            if (on) PhoneUi.icon(g, f, PhoneUi.CHECK, 14, y + 10, 0xFFF2EDE0, Fx.BLOOD);
            g.drawString(f, f.plainSubstrByWidth(c.alias, w - 40), 26, y + 6, Ui.TEXT, false);
            final String n = c.number;
            s.hit(0, y, w, rowH, () -> {
                if (!picked.remove(n) && picked.size() < ClientPhone.groupMax - 1) picked.add(n);
            });
        }
        s.unclip(g);
        ChatsPage.drawBar(g, scroll, w, top, viewH);
        s.button(g, mx, my, 8, PhoneScreen.PH - 24, w - 16, 20, Tr.get("teamrewind.phone.group.create"), picked.isEmpty() ? PhoneUi.PANEL2 : Fx.BLOOD, this::create);
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }
}
