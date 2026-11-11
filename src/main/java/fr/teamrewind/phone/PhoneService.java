package fr.teamrewind.phone;

import fr.teamrewind.Config;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.net.Net;
import fr.teamrewind.phone.PhoneData.Account;
import fr.teamrewind.phone.PhoneData.Chat;
import fr.teamrewind.phone.PhoneData.Contact;
import fr.teamrewind.phone.PhoneData.Msg;
import fr.teamrewind.phone.PhoneData.Photo;
import fr.teamrewind.phone.PhoneData.Voice;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Le telephone Team Rewind, cote serveur : comptes (un numero fixe par joueur), contacts, conversations, groupes,
 * photos, messages vocaux et appels. Tout est stocke par {@link PhoneStore}, hors du monde.
 */
public final class PhoneService {
    private PhoneService() {}

    private static MinecraftServer server;
    private static PhoneStore store;

    private static final Map<UUID, Upload> PHOTO_UP = new HashMap<>();
    private static final Map<UUID, Upload> VOICE_UP = new HashMap<>();
    private static final Set<UUID> UNLOCKED = new HashSet<>();
    private static final Map<UUID, Integer> LAST_SEND = new HashMap<>();
    private static final int MAX_CONTACTS = 100;
    /** Nombre de controles consecutifs (toutes les 2 s) ou le joueur n'a pas son telephone. */
    private static final Map<UUID, Integer> MISSING = new HashMap<>();
    /** Au bout de 5 controles (10 s), le telephone est rendu : le temps de le deplacer dans l'inventaire sans en recevoir un second. */
    private static final int GIVE_BACK_AFTER = 5;

    private static final class Upload {
        final String chatId;
        final int total;
        final int w;
        final int h;
        final ByteArrayOutputStream buf = new ByteArrayOutputStream();

        Upload(String chatId, int total, int w, int h) {
            this.chatId = chatId;
            this.total = total;
            this.w = w;
            this.h = h;
        }
    }

    // ------------------------------------------------------------------ cycle de vie

    /** Le telephone Team Rewind est actif (et pas le pont vers CrazyPhone). */
    public static boolean active() {
        return Config.PHONE_ENABLED.get() && !Config.PHONE_LEGACY.get();
    }

    @Nullable
    public static PhoneStore store() {
        return store;
    }

    public static void onServerStarting(MinecraftServer srv) {
        server = srv;
        PHOTO_UP.clear();
        VOICE_UP.clear();
        UNLOCKED.clear();
        LAST_SEND.clear();
        MISSING.clear();
        store = new PhoneStore(srv.getServerDirectory().toPath());
        store.load();
        CallManager.reset();
        TeamRewind.LOGGER.info("[Team Rewind] Telephone : {} comptes, voix {}.", store.accounts().size(),
                CallManager.voiceAvailable() ? "Simple Voice Chat" : "indisponible (Simple Voice Chat absent)");
    }

    public static void onServerStopping() {
        CallManager.endAll();
        if (store != null) store.save();
        PHOTO_UP.clear();
        VOICE_UP.clear();
        UNLOCKED.clear();
    }

    public static void onServerStopped() {
        server = null;
        store = null;
    }

    public static void onLogin(ServerPlayer p) {
        if (server == null || store == null || !active() || p instanceof FakePlayer) return;
        Account a = store.ensure(p.getUUID(), p.getGameProfile().getName());
        UNLOCKED.remove(p.getUUID());
        broadcastPresence(null);
        sendSnap(p, false);
        CallManager.onLogin(p, a);
    }

    public static void onLogout(ServerPlayer p) {
        if (store == null) return;
        UNLOCKED.remove(p.getUUID());
        PHOTO_UP.remove(p.getUUID());
        VOICE_UP.remove(p.getUUID());
        LAST_SEND.remove(p.getUUID());
        MISSING.remove(p.getUUID());
        CallManager.onLogout(p);
        broadcastPresence(p.getUUID());
    }

