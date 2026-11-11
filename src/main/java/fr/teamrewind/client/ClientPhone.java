package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.phone.PhonePackets;
import fr.teamrewind.phone.PhoneProto;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

/**
 * L'etat du telephone cote client (recu du serveur) et la lecture des paquets. L'ecran ({@link PhoneScreen}) ne fait que
 * dessiner cet etat et envoyer des demandes au serveur.
 */
public final class ClientPhone {
    private ClientPhone() {}

    public static final class Contact {
        String number = "";
        String alias = "";
        boolean fav;
    }

    public static final class ChatInfo {
        String id = "";
        boolean group;
        String name = "";
        String creator = "";
        List<String> members = new ArrayList<>();
        List<String> admins = new ArrayList<>();
        long lastTime;
        int unread;
        int lastKind = -1;
        String lastFrom = "";
        String lastText = "";
    }

    public static final class MsgInfo {
        long id;
        String from = "";
        long time;
        int kind;
        String text = "";
        long ref;
        int dur;
    }

    public static final class PhotoInfo {
        long id;
        long time;
        int w;
        int h;
        boolean fav;
    }

    public static final class CallInfo {
        long id;
        String chatId = "";
        boolean group;
        int view;
        int mode;
        long answeredAt;
        String caller = "";
        final Map<String, Integer> parts = new LinkedHashMap<>();
    }

    private static final Set<String> GOOD_TOASTS = Set.of("contact.added", "contact.added_you", "pin.set", "pin.removed", "group.created", "group.contacts_added");

    static boolean ready;
    static String number = "";
    static String name = "";
    static boolean hasPin;
    static boolean locked;
    static int features;
    static int voiceMax = 20;
    static int photoMaxKb = 300;
    static int groupMax = 12;
    static final List<Contact> contacts = new ArrayList<>();
    static final Map<String, String> names = new HashMap<>();
    static final Set<String> online = new HashSet<>();
    static final List<ChatInfo> chats = new ArrayList<>();
    static final Map<String, List<MsgInfo>> history = new HashMap<>();
    static final Set<String> olderAvailable = new HashSet<>();
    static final List<PhotoInfo> photos = new ArrayList<>();
    @Nullable
    static CallInfo call;
    static long callSince;

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM").withZone(ZoneId.systemDefault());

    static void reset() {
        ready = false;
        locked = false;
        contacts.clear();
        names.clear();
        online.clear();
        chats.clear();
        history.clear();
        olderAvailable.clear();
        photos.clear();
        call = null;
        PhoneTex.clear();
        VoiceRec.reset();
        PhoneAudio.update();
        PhoneHud.clear();
        PhoneCamera.stop();
    }

    // ------------------------------------------------------------------ envoi

    static void send(int op, Consumer<FriendlyByteBuf> body) {
        Net.CHANNEL.sendToServer(new PhonePackets.ToServer(op, PhoneProto.write(body)));
    }

    static void send(int op) {
        send(op, b -> { });
    }

    static void sendLong(int op, long v) {
        send(op, b -> b.writeLong(v));
    }

    static void sendStr(int op, String s) {
        send(op, b -> b.writeUtf(s, 48));
    }

    static void sendBytes(int op, byte[] data, int off, int len) {
        byte[] part = java.util.Arrays.copyOfRange(data, off, off + len);
        send(op, b -> b.writeByteArray(part));
    }

    static void requestOpen() {
        send(PhoneProto.C_OPEN);
    }

    /** Photo prise par l'appareil : envoyee au serveur en morceaux. */
    static void uploadPhoto(byte[] png, int w, int h) {
        send(PhoneProto.C_PHOTO_BEGIN, b -> {
            b.writeVarInt(png.length);
            b.writeVarInt(w);
            b.writeVarInt(h);
        });
        for (int off = 0; off < png.length; off += PhoneProto.CHUNK) {
            sendBytes(PhoneProto.C_PHOTO_CHUNK, png, off, Math.min(PhoneProto.CHUNK, png.length - off));
        }
        send(PhoneProto.C_PHOTO_END);
    }

    /** Message vocal enregistre : envoye au serveur en morceaux. */
    static void uploadVoice(String chatId, byte[] pcm) {
        send(PhoneProto.C_VOICE_BEGIN, b -> {
            b.writeUtf(chatId, 48);
            b.writeVarInt(pcm.length);
        });
        for (int off = 0; off < pcm.length; off += PhoneProto.CHUNK) {
            sendBytes(PhoneProto.C_VOICE_CHUNK, pcm, off, Math.min(PhoneProto.CHUNK, pcm.length - off));
        }
        send(PhoneProto.C_VOICE_END);
    }

    // ------------------------------------------------------------------ noms et listes

    static String pretty(String n) {
        return n != null && n.length() == 7 ? n.substring(0, 3) + "-" + n.substring(3) : String.valueOf(n);
    }

    @Nullable
    static Contact contact(String num) {
        for (Contact c : contacts) if (c.number.equals(num)) return c;
        return null;
    }

