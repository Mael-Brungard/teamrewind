package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.phone.PhoneData;
import fr.teamrewind.phone.PhoneProto;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Une conversation : bulles de texte, photos, vocaux, evenements du groupe, saisie, emojis, appel. */
final class ChatPage extends PhonePage {
    private static final int BUBBLE_W = 102;
    private static final int GAP = 4;
    private static final String[] EMOJIS = {
            "☺", "☻", "♥", "♦", "♣", "♠", "★", "☆",
            "☀", "☁", "☂", "☃", "♪", "♫", "☎", "✉",
            "✂", "✔", "✖", "☠", "☢", "☣", "⚠", "☯"};

    final String chatId;
    private final TextField input = new TextField(PhoneProto.MAX_TEXT, false);
    private final Map<Long, List<String>> wrapped = new HashMap<>();
    private float fromBottom;
    private float contentH;
    private float viewH;
    private boolean tray;
    private boolean emoji;
    private boolean loadingOlder;
    private boolean sentVoice;

    ChatPage(String chatId) {
        this.chatId = chatId;
    }

    @Override
    String title() {
        return null;
    }

    @Override
    void opened(PhoneScreen s) {
        ClientPhone.sendStr(PhoneProto.C_CHAT_OPEN, chatId);
        input.onEnter = () -> sendText(s);
        s.focus = input;
        fromBottom = 0.0F;
    }

    @Override
    void closed(PhoneScreen s) {
        if (VoiceRec.isRecording()) VoiceRec.cancel();
    }

    void onLoaded(boolean older, int count) {
        if (older) loadingOlder = false;
        else fromBottom = 0.0F;
    }

    void onNew() {
        if (fromBottom < 8.0F) fromBottom = 0.0F;
    }

    private ClientPhone.ChatInfo info() {
        return ClientPhone.chat(chatId);
    }

    private void sendText(PhoneScreen s) {
        String t = input.text.trim();
        if (t.isEmpty()) return;
        ClientPhone.send(PhoneProto.C_SEND_TEXT, b -> {
            b.writeUtf(chatId, 48);
            b.writeUtf(t, PhoneProto.MAX_TEXT * 4);
        });
        input.clear();
        fromBottom = 0.0F;
        UiSound.play(ModSounds.PHONE_SEND, 0.7F, 1.0F);
    }

    private void sendVoice() {
        byte[] pcm = VoiceRec.stop();
        if (pcm.length < VoiceRec.RATE) { // moins d'une demi-seconde
            PhoneHud.toast(Tr.get("teamrewind.phone.voice.too_short"), 1);
            return;
        }
        ClientPhone.uploadVoice(chatId, pcm);
        fromBottom = 0.0F;
    }

    // ------------------------------------------------------------------ textes des evenements

    private static String arg(String[] p, int i) {
        return i < p.length ? p[i] : "";
    }

    static String systemText(String raw) {
        String[] p = raw.split("\\|", -1);
        switch (arg(p, 0)) {
            case "created":
                return Tr.get("teamrewind.phone.sys.created", ClientPhone.display(arg(p, 1)));
            case "added":
                return Tr.get("teamrewind.phone.sys.added", ClientPhone.display(arg(p, 2)), ClientPhone.display(arg(p, 1)));
            case "removed":
                return Tr.get("teamrewind.phone.sys.removed", ClientPhone.display(arg(p, 2)), ClientPhone.display(arg(p, 1)));
            case "left":
                return Tr.get("teamrewind.phone.sys.left", ClientPhone.display(arg(p, 1)));
            case "renamed":
                return Tr.get("teamrewind.phone.sys.renamed", ClientPhone.display(arg(p, 2)), arg(p, 1));
            case "call.missed": {
                String caller = arg(p, 1);
                return caller.equals(ClientPhone.number) ? Tr.get("teamrewind.phone.sys.call_unanswered")
                        : Tr.get("teamrewind.phone.sys.call_missed", ClientPhone.display(caller));
            }
            case "call.ended": {
                long secs = 0;
                try {
                    secs = Long.parseLong(arg(p, 1));
                } catch (NumberFormatException ignored) {
                    // duree inconnue
                }
                return Tr.get("teamrewind.phone.sys.call_ended", ClientPhone.duration(secs));
            }
            default:
                return raw;
        }
    }

