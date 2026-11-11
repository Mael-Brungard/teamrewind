package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Ce que le telephone affiche hors de son ecran : notifications de messages, petites infos, appel entrant et appel en cours. */
final class PhoneHud {
    private PhoneHud() {}

    private static final long TOAST_NANOS = 3_200_000_000L;
    private static final long MESSAGE_NANOS = 4_200_000_000L;

    private static final class Toast {
        final String text;
        final int kind;
        final long at = System.nanoTime();

        Toast(String text, int kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    private static final List<Toast> TOASTS = new ArrayList<>();
    private static String msgTitle;
    private static String msgText;
    private static long msgAt;

    static void clear() {
        TOASTS.clear();
        msgTitle = null;
    }

    /** Petite info ou erreur (kind 0 = bien passe, 1 = refus). */
    static void toast(String text, int kind) {
        TOASTS.add(new Toast(text, kind));
        while (TOASTS.size() > 3) TOASTS.remove(0);
        if (kind == 1) UiSound.play(fr.teamrewind.ModSounds.UI_ERROR, 0.6F, 1.0F);
    }

    static void message(String from, String preview) {
        msgTitle = from;
        msgText = preview;
        msgAt = System.nanoTime();
    }

    static void render(GuiGraphics g, Font f, int w, int h) {
        long now = System.nanoTime();
        int y = 6;

        ClientPhone.CallInfo call = ClientPhone.call;
        if (call != null && call.view != PhoneProto.VIEW_NONE && !PhoneCamera.active) y = callBanner(g, f, w, y, call);

        if (msgTitle != null) {
            double age = (now - msgAt) / (double) MESSAGE_NANOS;
            if (age >= 1.0) {
                msgTitle = null;
            } else {
                double slide = Ui.ease(Math.min(1.0, age * 6.0)) * (1.0 - Math.pow(Math.max(0.0, age - 0.85) / 0.15, 2.0));
                int cw = Math.min(190, Math.max(120, Math.max(f.width(msgTitle), f.width(msgText)) + 34));
                int x = (w - cw) / 2;
                int top = (int) (y - 40 + 40 * slide);
                Ui.round(g, x, top, cw, 28, 5, 0xE60B080C);
                g.fill(x + 2, top + 4, x + 4, top + 24, Fx.BLOOD);
                g.drawString(f, "✉", x + 10, top + 9, Fx.BLOOD_BRIGHT, false);
                g.drawString(f, f.plainSubstrByWidth(msgTitle, cw - 34), x + 24, top + 5, Ui.TEXT, false);
                g.drawString(f, f.plainSubstrByWidth(msgText, cw - 34), x + 24, top + 16, Ui.MUTED, false);
                y += (int) (32 * slide);
            }
        }

        Iterator<Toast> it = TOASTS.iterator();
        while (it.hasNext()) {
            Toast t = it.next();
            double age = (now - t.at) / (double) TOAST_NANOS;
            if (age >= 1.0) {
                it.remove();
                continue;
            }
            double fade = age > 0.8 ? (1.0 - age) / 0.2 : 1.0;
            int tw = f.width(t.text) + 16;
            int x = (w - tw) / 2;
            int col = t.kind == 0 ? Ui.GREEN : Fx.BLOOD_BRIGHT;
            Ui.round(g, x, y, tw, 15, 4, Ui.alpha(0xF0120C10, fade));
            g.fill(x + 1, y + 3, x + 3, y + 12, Ui.alpha(col, fade));
            g.drawString(f, t.text, x + 8, y + 4, Ui.alpha(Ui.TEXT, fade), false);
            y += 18;
        }
    }

    private static int callBanner(GuiGraphics g, Font f, int w, int y, ClientPhone.CallInfo call) {
        String who = callTitle(call);
        boolean incoming = call.view == PhoneProto.VIEW_INCOMING;
        boolean joinable = call.view == PhoneProto.VIEW_JOINABLE;
        long secs = call.answeredAt > 0 ? (System.currentTimeMillis() - call.answeredAt) / 1000 : 0;
        String line1;
        String line2;
        if (incoming) {
            line1 = Tr.get("teamrewind.phone.call.incoming_from", who);
            line2 = Tr.get("teamrewind.phone.call.hud_incoming", Keys.PHONE.getTranslatedKeyMessage().getString(),
                    Keys.PHONE_HANGUP.getTranslatedKeyMessage().getString());
        } else if (joinable) {
            line1 = Tr.get("teamrewind.phone.call.ongoing_group", who);
            line2 = Tr.get("teamrewind.phone.call.hud_joinable", Keys.PHONE.getTranslatedKeyMessage().getString());
        } else if (call.view == PhoneProto.VIEW_OUTGOING) {
            line1 = Tr.get("teamrewind.phone.call.calling", who);
            line2 = Tr.get("teamrewind.phone.call.hud_hangup", Keys.PHONE_HANGUP.getTranslatedKeyMessage().getString());
        } else {
            line1 = Tr.get("teamrewind.phone.call.in_call", who) + "  " + ClientPhone.duration(secs);
            line2 = Tr.get("teamrewind.phone.call.hud_active", Keys.PHONE.getTranslatedKeyMessage().getString(),
                    Keys.PHONE_HANGUP.getTranslatedKeyMessage().getString());
        }
        int cw = Math.min(w - 12, Math.max(150, Math.max(f.width(line1), f.width(line2)) + 36));
        int x = (w - cw) / 2;
        int ch = 30;
        float pulse = incoming ? Fx.pulse(0.9) : 0.0F;
        Ui.round(g, x, y, cw, ch, 5, 0xEC0B080C);
        Fx.border(g, x, y, x + cw, y + ch, 1, Ui.alpha(incoming ? Fx.BLOOD_BRIGHT : Fx.BLOOD_DARK, 0.5 + 0.5 * pulse));
        g.drawString(f, "☎", x + 9, y + 10, incoming ? Fx.BLOOD_BRIGHT : (joinable ? Ui.AMBER : Ui.GREEN), false);
        g.drawString(f, f.plainSubstrByWidth(line1, cw - 30), x + 24, y + 6, Ui.TEXT, false);
        g.drawString(f, f.plainSubstrByWidth(line2, cw - 30), x + 24, y + 17, Ui.MUTED, false);
        return y + ch + 4;
    }

    /** Nom affiche pour un appel : l'autre personne, ou le groupe. */
    static String callTitle(ClientPhone.CallInfo call) {
        ClientPhone.ChatInfo c = ClientPhone.chat(call.chatId);
        if (c != null) return ClientPhone.title(c);
        return ClientPhone.display(call.caller);
    }
}