    static String display(String num) {
        if (num == null || num.isEmpty()) return "?";
        if (num.equals(number)) return Tr.get("teamrewind.phone.me");
        Contact c = contact(num);
        if (c != null && !c.alias.isEmpty()) return c.alias;
        String n = names.get(num);
        if (n != null && !n.isEmpty()) return n;
        return pretty(num);
    }

    @Nullable
    static ChatInfo chat(String id) {
        for (ChatInfo c : chats) if (c.id.equals(id)) return c;
        return null;
    }

    /** Identifiant de la conversation privee avec ce numero (le meme calcul que le serveur). */
    static String dmId(String other) {
        return number.compareTo(other) <= 0 ? "dm:" + number + ":" + other : "dm:" + other + ":" + number;
    }

    static String otherOf(ChatInfo c) {
        for (String m : c.members) if (!m.equals(number)) return m;
        return number;
    }

    static String title(ChatInfo c) {
        return c.group ? (c.name.isEmpty() ? Tr.get("teamrewind.phone.group") : c.name) : display(otherOf(c));
    }

    static int totalUnread() {
        int n = 0;
        for (ChatInfo c : chats) n += c.unread;
        return n;
    }

    static boolean feature(int flag) {
        return (features & flag) != 0;
    }

    static String clock(long epochMs) {
        long age = System.currentTimeMillis() - epochMs;
        return (age < 20L * 3600_000L ? HOUR : DAY).format(Instant.ofEpochMilli(epochMs));
    }

    static String nowClock() {
        return HOUR.format(Instant.now());
    }

    static String duration(long secs) {
        secs = Math.max(0, secs);
        return String.format(java.util.Locale.ROOT, "%d:%02d", secs / 60, secs % 60);
    }

    @Nullable
    static String viewingChat() {
        return Minecraft.getInstance().screen instanceof PhoneScreen ps ? ps.openChatId() : null;
    }

    // ------------------------------------------------------------------ reception

    public static void onPacket(int op, byte[] data) {
        FriendlyByteBuf in = PhoneProto.read(data);
        try {
            switch (op) {
                case PhoneProto.S_SNAP -> onSnap(in);
                case PhoneProto.S_CHAT -> onChat(in, false);
                case PhoneProto.S_CHAT_MORE -> onChat(in, true);
                case PhoneProto.S_MSG -> onMsg(in);
                case PhoneProto.S_MSG_GONE -> {
                    String chatId = in.readUtf(48);
                    long id = in.readLong();
                    List<MsgInfo> list = history.get(chatId);
                    if (list != null) list.removeIf(m -> m.id == id);
                    PhoneScreen.refresh();
                }
                case PhoneProto.S_PHOTO_DATA -> PhoneTex.onData(in);
                case PhoneProto.S_VOICE_DATA -> VoiceRec.onData(in);
                case PhoneProto.S_CALL -> onCall(in);
                case PhoneProto.S_TOAST -> {
                    String key = in.readUtf(64);
                    int n = in.readVarInt();
                    Object[] args = new Object[Math.min(n, 4)];
                    for (int i = 0; i < n; i++) {
                        String a = in.readUtf(64);
                        if (i < args.length) args[i] = a;
                    }
                    PhoneHud.toast(Tr.t("teamrewind.phone.toast." + key, args).getString(), GOOD_TOASTS.contains(key) ? 0 : 1);
                }
                case PhoneProto.S_PRESENCE -> {
                    online.clear();
                    online.addAll(readStrings(in, 400));
                    PhoneScreen.refresh();
                }
                case PhoneProto.S_PHOTO_SAVED -> {
                    in.readLong();
                    PhoneCamera.onSaved();
                }
                case PhoneProto.S_VOICE_SENT -> UiSound.play(ModSounds.PHONE_SEND, 0.8F, 1.0F);
                default -> { }
            }
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : paquet {} illisible : {}", op, ex.toString());
        } finally {
            in.release();
        }
    }

    private static List<String> readStrings(FriendlyByteBuf in, int max) {
        int n = in.readVarInt();
        if (n < 0 || n > max) throw new IllegalArgumentException("liste trop longue");
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(in.readUtf(64));
        return out;
    }

    private static MsgInfo readMsg(FriendlyByteBuf in) {
        MsgInfo m = new MsgInfo();
        m.id = in.readLong();
        m.from = in.readUtf(16);
        m.time = in.readLong();
        m.kind = in.readByte();
        m.text = in.readUtf(400);
        m.ref = in.readLong();
        m.dur = in.readVarInt();
        return m;
    }