    // ------------------------------------------------------------------ mise en page

    private List<String> lines(Font f, ClientPhone.MsgInfo m) {
        return wrapped.computeIfAbsent(m.id, k -> PhoneUi.wrap(f, m.kind == PhoneData.KIND_SYSTEM ? systemText(m.text) : m.text,
                m.kind == PhoneData.KIND_SYSTEM ? PhoneScreen.PW - 24 : BUBBLE_W - 8));
    }

    private int[] imageSize(ClientPhone.MsgInfo m) {
        int[] sz = PhoneTex.size(m.ref);
        if (sz[0] <= 0) return new int[] {BUBBLE_W - 8, 54};
        float k = Math.min((BUBBLE_W - 8) / (float) sz[0], 72.0F / sz[1]);
        return new int[] {Math.max(16, Math.round(sz[0] * k)), Math.max(16, Math.round(sz[1] * k))};
    }

    private boolean showName(ClientPhone.ChatInfo c, List<ClientPhone.MsgInfo> list, int i) {
        ClientPhone.MsgInfo m = list.get(i);
        if (c == null || !c.group || m.from.equals(ClientPhone.number) || m.kind == PhoneData.KIND_SYSTEM) return false;
        if (i == 0) return true;
        ClientPhone.MsgInfo prev = list.get(i - 1);
        return !prev.from.equals(m.from) || prev.kind == PhoneData.KIND_SYSTEM;
    }

    private int heightOf(Font f, ClientPhone.MsgInfo m, boolean name) {
        int extra = name ? 10 : 0;
        return switch (m.kind) {
            case PhoneData.KIND_SYSTEM -> lines(f, m).size() * 10 + 2;
            case PhoneData.KIND_IMAGE -> imageSize(m)[1] + 8 + extra;
            case PhoneData.KIND_VOICE -> 24 + extra;
            default -> lines(f, m).size() * 10 + 6 + extra;
        };
    }

    // ------------------------------------------------------------------ dessin

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        Font f = s.font();
        int w = PhoneScreen.PW;
        ClientPhone.ChatInfo c = info();
        String title = c != null ? ClientPhone.title(c) : "…";
        boolean group = c != null && c.group;

        // en-tete
        s.header(g, mx, my, "", -1, null);
        String seed = group ? chatId : (c != null ? ClientPhone.otherOf(c) : chatId);
        PhoneUi.avatar(g, f, 5, 3, 16, seed, title, !group && c != null && ClientPhone.online.contains(ClientPhone.otherOf(c)));
        g.drawString(f, f.plainSubstrByWidth(title, w - (group ? 100 : 74)), 26, 7, Ui.TEXT, false);
        int rx = w - 26;
        if (ClientPhone.feature(PhoneProto.F_CALLS) && c != null) {
            final String target = group ? chatId : ClientPhone.otherOf(c);
            s.iconButton(g, mx, my, rx, 3, 22, 16, PhoneUi.PHONE, 0xFF1F4A2A, () -> ClientPhone.sendStr(PhoneProto.C_CALL_START, target));
            rx -= 26;
        }
        if (group) {
            s.iconButton(g, mx, my, rx, 3, 22, 16, PhoneUi.INFO, PhoneUi.PANEL2, () -> s.push(new GroupInfoPage(chatId)));
            s.hit(0, 0, rx - 2, 22, () -> s.push(new GroupInfoPage(chatId)));
        }

        // zones
        boolean rec = VoiceRec.isRecording();
        int barY = PhoneScreen.PH - 24;
        int trayH = emoji ? 46 : tray ? 24 : 0;
        int top = 22;
        int bottom = barY - trayH;
        viewH = bottom - top;

