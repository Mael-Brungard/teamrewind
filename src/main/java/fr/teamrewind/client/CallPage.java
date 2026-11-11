package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/** L'appel en cours : sonnerie (decrocher / refuser), duree, participants, type de voix, raccrocher. */
final class CallPage extends PhonePage {
    @Override
    String title() {
        return null;
    }

    private static String stateText(int st) {
        return Tr.get("teamrewind.phone.call.state." + st);
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        ClientPhone.CallInfo c = ClientPhone.call;
        if (c == null) return;
        boolean incoming = c.view == PhoneProto.VIEW_INCOMING;
        boolean outgoing = c.view == PhoneProto.VIEW_OUTGOING;
        if (incoming) Fx.tint(g, w, PhoneScreen.PH, 0x700000, 0.10F + 0.14F * Fx.pulse(0.9));

        String title = PhoneHud.callTitle(c);
        ClientPhone.ChatInfo chat = ClientPhone.chat(c.chatId);
        String seed = chat != null && !chat.group ? ClientPhone.otherOf(chat) : c.chatId;
        PhoneUi.avatar(g, f, w / 2 - 22, 16, 44, seed, title, false);
        if (incoming) { // anneaux qui pulsent autour de l'avatar
            int r = (int) (Fx.pulse(0.9) * 8);
            Fx.border(g, w / 2 - 22 - r, 16 - r, w / 2 + 22 + r, 60 + r, 1, Ui.alpha(Fx.BLOOD_BRIGHT, 0.55 - r * 0.05));
        }
        g.drawCenteredString(f, f.plainSubstrByWidth(title, w - 12), w / 2, 68, Ui.TEXT);
        String status;
        int statusColor = Ui.MUTED;
        if (incoming) {
            status = Tr.get(c.group ? "teamrewind.phone.call.incoming_group" : "teamrewind.phone.call.incoming");
            statusColor = Fx.BLOOD_BRIGHT;
        } else if (outgoing) {
            status = Tr.get("teamrewind.phone.call.calling_short");
        } else {
            long secs = c.answeredAt > 0 ? (System.currentTimeMillis() - c.answeredAt) / 1000 : 0;
            status = ClientPhone.duration(secs);
            statusColor = Ui.GREEN;
        }
        g.drawCenteredString(f, status, w / 2, 80, statusColor);

        int y = 96;
        if (c.group) {
            int shown = 0;
            for (Map.Entry<String, Integer> e : c.parts.entrySet()) {
                if (shown >= 5) break;
                int st = e.getValue();
                int col = st == PhoneProto.P_IN ? Ui.GREEN : st == PhoneProto.P_RINGING ? Ui.AMBER : PhoneUi.DIM;
                g.fill(12, y + 3, 16, y + 7, col);
                g.drawString(f, f.plainSubstrByWidth(ClientPhone.display(e.getKey()), w - 84), 22, y, st == PhoneProto.P_IN ? Ui.TEXT : Ui.MUTED, false);
                String t = stateText(st);
                g.drawString(f, t, w - 12 - f.width(t), y, col, false);
                y += 12;
                shown++;
            }
            if (c.parts.size() > shown) g.drawString(f, "+" + (c.parts.size() - shown), 22, y, PhoneUi.DIM, false);
            y += 12;
        }

        // type de voix
        if (!incoming) {
            int my0 = 150;
            Ui.round(g, 8, my0, w - 16, 42, 5, PhoneUi.PANEL);
            if (!ClientPhone.feature(PhoneProto.F_SVC)) {
                var lines = PhoneUi.wrap(f, Tr.get("teamrewind.phone.call.no_voice"), w - 28);
                for (int i = 0; i < Math.min(3, lines.size()); i++) g.drawString(f, lines.get(i), 14, my0 + 5 + i * 10, Ui.AMBER, false);
            } else {
                g.drawString(f, Tr.get("teamrewind.phone.call.mode." + c.mode), 14, my0 + 5, Ui.TEXT, false);
                var lines = PhoneUi.wrap(f, Tr.get("teamrewind.phone.call.mode.lore." + c.mode), w - 28);
                for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(f, lines.get(i), 14, my0 + 16 + i * 10, Ui.MUTED, false);
                final int next = (c.mode + 1) % 3;
                final long id = c.id;
                s.hit(8, my0, w - 16, 42, () -> ClientPhone.send(PhoneProto.C_CALL_MODE, b -> {
                    b.writeLong(id);
                    b.writeVarInt(next);
                }));
                String hint = Tr.get("teamrewind.phone.call.mode.tap");
                g.drawString(f, hint, w - 14 - f.width(hint), my0 + 5, PhoneUi.DIM, false);
            }
        }

        int by = PhoneScreen.PH - 62;
        final long id = c.id;
        if (incoming) {
            s.button(g, mx, my, 8, by, (w - 24) / 2, 24, Tr.get("teamrewind.phone.call.answer"), 0xFF1F5A2E, () -> ClientPhone.sendLong(PhoneProto.C_CALL_ANSWER, id));
            s.button(g, mx, my, 16 + (w - 24) / 2, by, (w - 24) / 2, 24, Tr.get("teamrewind.phone.call.decline"), 0xFF7A1620, () -> ClientPhone.sendLong(PhoneProto.C_CALL_DECLINE, id));
        } else {
            if (ClientPhone.feature(PhoneProto.F_SVC)) {
                s.button(g, mx, my, 8, by - 28, w - 16, 18, Tr.get("teamrewind.phone.call.reconnect"), PhoneUi.PANEL2, () -> ClientPhone.sendLong(PhoneProto.C_CALL_JOIN, id));
            }
            s.button(g, mx, my, 8, by, w - 16, 24, Tr.get("teamrewind.phone.call.hangup"), 0xFF7A1620, () -> ClientPhone.sendLong(PhoneProto.C_CALL_HANGUP, id));
        }
    }
}
