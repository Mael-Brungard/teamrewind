package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/** L'accueil : l'heure, mon numero, les applications. */
final class HomePage extends PhonePage {
    private record App(int icon, String label, int badge, Runnable action) {}

    @Override
    String title() {
        return null;
    }

    @Override
    boolean isRoot() {
        return true;
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        Fx.pixels(g, Fx.SKULL, w / 2 - 33, 120, 6, 0xFF150E13, 0xFF0C090D, 0);
        Fx.drips(g, 0, 0, w, 11, Ui.alpha(Fx.BLOOD_DARK, 0.9), 12);
        Ui.big(g, f, ClientPhone.nowClock(), w / 2, 12, 3.0F, Ui.TEXT);
        g.drawCenteredString(f, Tr.get("teamrewind.phone.home.number", ClientPhone.pretty(ClientPhone.number)), w / 2, 42, Ui.MUTED);

        List<App> apps = new ArrayList<>();
        apps.add(new App(PhoneUi.CHAT, Tr.get("teamrewind.phone.app.messages"), ClientPhone.totalUnread(), () -> s.push(new ChatsPage(0))));
        apps.add(new App(PhoneUi.PERSON, Tr.get("teamrewind.phone.app.contacts"), 0, () -> s.push(new ContactsPage(ContactsPage.LIST, null))));
        if (ClientPhone.feature(PhoneProto.F_CALLS)) apps.add(new App(PhoneUi.PHONE, Tr.get("teamrewind.phone.app.phone"), 0, () -> s.push(new DialPage())));
        if (ClientPhone.feature(PhoneProto.F_PHOTOS)) {
            apps.add(new App(PhoneUi.CAMERA, Tr.get("teamrewind.phone.app.camera"), 0, () -> {
                PhoneCamera.start();
                s.onClose();
            }));
            apps.add(new App(PhoneUi.GALLERY, Tr.get("teamrewind.phone.app.gallery"), 0, () -> s.push(new GalleryPage(null, 0L))));
        }
        if (ClientPhone.feature(PhoneProto.F_GROUPS)) apps.add(new App(PhoneUi.GROUP, Tr.get("teamrewind.phone.app.groups"), 0, () -> s.push(new GroupNewPage())));
        apps.add(new App(PhoneUi.GEAR, Tr.get("teamrewind.phone.app.settings"), 0, () -> s.push(new SettingsPage())));

        int tile = 38;
        int gap = 10;
        int x0 = (w - (3 * tile + 2 * gap)) / 2;
        for (int i = 0; i < apps.size(); i++) {
            App a = apps.get(i);
            int x = x0 + (i % 3) * (tile + gap);
            int y = 66 + (i / 3) * 56;
            boolean over = Ui.in(mx, my, x, y, tile, tile + 12);
            Ui.round(g, x, y, tile, tile, 9, over ? 0xFF3A2430 : PhoneUi.PANEL2);
            Fx.border(g, x, y + 8, x + 1, y + tile - 8, 1, Ui.alpha(Fx.BLOOD, over ? 0.9 : 0.35));
            PhoneUi.icon(g, f, a.icon(), x + tile / 2, y + tile / 2, over ? 0xFFFFF4E8 : 0xFFD8CFC0, PhoneUi.PANEL2);
            PhoneUi.badge(g, f, x + tile + 3, y - 3, a.badge());
            g.drawCenteredString(f, f.plainSubstrByWidth(a.label(), tile + gap), x + tile / 2, y + tile + 3, over ? Ui.TEXT : Ui.MUTED);
            final Runnable r = a.action();
            s.hit(x, y, tile, tile + 12, r);
        }

        ClientPhone.CallInfo c = ClientPhone.call;
        if (c != null && c.view == PhoneProto.VIEW_JOINABLE) {
            int y = PhoneScreen.PH - 30;
            Ui.round(g, 6, y, w - 12, 24, 5, 0xFF3A2410);
            g.drawString(f, f.plainSubstrByWidth("☎ " + Tr.get("teamrewind.phone.call.ongoing_group", PhoneHud.callTitle(c)), w - 60), 12, y + 8, Ui.AMBER, false);
            s.button(g, mx, my, w - 48, y + 4, 38, 16, Tr.get("teamrewind.phone.call.join"), 0xFF5C3A12, () -> ClientPhone.sendLong(PhoneProto.C_CALL_JOIN, c.id));
        }
    }
}