        drawMessages(s, g, f, mx, my, c, top, bottom);
        if (trayH > 0) drawTray(s, g, f, mx, my, barY - trayH, trayH);
        drawBar(s, g, f, mx, my, barY, rec);
    }

    private void drawMessages(PhoneScreen s, GuiGraphics g, Font f, int mx, int my, ClientPhone.ChatInfo c, int top, int bottom) {
        int w = PhoneScreen.PW;
        List<ClientPhone.MsgInfo> list = ClientPhone.history.get(chatId);
        if (list == null) {
            g.drawCenteredString(f, "…", w / 2, top + 30, PhoneUi.DIM);
            return;
        }
        if (list.isEmpty()) {
            g.drawCenteredString(f, Tr.get("teamrewind.phone.chat.empty"), w / 2, top + 40, PhoneUi.DIM);
            return;
        }
        int n = list.size();
        int[] heights = new int[n];
        boolean[] names = new boolean[n];
        int total = 4;
        for (int i = 0; i < n; i++) {
            names[i] = showName(c, list, i);
            heights[i] = heightOf(f, list.get(i), names[i]);
            total += heights[i] + GAP;
        }
        contentH = total;
        float maxScroll = Math.max(0.0F, contentH - viewH);
        fromBottom = Math.max(0.0F, Math.min(maxScroll, fromBottom));
        if (maxScroll > 0 && fromBottom >= maxScroll - 2 && !loadingOlder && ClientPhone.olderAvailable.contains(chatId)) {
            loadingOlder = true;
            final long firstId = list.get(0).id;
            ClientPhone.send(PhoneProto.C_CHAT_OLDER, b -> {
                b.writeUtf(chatId, 48);
                b.writeLong(firstId);
            });
        }
        float y0 = contentH < viewH ? top + viewH - contentH : top - (contentH - viewH) + fromBottom;
        s.clip(g, 0, top, w, bottom - top);
        float y = y0 + 4;
        for (int i = 0; i < n; i++) {
            int h = heights[i];
            int iy = Math.round(y);
            y += h + GAP;
            if (iy + h < top || iy > bottom) continue;
            drawMessage(s, g, f, mx, my, list.get(i), names[i], iy, h, top, bottom);
        }
        s.unclip(g);
        if (maxScroll > 0) {
            int track = bottom - top;
            int hh = Math.max(10, (int) (track * (viewH / contentH)));
            int hy = (int) ((track - hh) * (1.0F - fromBottom / maxScroll));
            g.fill(w - 2, top + hy, w - 1, top + hy + hh, 0xFF4A3A44);
        }
    }

    private void drawMessage(PhoneScreen s, GuiGraphics g, Font f, int mx, int my, ClientPhone.MsgInfo m, boolean name, int y, int h, int top, int bottom) {
        int w = PhoneScreen.PW;
        if (m.kind == PhoneData.KIND_SYSTEM) {
            List<String> ls = lines(f, m);
            for (int i = 0; i < ls.size(); i++) g.drawCenteredString(f, ls.get(i), w / 2, y + i * 10 + 1, PhoneUi.DIM);
            return;
        }
        boolean mine = m.from.equals(ClientPhone.number);
        int bw;
        switch (m.kind) {
            case PhoneData.KIND_IMAGE -> bw = imageSize(m)[0] + 8;
            case PhoneData.KIND_VOICE -> bw = BUBBLE_W - 8;
            default -> {
                int widest = 0;
                for (String l : lines(f, m)) widest = Math.max(widest, f.width(l));
                bw = Math.max(24, widest + 8);
            }
        }
        if (name) bw = Math.max(bw, Math.min(BUBBLE_W, f.width(ClientPhone.display(m.from)) + 8));
        int x = mine ? w - 8 - bw : 6;
        Ui.round(g, x, y, bw, h, 5, mine ? PhoneUi.BUBBLE_ME : PhoneUi.BUBBLE_THEM);
        int cy = y + 3;
        if (name) {
            g.drawString(f, f.plainSubstrByWidth(ClientPhone.display(m.from), bw - 6), x + 4, cy, PhoneUi.hue(m.from) | 0xFF808080, false);
            cy += 10;
        }
        // l'heure, a l'exterieur de la bulle
        String t = ClientPhone.clock(m.time);
        g.drawString(f, t, mine ? x - 4 - f.width(t) : x + bw + 4, y + h - 10, 0xFF4F4756, false);

        switch (m.kind) {
            case PhoneData.KIND_IMAGE -> {
                int[] sz = imageSize(m);
                ResourceLocation rl = PhoneTex.get(m.ref);
                if (rl != null) {
                    int[] real = PhoneTex.size(m.ref);
                    g.blit(rl, x + 4, cy + 1, sz[0], sz[1], 0.0F, 0.0F, real[0], real[1], real[0], real[1]);
                } else {
                    g.fill(x + 4, cy + 1, x + 4 + sz[0], cy + 1 + sz[1], 0xFF120D11);
                    g.drawCenteredString(f, PhoneTex.failed(m.ref) ? "?" : "…", x + 4 + sz[0] / 2, cy + 1 + sz[1] / 2 - 4, PhoneUi.DIM);
                }
                final long photo = m.ref;
                s.hit(x + 4, cy + 1, sz[0], sz[1], () -> s.push(new PhotoPage(photo, false)));
            }
            case PhoneData.KIND_VOICE -> {
                boolean playing = VoiceRec.isPlaying(m.ref);
                int bx = x + 4;
                Ui.round(g, bx, cy + 2, 16, 16, 8, playing ? Fx.BLOOD_BRIGHT : 0xFF3A2A33);
                if (VoiceRec.isLoading(m.ref)) g.drawCenteredString(f, "…", bx + 8, cy + 6, 0xFFF2EDE0);
                else PhoneUi.icon(g, f, playing ? PhoneUi.PAUSE : PhoneUi.PLAY, bx + 8, cy + 10, 0xFFF2EDE0, 0xFF3A2A33);
                int trackX = bx + 22;
                int trackW = bw - 26 - f.width(ClientPhone.duration(m.dur)) - 4;
                g.fill(trackX, cy + 9, trackX + Math.max(8, trackW), cy + 11, 0xFF55404B);
                if (playing && m.dur > 0) {
                    float frac = Math.min(1.0F, VoiceRec.position(m.ref) / m.dur);
                    g.fill(trackX, cy + 9, trackX + (int) (Math.max(8, trackW) * frac), cy + 11, Fx.BLOOD_BRIGHT);
                }
                g.drawString(f, ClientPhone.duration(m.dur), x + bw - 4 - f.width(ClientPhone.duration(m.dur)), cy + 6, Ui.MUTED, false);
                final long id = m.ref;
                s.hit(x, y, bw, h, () -> VoiceRec.toggle(id));
            }
            default -> {
                List<String> ls = lines(f, m);
                for (int i = 0; i < ls.size(); i++) g.drawString(f, ls.get(i), x + 4, cy + i * 10, mine ? 0xFFF6E9E4 : Ui.TEXT, false);
            }
        }
        // supprimer son propre message : petite croix quand on survole la bulle
        if (mine && Ui.in(mx, my, x - 12, y - 3, bw + 12, h + 3) && my >= top && my < bottom) {
            Ui.round(g, x - 9, y - 3, 10, 10, 5, 0xFF2A1A20);
            g.drawString(f, "x", x - 6, y - 2, Fx.BLOOD_BRIGHT, false);
            final long id = m.id;
            s.hit(x - 9, y - 3, 10, 10, () -> s.confirm(Tr.get("teamrewind.phone.chat.delete_ask"), () -> ClientPhone.send(PhoneProto.C_MSG_DEL, b -> {
                b.writeUtf(chatId, 48);
                b.writeLong(id);
            })));
        }
    }

    private void drawTray(PhoneScreen s, GuiGraphics g, Font f, int mx, int my, int y, int h) {
        int w = PhoneScreen.PW;
        g.fill(0, y, w, y + h, 0xFF120C11);
        g.fill(0, y, w, y + 1, PhoneUi.LINE);
        if (emoji) {
            for (int i = 0; i < EMOJIS.length; i++) {
                int x = 6 + (i % 8) * 17;
                int cy = y + 3 + (i / 8) * 14;
                boolean over = Ui.in(mx, my, x, cy, 16, 14);
                if (over) Ui.round(g, x, cy, 16, 14, 3, PhoneUi.PANEL2);
                g.drawCenteredString(f, EMOJIS[i], x + 8, cy + 3, over ? 0xFFFFF4E8 : Ui.TEXT);
                final String e = EMOJIS[i];
                s.fieldHit(x, cy, 16, 14, () -> {
                    input.insert(e);
                    s.focus = input;
                });
            }
            return;
        }
        int x = 6;
        s.iconButton(g, mx, my, x, y + 3, 34, 18, PhoneUi.EMOJI, PhoneUi.PANEL2, () -> emoji = true);
        x += 38;
        if (ClientPhone.feature(PhoneProto.F_PHOTOS)) {
            s.iconButton(g, mx, my, x, y + 3, 34, 18, PhoneUi.GALLERY, PhoneUi.PANEL2, () -> s.push(new GalleryPage(chatId, 0L)));
        }
    }

    private void drawBar(PhoneScreen s, GuiGraphics g, Font f, int mx, int my, int y, boolean rec) {
        int w = PhoneScreen.PW;
        g.fill(0, y, w, PhoneScreen.PH, 0xFF0F0A0E);
        g.fill(0, y, w, y + 1, PhoneUi.LINE);
        if (rec) {
            if (VoiceRec.isFull() && !sentVoice) {
                sentVoice = true;
                sendVoice();
                return;
            }
            s.iconButton(g, mx, my, 4, y + 3, 20, 18, PhoneUi.CLOSE, 0xFF3A1A20, VoiceRec::cancel);
            boolean on = (System.currentTimeMillis() / 500) % 2 == 0;
            Ui.round(g, 28, y + 3, w - 60, 18, 4, PhoneUi.PANEL);
            if (on) g.fill(34, y + 10, 40, y + 16, Fx.BLOOD_BRIGHT);
            g.drawString(f, ClientPhone.duration((long) VoiceRec.seconds()) + " / " + ClientPhone.duration(ClientPhone.voiceMax), 46, y + 8, Ui.TEXT, false);
            int lvl = (int) (VoiceRec.level() * 28);
            g.fill(w - 34 - 28, y + 17, w - 34, y + 19, 0xFF3A2A33);
            g.fill(w - 34 - 28, y + 17, w - 34 - 28 + lvl, y + 19, Ui.GREEN);
            s.iconButton(g, mx, my, w - 28, y + 3, 24, 18, PhoneUi.SEND, 0xFF1F4A2A, this::sendVoice);
            return;
        }
        sentVoice = false;
        s.iconButton(g, mx, my, 4, y + 3, 20, 18, PhoneUi.PLUS, tray ? Fx.BLOOD : PhoneUi.PANEL2, () -> {
            tray = !tray;
            emoji = false;
        });
        s.field(g, mx, my, 28, y + 3, w - 60, 18, input, Tr.get("teamrewind.phone.chat.hint"));
        boolean blank = input.text.isBlank();
        if (blank && ClientPhone.feature(PhoneProto.F_VOICE_MSG)) {
            s.iconButton(g, mx, my, w - 28, y + 3, 24, 18, PhoneUi.MIC, PhoneUi.PANEL2, () -> {
                if (!VoiceRec.start()) PhoneHud.toast(Tr.get("teamrewind.phone.voice.no_mic"), 1);
            });
        } else {
            s.iconButton(g, mx, my, w - 28, y + 3, 24, 18, PhoneUi.SEND, blank ? PhoneUi.PANEL2 : Fx.BLOOD, () -> sendText(s));
        }
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        fromBottom += (float) delta * 18.0F;
        return true;
    }

    @Override
    void refresh(PhoneScreen s) {
        wrapped.clear();
    }
}