    /** Appele a chaque tick serveur (toutes les phases). {@code playing} : la run est en cours (rendre les telephones perdus). */
    public static void tick(MinecraftServer srv, boolean playing) {
        if (store == null || !active()) return;
        int t = srv.getTickCount();
        CallManager.tick(srv);
        if (t % 200 == 0) store.saveIfDirty();
        if (playing && t % 40 == 7 && Config.PHONE_REQUIRED.get()) {
            for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
                if (p instanceof FakePlayer || p.isSpectator()) continue;
                if (hasPhone(p)) {
                    MISSING.remove(p.getUUID());
                } else if (MISSING.merge(p.getUUID(), 1, Integer::sum) >= GIVE_BACK_AFTER) {
                    MISSING.remove(p.getUUID());
                    giveBack(p);
                }
            }
        }
    }

    // ------------------------------------------------------------------ objet

    @Nullable
    public static Account accountOf(ServerPlayer p) {
        return store == null ? null : store.account(p.getUUID());
    }

    public static boolean hasPhone(ServerPlayer p) {
        ItemStack carried = p.containerMenu == null ? ItemStack.EMPTY : p.containerMenu.getCarried();
        if (carried.getItem() instanceof PhoneItem && PhoneItem.usableBy(carried, p)) return true; // en main dans l'inventaire
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof PhoneItem && PhoneItem.usableBy(s, p)) return true;
        }
        return false;
    }

    /** Donne un telephone neuf au joueur (le sien : meme numero). Faux si le compte est introuvable. */
    public static boolean giveBack(ServerPlayer p) {
        if (store == null) return false;
        Account a = store.ensure(p.getUUID(), p.getGameProfile().getName());
        ItemStack stack = new ItemStack(ModItems.PHONE.get());
        PhoneItem.bind(stack, a);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        p.displayClientMessage(Component.translatable("teamrewind.phone.handed", PhoneItem.pretty(a.number)), true);
        return true;
    }

    /** Clic droit avec le telephone (ou touche) : ouvre l'ecran. */
    public static void open(ServerPlayer p) {
        if (store == null || !active()) {
            p.displayClientMessage(Component.translatable("teamrewind.phone.disabled"), true);
            return;
        }
        Account a = store.ensure(p.getUUID(), p.getGameProfile().getName());
        sendSnap(p, true);
        CallManager.sendView(p, a);
    }

    // ------------------------------------------------------------------ envoi

    public static void send(ServerPlayer p, int op, Consumer<FriendlyByteBuf> body) {
        byte[] data = PhoneProto.write(body);
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new PhonePackets.ToClient(op, data));
    }

    public static void toast(ServerPlayer p, String key, String... args) {
        send(p, PhoneProto.S_TOAST, b -> {
            b.writeUtf(key, 64);
            b.writeVarInt(args.length);
            for (String a : args) b.writeUtf(a == null ? "" : a, 64);
        });
    }

    @Nullable
    public static ServerPlayer playerOf(@Nullable Account a) {
        if (a == null || server == null) return null;
        try {
            return server.getPlayerList().getPlayer(UUID.fromString(a.uuid));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    @Nullable
    public static ServerPlayer playerOf(String number) {
        return store == null ? null : playerOf(store.byNumber(number));
    }

    static boolean isOnline(Account a) {
        return playerOf(a) != null;
    }

    private static void broadcastPresence(@Nullable UUID except) {
        if (server == null || store == null) return;
        List<String> online = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getUUID().equals(except)) continue;
            Account a = store.account(p.getUUID());
            if (a != null) online.add(a.number);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getUUID().equals(except)) continue;
            send(p, PhoneProto.S_PRESENCE, b -> writeStrings(b, online));
        }
    }

    static void writeStrings(FriendlyByteBuf b, Collection<String> list) {
        b.writeVarInt(list.size());
        for (String s : list) b.writeUtf(s, 64);
    }

    static List<String> readStrings(FriendlyByteBuf b, int max) {
        int n = b.readVarInt();
        if (n < 0 || n > max) throw new IllegalArgumentException("liste trop longue : " + n);
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(b.readUtf(64));
        return out;
    }

    static void writeMsg(FriendlyByteBuf b, Msg m) {
        b.writeLong(m.id);
        b.writeUtf(m.from, 16);
        b.writeLong(m.time);
        b.writeByte(m.kind);
        b.writeUtf(m.text, 400);
        b.writeLong(m.ref);
        b.writeVarInt(m.dur);
    }

    // ------------------------------------------------------------------ instantane

    private static int features() {
        int f = 0;
        if (Config.PHONE_CALLS.get()) f |= PhoneProto.F_CALLS;
        if (Config.PHONE_GROUPS.get()) f |= PhoneProto.F_GROUPS;
        if (Config.PHONE_PHOTOS.get()) f |= PhoneProto.F_PHOTOS;
        if (Config.PHONE_VOICE_MESSAGES.get()) f |= PhoneProto.F_VOICE_MSG;
        if (CallManager.voiceAvailable()) f |= PhoneProto.F_SVC;
        return f;
    }

    /** L'etat complet du telephone (sans le texte des messages). {@code open} : l'ecran doit s'ouvrir. */
    public static void sendSnap(ServerPlayer p, boolean open) {
        if (store == null) return;
        Account a = store.account(p.getUUID());
        if (a == null) return;
        boolean locked = !a.pin.isEmpty() && !UNLOCKED.contains(p.getUUID());
        send(p, PhoneProto.S_SNAP, b -> {
            b.writeBoolean(open);
            b.writeBoolean(locked);
            b.writeUtf(a.number, 16);
            b.writeUtf(a.name, 32);
            b.writeBoolean(!a.pin.isEmpty());
            b.writeVarInt(features());
            b.writeVarInt(Config.PHONE_VOICE_MAX_SECONDS.get());
            b.writeVarInt(Config.PHONE_PHOTO_MAX_KB.get());
            b.writeVarInt(Config.PHONE_GROUP_MAX.get());
            if (locked) return;

            b.writeVarInt(a.contacts.size());
            for (Contact c : a.contacts) {
                b.writeUtf(c.number, 16);
                b.writeUtf(c.alias, 32);
                b.writeBoolean(c.fav);
            }

            Set<String> refs = store.referenced(a);
            b.writeVarInt(refs.size());
            for (String n : refs) {
                Account o = store.byNumber(n);
                b.writeUtf(n, 16);
                b.writeUtf(o == null ? "" : o.name, 32);
            }

            List<String> online = new ArrayList<>();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                Account o = store.account(sp.getUUID());
                if (o != null) online.add(o.number);
            }
            writeStrings(b, online);

            List<Chat> chats = store.chatsOf(a.number);
            b.writeVarInt(chats.size());
            for (Chat c : chats) {
                b.writeUtf(c.id, 48);
                b.writeBoolean(c.group);
                b.writeUtf(c.name, 48);
                b.writeUtf(c.creator, 16);
                writeStrings(b, c.members);
                writeStrings(b, c.admins);
                b.writeLong(c.lastTime);
                b.writeVarInt(a.unread.getOrDefault(c.id, 0));
                Msg last = c.msgs.isEmpty() ? null : c.msgs.get(c.msgs.size() - 1);
                b.writeByte(last == null ? -1 : last.kind);
                b.writeUtf(last == null ? "" : last.from, 16);
                b.writeUtf(last == null ? "" : preview(last), 64);
            }

            List<Photo> gallery = store.galleryOf(a.number);
            b.writeVarInt(gallery.size());
            for (Photo ph : gallery) {
                b.writeLong(ph.id);
                b.writeLong(ph.time);
                b.writeVarInt(ph.w);
                b.writeVarInt(ph.h);
                b.writeBoolean(ph.fav);
            }
        });
    }

    private static String preview(Msg m) {
        String t = m.text == null ? "" : m.text;
        return t.length() > 60 ? t.substring(0, 60) : t;
    }

    /** Renvoie l'etat a tous les membres connectes d'une conversation (membres, nom, admins ont change). */
    private static void refreshMembers(Chat chat) {
        for (String n : new ArrayList<>(chat.members)) {
            ServerPlayer sp = playerOf(n);
            if (sp != null) sendSnap(sp, false);
        }
    }

    // ------------------------------------------------------------------ reception

    public static void onPacket(ServerPlayer p, int op, byte[] data) {
        if (server == null || store == null || p instanceof FakePlayer) return;
        if (!active()) {
            if (op == PhoneProto.C_OPEN) open(p);
            return;
        }
        Account me = store.ensure(p.getUUID(), p.getGameProfile().getName());
        FriendlyByteBuf in = PhoneProto.read(data);
        try {
            handle(p, me, op, in);
        } catch (RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : paquet {} de {} rejete : {}", op, p.getGameProfile().getName(), ex.toString());
        } finally {
            in.release();
        }
    }

    private static void handle(ServerPlayer p, Account me, int op, FriendlyByteBuf in) {
        boolean locked = !me.pin.isEmpty() && !UNLOCKED.contains(p.getUUID());
        switch (op) {
            case PhoneProto.C_OPEN -> {
                if (hasPhone(p) || p.getAbilities().instabuild) open(p);
                else toast(p, "no_phone");
            }
            case PhoneProto.C_CLOSE -> UNLOCKED.remove(p.getUUID());
            case PhoneProto.C_UNLOCK -> {
                String pin = in.readUtf(16);
                if (me.pin.isEmpty() || me.pin.equals(pin)) {
                    UNLOCKED.add(p.getUUID());
                    sendSnap(p, true);
                    CallManager.sendView(p, me);
                } else {
                    toast(p, "pin.wrong");
                }
            }
            default -> {
                if (locked) return;
                handleUnlocked(p, me, op, in);
            }
        }
    }

    private static void handleUnlocked(ServerPlayer p, Account me, int op, FriendlyByteBuf in) {
        switch (op) {
            case PhoneProto.C_SET_PIN -> {
                String pin = PhoneStore.digits(in.readUtf(16));
                if (!pin.isEmpty() && pin.length() != 4) {
                    toast(p, "pin.invalid");
                    return;
                }
                me.pin = pin;
                if (!pin.isEmpty()) UNLOCKED.add(p.getUUID());
                store.markDirty();
                toast(p, pin.isEmpty() ? "pin.removed" : "pin.set");
                sendSnap(p, false);
            }
            case PhoneProto.C_CONTACT_ADD -> contactAdd(p, me, in.readUtf(40), in.readUtf(40));
            case PhoneProto.C_CONTACT_DEL -> {
                String n = in.readUtf(16);
                if (me.contacts.removeIf(c -> c.number.equals(n))) {
                    store.markDirty();
                    sendSnap(p, false);
                }
            }
            case PhoneProto.C_CONTACT_EDIT -> {
                String n = in.readUtf(16);
                String alias = clean(in.readUtf(40), PhoneProto.MAX_NAME);
                boolean fav = in.readBoolean();
                Contact c = me.contact(n);
                if (c != null) {
                    if (!alias.isEmpty()) c.alias = alias;
                    c.fav = fav;
                    store.markDirty();
                    sendSnap(p, false);
                }
            }
            case PhoneProto.C_DM_OPEN -> {
                String n = PhoneStore.digits(in.readUtf(16));
                Account other = store.byNumber(n);
                if (other == null || other == me) {
                    toast(p, "contact.unknown");
                    return;
                }
                Chat c = store.dm(me.number, other.number);
                sendSnap(p, false);
                sendChat(p, me, c);
            }
            case PhoneProto.C_CHAT_OPEN -> {
                Chat c = chatOf(me, in.readUtf(48));
                if (c != null) sendChat(p, me, c);
            }
            case PhoneProto.C_CHAT_OLDER -> {
                Chat c = chatOf(me, in.readUtf(48));
                long before = in.readLong();
                if (c != null) sendOlder(p, c, before);
            }
            case PhoneProto.C_CHAT_READ -> {
                Chat c = chatOf(me, in.readUtf(48));
                if (c != null && me.unread.remove(c.id) != null) store.markDirty();
            }
            case PhoneProto.C_SEND_TEXT -> {
                Chat c = chatOf(me, in.readUtf(48));
                String text = clean(in.readUtf(PhoneProto.MAX_TEXT * 4), PhoneProto.MAX_TEXT);
                if (c != null && !text.isEmpty() && rate(p)) send(c, me, PhoneData.KIND_TEXT, text, 0, 0);
            }
            case PhoneProto.C_SEND_PHOTO -> {
                if (!Config.PHONE_PHOTOS.get()) return;
                Chat c = chatOf(me, in.readUtf(48));
                long id = in.readLong();
                Photo ph = store.photo(id);
                if (c != null && ph != null && ph.owner.equals(me.number) && rate(p)) send(c, me, PhoneData.KIND_IMAGE, "", id, 0);
            }
            case PhoneProto.C_MSG_DEL -> {
                Chat c = chatOf(me, in.readUtf(48));
                long id = in.readLong();
                if (c == null) return;
                for (int i = 0; i < c.msgs.size(); i++) {
                    Msg m = c.msgs.get(i);
                    if (m.id == id && m.from.equals(me.number) && m.kind != PhoneData.KIND_SYSTEM) {
                        c.msgs.remove(i);
                        store.markDirty();
                        for (String n : c.members) {
                            ServerPlayer sp = playerOf(n);
                            if (sp != null) send(sp, PhoneProto.S_MSG_GONE, b -> {
                                b.writeUtf(c.id, 48);
                                b.writeLong(id);
                            });
                        }
                        break;
                    }
                }
            }
            case PhoneProto.C_VOICE_BEGIN -> voiceBegin(p, me, in);
            case PhoneProto.C_VOICE_CHUNK -> chunk(p, VOICE_UP, in.readByteArray(PhoneProto.CHUNK + 512));
            case PhoneProto.C_VOICE_END -> voiceEnd(p, me);
            case PhoneProto.C_VOICE_GET -> {
                long id = in.readLong();
                Voice v = store.voice(id);
                if (v == null || !store.canSee(me, PhoneData.KIND_VOICE, id)) return;
                byte[] pcm = store.readVoice(id);
                if (pcm != null) streamTo(p, PhoneProto.S_VOICE_DATA, id, 0, 0, pcm);
            }
            case PhoneProto.C_GROUP_NEW -> groupNew(p, me, in);
            case PhoneProto.C_GROUP_CONTACTS -> groupContacts(p, me, in.readUtf(48));
            case PhoneProto.C_GROUP_ADD -> groupAdd(p, me, in.readUtf(48), PhoneStore.digits(in.readUtf(16)));
            case PhoneProto.C_GROUP_KICK -> groupKick(p, me, in.readUtf(48), PhoneStore.digits(in.readUtf(16)));
            case PhoneProto.C_GROUP_LEAVE -> groupLeave(p, me, in.readUtf(48));
            case PhoneProto.C_GROUP_RENAME -> {
                Chat c = chatOf(me, in.readUtf(48));
                String name = clean(in.readUtf(64), PhoneProto.MAX_NAME);
                if (c == null || !c.group || !c.admins.contains(me.number) || name.isEmpty()) return;
                c.name = name;
                system(c, "renamed|" + name + "|" + me.number);
                refreshMembers(c);
            }
            case PhoneProto.C_GROUP_ADMIN -> {
                Chat c = chatOf(me, in.readUtf(48));
                String n = PhoneStore.digits(in.readUtf(16));
                boolean admin = in.readBoolean();
                if (c == null || !c.group || !c.admins.contains(me.number) || !c.members.contains(n)) return;
                if (admin && !c.admins.contains(n)) c.admins.add(n);
                if (!admin && c.admins.size() > 1 && !n.equals(c.creator)) c.admins.remove(n);
                store.markDirty();
                refreshMembers(c);
            }
            case PhoneProto.C_PHOTO_BEGIN -> photoBegin(p, in);
            case PhoneProto.C_PHOTO_CHUNK -> chunk(p, PHOTO_UP, in.readByteArray(PhoneProto.CHUNK + 512));
            case PhoneProto.C_PHOTO_END -> photoEnd(p, me);
            case PhoneProto.C_PHOTO_GET -> {
                long id = in.readLong();
                Photo ph = store.photo(id);
                if (ph == null || !store.canSee(me, PhoneData.KIND_IMAGE, id)) return;
                byte[] png = store.readPhoto(id);
                if (png != null) streamTo(p, PhoneProto.S_PHOTO_DATA, id, ph.w, ph.h, png);
            }
            case PhoneProto.C_PHOTO_DEL -> {
                Photo ph = store.photo(in.readLong());
                if (ph != null && ph.owner.equals(me.number) && ph.gallery) {
                    store.deleteFromGallery(ph);
                    sendSnap(p, false);
                }
            }
            case PhoneProto.C_PHOTO_FAV -> {
                Photo ph = store.photo(in.readLong());
                if (ph != null && ph.owner.equals(me.number) && ph.gallery) {
                    ph.fav = !ph.fav;
                    store.markDirty();
                    sendSnap(p, false);
                }
            }
            case PhoneProto.C_CALL_START -> CallManager.start(p, me, in.readUtf(48));
            case PhoneProto.C_CALL_ANSWER -> CallManager.answer(p, me, in.readLong());
            case PhoneProto.C_CALL_DECLINE -> CallManager.decline(p, me, in.readLong());
            case PhoneProto.C_CALL_HANGUP -> CallManager.hangup(p, me, in.readLong());
            case PhoneProto.C_CALL_MODE -> CallManager.setMode(p, me, in.readLong(), in.readVarInt());
            case PhoneProto.C_CALL_JOIN -> CallManager.join(p, me, in.readLong());
            default -> { }
        }
    }

    // ------------------------------------------------------------------ outils

    /** Texte propre : pas de caracteres de controle ni de codes de format, rogne, sans espaces aux bords. */
    static String clean(String s, int max) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < max; i++) {
            char c = s.charAt(i);
            if (c == '§' || c < 32 || c == 127) continue;
            b.append(c);
        }
        return b.toString().trim();
    }

    private static boolean rate(ServerPlayer p) {
        int now = server.getTickCount();
        Integer last = LAST_SEND.get(p.getUUID());
        if (last != null && now - last < 4) return false; // 5 messages par seconde au plus
        LAST_SEND.put(p.getUUID(), now);
        return true;
    }

    @Nullable
    static Chat chatOf(Account me, String id) {
        Chat c = store.chat(id);
        return c != null && c.members.contains(me.number) ? c : null;
    }

    /** Pose un message et le distribue a tous les membres de la conversation. */
    static Msg send(Chat chat, Account from, int kind, String text, long ref, int dur) {
        Msg m = new Msg();
        m.id = store.newId();
        m.from = from == null ? "" : from.number;
        m.time = System.currentTimeMillis();
        m.kind = kind;
        m.text = text;
        m.ref = ref;
        m.dur = dur;
        deliver(chat, m);
        return m;
    }

    static void system(Chat chat, String text) {
        send(chat, null, PhoneData.KIND_SYSTEM, text, 0, 0);
    }

    private static void deliver(Chat chat, Msg m) {
        store.addMessage(chat, m);
        boolean notify = m.kind != PhoneData.KIND_SYSTEM;
        for (String num : chat.members) {
            Account a = store.byNumber(num);
            if (a == null) continue;
            boolean mine = num.equals(m.from);
            if (!mine && notify) a.unread.merge(chat.id, 1, Integer::sum);
            ServerPlayer sp = playerOf(a);
            if (sp != null) {
                boolean ping = !mine && notify;
                send(sp, PhoneProto.S_MSG, b -> {
                    b.writeUtf(chat.id, 48);
                    writeMsg(b, m);
                    b.writeBoolean(ping);
                });
            }
        }
        store.markDirty();
    }

    private static void sendChat(ServerPlayer p, Account me, Chat c) {
        int from = Math.max(0, c.msgs.size() - 60);
        List<Msg> page = c.msgs.subList(from, c.msgs.size());
        if (me.unread.remove(c.id) != null) store.markDirty();
        send(p, PhoneProto.S_CHAT, b -> {
            b.writeUtf(c.id, 48);
            b.writeBoolean(from > 0);
            b.writeVarInt(page.size());
            for (Msg m : page) writeMsg(b, m);
        });
    }

    private static void sendOlder(ServerPlayer p, Chat c, long before) {
        int idx = c.msgs.size();
        for (int i = 0; i < c.msgs.size(); i++) {
            if (c.msgs.get(i).id >= before) {
                idx = i;
                break;
            }
        }
        int from = Math.max(0, idx - 60);
        List<Msg> page = c.msgs.subList(from, idx);
        send(p, PhoneProto.S_CHAT_MORE, b -> {
            b.writeUtf(c.id, 48);
            b.writeBoolean(from > 0);
            b.writeVarInt(page.size());
            for (Msg m : page) writeMsg(b, m);
        });
    }

    // ------------------------------------------------------------------ contacts

    private static void contactAdd(ServerPlayer p, Account me, String query, String alias) {
        String digits = PhoneStore.digits(query);
        Account target = digits.length() >= 6 ? store.byNumber(digits) : null;
        if (target == null) target = store.byName(query.trim());
        if (target == null) {
            toast(p, "contact.unknown");
            return;
        }
        if (target == me) {
            toast(p, "contact.self");
            return;
        }
        boolean already = me.contact(target.number) != null;
        if (!already && me.contacts.size() >= MAX_CONTACTS) {
            toast(p, "contact.full");
            return;
        }
        String shown = clean(alias, PhoneProto.MAX_NAME);
        if (shown.isEmpty()) shown = target.name;
        if (!already) addContact(me, target, shown);
        befriendBack(me, target); // l'autre joueur recoit aussi un contact : celui qui vient de l'ajouter
        toast(p, already ? "contact.exists" : "contact.added", already ? target.name : shown);
        sendSnap(p, false);
    }

    /** Ajoute {@code target} aux contacts de {@code owner}. @return false s'il y est deja, si c'est lui-meme ou si son repertoire est plein */
    private static boolean addContact(Account owner, Account target, String alias) {
        if (owner == target || owner.contact(target.number) != null || owner.contacts.size() >= MAX_CONTACTS) return false;
        Contact c = new Contact();
        c.number = target.number;
        c.alias = alias == null || alias.isEmpty() ? target.name : alias;
        owner.contacts.add(c);
        store.markDirty();
        return true;
    }

    /** Contact reciproque : quand {@code by} ajoute {@code target}, {@code target} recoit {@code by} dans ses contacts (et en est prevenu s'il est en ligne). */
    private static void befriendBack(Account by, Account target) {
        if (!addContact(target, by, by.name)) return;
        ServerPlayer sp = playerOf(target);
        if (sp != null) {
            toast(sp, "contact.added_you", by.name);
            sendSnap(sp, false);
        }
    }

    /** Bouton du groupe : tous les membres rejoignent les contacts (et reciproquement). */
    private static void groupContacts(ServerPlayer p, Account me, String chatId) {
        Chat c = chatOf(me, chatId);
        if (c == null || !c.group) return;
        int added = 0;
        boolean full = false;
        for (String n : new ArrayList<>(c.members)) {
            Account a = store.byNumber(n);
            if (a == null || a == me) continue;
            if (me.contact(a.number) == null) {
                if (addContact(me, a, a.name)) added++;
                else full = true;
            }
            befriendBack(me, a);
        }
        if (added > 0) toast(p, "group.contacts_added", Integer.toString(added));
        else toast(p, full ? "contact.full" : "group.contacts_none");
        sendSnap(p, false);
    }

    // ------------------------------------------------------------------ groupes

    private static void groupNew(ServerPlayer p, Account me, FriendlyByteBuf in) {
        if (!Config.PHONE_GROUPS.get()) {
            toast(p, "feature_off");
            return;
        }
        String name = clean(in.readUtf(64), PhoneProto.MAX_NAME);
        List<String> wanted = readStrings(in, 40);
        if (name.isEmpty()) name = me.name + " +";
        Set<String> members = new LinkedHashSet<>();
        members.add(me.number);
        for (String raw : wanted) {
            Account a = store.byNumber(PhoneStore.digits(raw));
            if (a != null) members.add(a.number);
        }
        if (members.size() < 2) {
            toast(p, "group.min");
            return;
        }
        if (members.size() > Config.PHONE_GROUP_MAX.get()) {
            toast(p, "group.full");
            return;
        }
        Chat c = store.newGroup(me.number, name, new ArrayList<>(members));
        system(c, "created|" + me.number);
        refreshMembers(c);
        toast(p, "group.created", name);
        sendChat(p, me, c);
    }

    private static void groupAdd(ServerPlayer p, Account me, String chatId, String number) {
        Chat c = chatOf(me, chatId);
        Account a = store.byNumber(number);
        if (c == null || !c.group || a == null || !c.admins.contains(me.number) || c.members.contains(number)) return;
        if (c.members.size() >= Config.PHONE_GROUP_MAX.get()) {
            toast(p, "group.full");
            return;
        }
        c.members.add(number);
        system(c, "added|" + number + "|" + me.number);
        refreshMembers(c);
    }

    private static void groupKick(ServerPlayer p, Account me, String chatId, String number) {
        Chat c = chatOf(me, chatId);
        if (c == null || !c.group || !c.admins.contains(me.number) || !c.members.contains(number) || number.equals(me.number)) return;
        if (number.equals(c.creator)) return;
        c.members.remove(number);
        c.admins.remove(number);
        Account gone = store.byNumber(number);
        if (gone != null) gone.unread.remove(c.id);
        system(c, "removed|" + number + "|" + me.number);
        refreshMembers(c);
        ServerPlayer sp = playerOf(gone);
        if (sp != null) sendSnap(sp, false);
        CallManager.onMemberRemoved(c, number);
    }

    private static void groupLeave(ServerPlayer p, Account me, String chatId) {
        Chat c = chatOf(me, chatId);
        if (c == null || !c.group) return;
        CallManager.onMemberRemoved(c, me.number);
        c.members.remove(me.number);
        c.admins.remove(me.number);
        me.unread.remove(c.id);
        if (c.members.isEmpty()) {
            store.removeChat(c);
        } else {
            if (c.admins.isEmpty()) c.admins.add(c.members.get(0));
            if (c.creator.equals(me.number)) c.creator = c.admins.get(0);
            system(c, "left|" + me.number);
            refreshMembers(c);
        }
        store.markDirty();
        sendSnap(p, false);
    }

    // ------------------------------------------------------------------ photos et vocaux

    private static void chunk(ServerPlayer p, Map<UUID, Upload> uploads, byte[] bytes) {
        Upload up = uploads.get(p.getUUID());
        if (up == null) return;
        if (up.buf.size() + bytes.length > up.total) {
            uploads.remove(p.getUUID());
            toast(p, "upload.failed");
            return;
        }
        up.buf.write(bytes, 0, bytes.length);
    }

    private static void photoBegin(ServerPlayer p, FriendlyByteBuf in) {
        int total = in.readVarInt();
        int w = in.readVarInt();
        int h = in.readVarInt();
        if (!Config.PHONE_PHOTOS.get()) {
            toast(p, "feature_off");
            return;
        }
        if (total <= 0 || total > Config.PHONE_PHOTO_MAX_KB.get() * 1024 || w < 16 || h < 16 || w > 1024 || h > 1024) {
            toast(p, "photo.too_big");
            return;
        }
        PHOTO_UP.put(p.getUUID(), new Upload("", total, w, h));
    }

    private static void photoEnd(ServerPlayer p, Account me) {
        Upload up = PHOTO_UP.remove(p.getUUID());
        if (up == null) return;
        byte[] png = up.buf.toByteArray();
        if (png.length != up.total || !looksLikePng(png, up.w, up.h)) {
            toast(p, "upload.failed");
            return;
        }
        try {
            Photo ph = store.addPhoto(me.number, png, up.w, up.h);
            List<Photo> gallery = store.galleryOf(me.number); // du plus recent au plus ancien
            int max = Config.PHONE_MAX_PHOTOS.get();
            for (int i = gallery.size() - 1; i >= 0 && gallery.size() > max; i--) {
                Photo old = gallery.get(i);
                if (old.fav || old.id == ph.id) continue;
                store.deleteFromGallery(old);
                gallery.remove(i);
            }
            send(p, PhoneProto.S_PHOTO_SAVED, b -> b.writeLong(ph.id));
            sendSnap(p, false);
        } catch (IOException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : photo non enregistree : {}", ex.toString());
            toast(p, "upload.failed");
        }
    }

    /** Signature PNG + dimensions de l'en-tete IHDR conformes a ce que le client annonce. */
    private static boolean looksLikePng(byte[] b, int w, int h) {
        if (b.length < 33) return false;
        byte[] sig = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < sig.length; i++) if (b[i] != sig[i]) return false;
        int pw = ((b[16] & 0xFF) << 24) | ((b[17] & 0xFF) << 16) | ((b[18] & 0xFF) << 8) | (b[19] & 0xFF);
        int ph = ((b[20] & 0xFF) << 24) | ((b[21] & 0xFF) << 16) | ((b[22] & 0xFF) << 8) | (b[23] & 0xFF);
        return pw == w && ph == h;
    }

    private static void voiceBegin(ServerPlayer p, Account me, FriendlyByteBuf in) {
        String chatId = in.readUtf(48);
        int total = in.readVarInt();
        if (!Config.PHONE_VOICE_MESSAGES.get()) {
            toast(p, "feature_off");
            return;
        }
        Chat c = chatOf(me, chatId);
        int max = Config.PHONE_VOICE_MAX_SECONDS.get() * 16_000 + 4_000;
        if (c == null || total <= 0 || total > max || (total & 1) != 0) {
            toast(p, "voice.too_long");
            return;
        }
        VOICE_UP.put(p.getUUID(), new Upload(chatId, total, 0, 0));
    }

    private static void voiceEnd(ServerPlayer p, Account me) {
        Upload up = VOICE_UP.remove(p.getUUID());
        if (up == null) return;
        byte[] pcm = up.buf.toByteArray();
        Chat c = chatOf(me, up.chatId);
        if (c == null || pcm.length != up.total) {
            toast(p, "upload.failed");
            return;
        }
        try {
            Voice v = store.addVoice(me.number, pcm);
            int seconds = Math.max(1, Math.round(pcm.length / 16_000.0F));
            send(c, me, PhoneData.KIND_VOICE, "", v.id, seconds);
            send(p, PhoneProto.S_VOICE_SENT, b -> b.writeLong(v.id));
        } catch (IOException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : vocal non enregistre : {}", ex.toString());
            toast(p, "upload.failed");
        }
    }

    /** Envoie un fichier au client en morceaux : id, largeur, hauteur, taille totale, position, octets. */
    private static void streamTo(ServerPlayer p, int op, long id, int w, int h, byte[] data) {
        final int step = 60_000;
        for (int off = 0; off < data.length; off += step) {
            final int from = off;
            final int len = Math.min(step, data.length - off);
            send(p, op, b -> {
                b.writeLong(id);
                b.writeVarInt(w);
                b.writeVarInt(h);
                b.writeVarInt(data.length);
                b.writeVarInt(from);
                b.writeByteArray(java.util.Arrays.copyOfRange(data, from, from + len));
            });
        }
    }

    // ------------------------------------------------------------------ commandes

    /** Retire un compte (commande /rewind phone delete). */
    public static boolean deleteAccount(String number) {
        if (store == null) return false;
        Account a = store.byNumber(PhoneStore.digits(number));
        if (a == null) return false;
        ServerPlayer sp = playerOf(a);
        if (sp != null) CallManager.onLogout(sp);
        store.deleteAccount(a);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) sendSnap(o, false);
        return true;
    }

    /** Efface tout le telephone (comptes, conversations, photos) : chacun reçoit un nouveau numero a sa prochaine connexion. */
    public static void wipeAll(MinecraftServer srv) {
        if (store == null) return;
        CallManager.endAll();
        PhoneStore.wipeFiles(srv.getServerDirectory().toPath());
        store = new PhoneStore(srv.getServerDirectory().toPath());
        store.load();
        UNLOCKED.clear();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) onLogin(p);
    }

    /** Lit l'etiquette du numero sur l'objet (pour le message de l'infobulle). */
    public static String numberOf(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? "" : t.getString("Number");
    }
}