    private static void onSnap(FriendlyByteBuf in) {
        boolean open = in.readBoolean();
        boolean lock = in.readBoolean();
        number = in.readUtf(16);
        name = in.readUtf(32);
        hasPin = in.readBoolean();
        features = in.readVarInt();
        voiceMax = in.readVarInt();
        photoMaxKb = in.readVarInt();
        groupMax = in.readVarInt();
        locked = lock;
        ready = true;
        if (!lock) {
            contacts.clear();
            int nc = in.readVarInt();
            for (int i = 0; i < nc; i++) {
                Contact c = new Contact();
                c.number = in.readUtf(16);
                c.alias = in.readUtf(32);
                c.fav = in.readBoolean();
                contacts.add(c);
            }
            names.clear();
            int nn = in.readVarInt();
            for (int i = 0; i < nn; i++) names.put(in.readUtf(16), in.readUtf(32));
            online.clear();
            online.addAll(readStrings(in, 400));
            chats.clear();
            int nch = in.readVarInt();
            for (int i = 0; i < nch; i++) {
                ChatInfo c = new ChatInfo();
                c.id = in.readUtf(48);
                c.group = in.readBoolean();
                c.name = in.readUtf(48);
                c.creator = in.readUtf(16);
                c.members = readStrings(in, 60);
                c.admins = readStrings(in, 60);
                c.lastTime = in.readLong();
                c.unread = in.readVarInt();
                c.lastKind = in.readByte();
                c.lastFrom = in.readUtf(16);
                c.lastText = in.readUtf(64);
                chats.add(c);
            }
            photos.clear();
            int np = in.readVarInt();
            for (int i = 0; i < np; i++) {
                PhotoInfo p = new PhotoInfo();
                p.id = in.readLong();
                p.time = in.readLong();
                p.w = in.readVarInt();
                p.h = in.readVarInt();
                p.fav = in.readBoolean();
                photos.add(p);
            }
        }
        PhoneScreen.onSnapshot(open);
    }

    private static void onChat(FriendlyByteBuf in, boolean older) {
        String id = in.readUtf(48);
        boolean more = in.readBoolean();
        int n = in.readVarInt();
        List<MsgInfo> page = new ArrayList<>(n);
        for (int i = 0; i < n; i++) page.add(readMsg(in));
        if (older) {
            List<MsgInfo> cur = history.computeIfAbsent(id, k -> new ArrayList<>());
            cur.addAll(0, page);
        } else {
            history.put(id, page);
        }
        if (more) olderAvailable.add(id);
        else olderAvailable.remove(id);
        ChatInfo c = chat(id);
        if (c != null && !older) c.unread = 0;
        PhoneScreen.onChatLoaded(id, older, n);
    }

    private static void onMsg(FriendlyByteBuf in) {
        String chatId = in.readUtf(48);
        MsgInfo m = readMsg(in);
        boolean ping = in.readBoolean();
        List<MsgInfo> list = history.get(chatId);
        if (list != null) list.add(m);
        ChatInfo c = chat(chatId);
        if (c != null) {
            c.lastTime = m.time;
            c.lastKind = m.kind;
            c.lastFrom = m.from;
            c.lastText = m.text.length() > 60 ? m.text.substring(0, 60) : m.text;
            chats.remove(c);
            chats.add(0, c); // la conversation remonte en tete
        } else {
            requestOpen(); // conversation inconnue (creee par quelqu'un d'autre) : on redemande l'etat complet en silence
            send(PhoneProto.C_CHAT_OPEN, b -> b.writeUtf(chatId, 48));
        }
        boolean watching = chatId.equals(viewingChat());
        if (ping) {
            if (watching) {
                sendStr(PhoneProto.C_CHAT_READ, chatId);
                UiSound.play(ModSounds.PHONE_KEY, 0.5F, 1.2F);
            } else {
                if (c != null) c.unread++;
                String who = display(m.from);
                String preview = switch (m.kind) {
                    case 1 -> Tr.get("teamrewind.phone.preview.photo");
                    case 2 -> Tr.get("teamrewind.phone.preview.voice");
                    default -> m.text;
                };
                PhoneHud.message(c != null && c.group ? Tr.get("teamrewind.phone.notif.group", who, title(c)) : who, preview);
                UiSound.play(ModSounds.PHONE_NOTIFY, 0.9F, 1.0F);
            }
        }
        PhoneScreen.onNewMessage(chatId);
    }

    private static void onCall(FriendlyByteBuf in) {
        long id = in.readLong();
        CallInfo old = call;
        if (id == 0) {
            call = null;
        } else {
            CallInfo c = new CallInfo();
            c.id = id;
            c.chatId = in.readUtf(48);
            c.group = in.readBoolean();
            c.view = in.readByte();
            c.mode = in.readByte();
            c.answeredAt = in.readLong();
            c.caller = in.readUtf(16);
            int n = in.readVarInt();
            for (int i = 0; i < n; i++) c.parts.put(in.readUtf(16), (int) in.readByte());
            call = c;
        }
        if (old == null || call == null || old.id != call.id || old.view != call.view) callSince = System.nanoTime();
        if (old != null && call == null) UiSound.play(ModSounds.PHONE_HANGUP, 0.9F, 1.0F);
        else if (old != null && call != null && old.view != call.view && call.view == PhoneProto.VIEW_ACTIVE) {
            UiSound.play(ModSounds.PHONE_PICKUP, 0.9F, 1.0F);
        }
        PhoneAudio.update();
        PhoneScreen.onCallChanged(old);
    }
}
