package fr.teamrewind.phone;

import fr.teamrewind.Config;
import fr.teamrewind.phone.PhoneData.Account;
import fr.teamrewind.phone.PhoneData.Chat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Les appels : sonnerie, decrocher / refuser / raccrocher, appels de groupe (on peut les rejoindre apres coup),
 * et le canal vocal associe (via {@link VoiceBackend}, c'est-a-dire Simple Voice Chat).
 */
final class CallManager {
    private CallManager() {}

    private static final class Call {
        final long id;
        final String caller;
        final Chat chat;
        final Map<String, Integer> parts = new LinkedHashMap<>();
        final long startTick;
        int mode;
        long answeredAt;

        Call(long id, String caller, Chat chat, long startTick, int mode) {
            this.id = id;
            this.caller = caller;
            this.chat = chat;
            this.startTick = startTick;
            this.mode = mode;
        }

        int count(int state) {
            int n = 0;
            for (int s : parts.values()) if (s == state) n++;
            return n;
        }

        boolean busy(String number) {
            Integer s = parts.get(number);
            return s != null && (s == PhoneProto.P_IN || s == PhoneProto.P_RINGING);
        }
    }

    private static final Map<Long, Call> CALLS = new LinkedHashMap<>();
    private static long nextId = 1;

    static void reset() {
        CALLS.clear();
    }

    static boolean voiceAvailable() {
        return PhoneVoice.get() != null;
    }

    // ------------------------------------------------------------------ recherche

    @Nullable
    private static Call activeCallOf(String number) {
        for (Call c : CALLS.values()) if (c.busy(number)) return c;
        return null;
    }

    @Nullable
    private static Call callOnChat(String chatId) {
        for (Call c : CALLS.values()) if (c.chat.id.equals(chatId)) return c;
        return null;
    }

    @Nullable
    private static Call byId(long id) {
        return CALLS.get(id);
    }

    private static String label(Call c) {
        return "TR-" + c.id;
    }

    // ------------------------------------------------------------------ actions

    static void start(ServerPlayer p, Account me, String target) {
        if (!Config.PHONE_CALLS.get()) {
            PhoneService.toast(p, "feature_off");
            return;
        }
        PhoneStore store = PhoneService.store();
        if (store == null) return;
        if (activeCallOf(me.number) != null) {
            PhoneService.toast(p, "call.already");
            return;
        }
        Chat chat;
        if (target.startsWith("g:")) {
            chat = PhoneService.chatOf(me, target);
            if (chat == null || !chat.group) return;
            Call ongoing = callOnChat(chat.id);
            if (ongoing != null) { // un appel de groupe est deja en cours : on le rejoint
                join(p, me, ongoing.id);
                return;
            }
        } else {
            Account other = store.byNumber(PhoneStore.digits(target));
            if (other == null || other == me) {
                PhoneService.toast(p, "contact.unknown");
                return;
            }
            chat = store.dm(me.number, other.number);
            ServerPlayer sp = PhoneService.playerOf(other);
            if (sp == null) {
                PhoneService.toast(p, "call.offline", other.name);
                return;
            }
            if (activeCallOf(other.number) != null) {
                PhoneService.toast(p, "call.busy", other.name);
                return;
            }
        }
        MinecraftServer srv = p.getServer();
        long tick = srv == null ? 0 : srv.getTickCount();
        Call call = new Call(nextId++, me.number, chat, tick, clampMode(Config.PHONE_CALL_MODE.get()));
        call.parts.put(me.number, PhoneProto.P_IN);
        int ringing = 0;
        for (String n : chat.members) {
            if (n.equals(me.number)) continue;
            Account a = store.byNumber(n);
            ServerPlayer sp = PhoneService.playerOf(a);
            if (sp == null || activeCallOf(n) != null) continue;
            call.parts.put(n, PhoneProto.P_RINGING);
            ringing++;
        }
        if (ringing == 0) {
            PhoneService.toast(p, "call.nobody");
            return;
        }
        CALLS.put(call.id, call);
        voiceJoin(call, p);
        notifyAll(call);
    }

    static void answer(ServerPlayer p, Account me, long callId) {
        Call c = byId(callId);
        if (c == null || !Integer.valueOf(PhoneProto.P_RINGING).equals(c.parts.get(me.number))) return;
        c.parts.put(me.number, PhoneProto.P_IN);
        if (c.answeredAt == 0) c.answeredAt = System.currentTimeMillis();
        voiceJoin(c, p);
        notifyAll(c);
    }

    static void decline(ServerPlayer p, Account me, long callId) {
        Call c = byId(callId);
        if (c == null || !Integer.valueOf(PhoneProto.P_RINGING).equals(c.parts.get(me.number))) return;
        c.parts.put(me.number, PhoneProto.P_DECLINED);
        afterChange(c);
    }

    static void hangup(ServerPlayer p, Account me, long callId) {
        Call c = byId(callId);
        if (c == null || !c.busy(me.number)) return;
        leave(c, me.number, PhoneProto.P_LEFT);
    }

    static void setMode(ServerPlayer p, Account me, long callId, int mode) {
        Call c = byId(callId);
        if (c == null || !Integer.valueOf(PhoneProto.P_IN).equals(c.parts.get(me.number))) return;
        int m = clampMode(mode);
        if (m == c.mode) return;
        c.mode = m;
        VoiceBackend v = PhoneVoice.get();
        if (v != null) v.changeMode(c.id, m, label(c));
        notifyAll(c);
    }

    /** Rejoindre un appel de groupe en cours, ou refaire la connexion vocale quand on y est deja. */
    static void join(ServerPlayer p, Account me, long callId) {
        Call c = byId(callId);
        if (c == null || !c.chat.members.contains(me.number)) return;
        Call mine = activeCallOf(me.number);
        if (mine != null && mine != c) {
            PhoneService.toast(p, "call.already");
            return;
        }
        if (!c.chat.group && !c.busy(me.number)) return; // un appel prive ne se rejoint pas
        c.parts.put(me.number, PhoneProto.P_IN);
        if (c.answeredAt == 0 && c.count(PhoneProto.P_IN) >= 2) c.answeredAt = System.currentTimeMillis();
        voiceJoin(c, p);
        notifyAll(c);
    }

    private static int clampMode(int m) {
        return Math.max(PhoneProto.MODE_CLOSED, Math.min(PhoneProto.MODE_OPEN, m));
    }

    // ------------------------------------------------------------------ evenements

    static void onLogin(ServerPlayer p, Account a) {
        sendView(p, a);
    }

    static void onLogout(ServerPlayer p) {
        PhoneStore store = PhoneService.store();
        Account a = store == null ? null : store.account(p.getUUID());
        if (a == null) return;
        for (Call c : new ArrayList<>(CALLS.values())) {
            Integer s = c.parts.get(a.number);
            if (s == null) continue;
            if (s == PhoneProto.P_RINGING) {
                c.parts.put(a.number, PhoneProto.P_MISSED);
                afterChange(c);
            } else if (s == PhoneProto.P_IN) {
                leave(c, a.number, PhoneProto.P_LEFT);
            }
        }
    }

    static void onMemberRemoved(Chat chat, String number) {
        Call c = callOnChat(chat.id);
        if (c == null || !c.parts.containsKey(number)) return;
        if (c.busy(number)) {
            leave(c, number, PhoneProto.P_LEFT);
        }
        c.parts.remove(number);
    }

    static void endAll() {
        for (Call c : new ArrayList<>(CALLS.values())) end(c);
    }

    static void tick(MinecraftServer srv) {
        if (CALLS.isEmpty() || srv.getTickCount() % 10 != 0) return;
        long limit = Config.PHONE_RING_SECONDS.get() * 20L;
        for (Call c : new ArrayList<>(CALLS.values())) {
            if (srv.getTickCount() - c.startTick < limit) continue;
            boolean changed = false;
            for (Map.Entry<String, Integer> e : c.parts.entrySet()) {
                if (e.getValue() == PhoneProto.P_RINGING) {
                    e.setValue(PhoneProto.P_MISSED);
                    changed = true;
                }
            }
            if (changed) afterChange(c);
        }
    }

    // ------------------------------------------------------------------ vie et mort d'un appel

    private static void leave(Call c, String number, int newState) {
        c.parts.put(number, newState);
        VoiceBackend v = PhoneVoice.get();
        PhoneStore store = PhoneService.store();
        Account a = store == null ? null : store.byNumber(number);
        if (v != null && a != null) {
            try {
                v.leave(UUID.fromString(a.uuid), c.id);
            } catch (IllegalArgumentException ignored) {
                // identifiant invalide : rien a quitter
            }
        }
        afterChange(c);
    }

    /** Apres un changement d'etat : l'appel continue-t-il ? */
    private static void afterChange(Call c) {
        if (!CALLS.containsKey(c.id)) return;
        int in = c.count(PhoneProto.P_IN);
        int ringing = c.count(PhoneProto.P_RINGING);
        // fini quand plus personne n'est dans l'appel, ou quand il ne reste qu'une personne et que plus rien ne sonne
        boolean over = in == 0 || (ringing == 0 && in < 2);
        if (over) end(c);
        else notifyAll(c);
    }

    private static void end(Call c) {
        if (CALLS.remove(c.id) == null) return;
        VoiceBackend v = PhoneVoice.get();
        if (v != null) v.end(c.id);
        String text;
        if (c.answeredAt == 0) {
            text = "call.missed|" + c.caller;
        } else {
            long secs = Math.max(1, (System.currentTimeMillis() - c.answeredAt) / 1000);
            text = "call.ended|" + secs + "|" + c.caller;
        }
        PhoneService.system(c.chat, text);
        for (String n : c.chat.members) {
            ServerPlayer sp = PhoneService.playerOf(n);
            PhoneStore store = PhoneService.store();
            Account a = store == null ? null : store.byNumber(n);
            if (sp != null && a != null) sendView(sp, a);
        }
    }

    private static void voiceJoin(Call c, ServerPlayer p) {
        VoiceBackend v = PhoneVoice.get();
        if (v == null) {
            PhoneService.toast(p, "call.no_voicechat");
            return;
        }
        if (!v.join(p.getUUID(), c.id, c.mode, label(c))) PhoneService.toast(p, "call.no_connection");
    }

    // ------------------------------------------------------------------ vue du client

    private static void notifyAll(Call c) {
        PhoneStore store = PhoneService.store();
        if (store == null) return;
        for (String n : c.chat.members) {
            Account a = store.byNumber(n);
            ServerPlayer sp = PhoneService.playerOf(a);
            if (sp != null) sendView(sp, a);
        }
    }

    /** Ce que ce joueur doit voir de ses appels : la sonnerie, l'appel en cours ou un appel de groupe a rejoindre. */
    static void sendView(ServerPlayer p, Account me) {
        Call mine = activeCallOf(me.number);
        Call shown = mine;
        int view = PhoneProto.VIEW_NONE;
        if (mine != null) {
            int s = mine.parts.get(me.number);
            if (s == PhoneProto.P_RINGING) view = PhoneProto.VIEW_INCOMING;
            else if (mine.count(PhoneProto.P_IN) < 2 && mine.answeredAt == 0) view = PhoneProto.VIEW_OUTGOING;
            else view = PhoneProto.VIEW_ACTIVE;
        } else {
            for (Call c : CALLS.values()) {
                if (c.chat.group && c.chat.members.contains(me.number) && c.count(PhoneProto.P_IN) > 0) {
                    shown = c;
                    view = PhoneProto.VIEW_JOINABLE;
                    break;
                }
            }
        }
        final Call call = shown;
        final int v = view;
        PhoneService.send(p, PhoneProto.S_CALL, b -> {
            if (call == null || v == PhoneProto.VIEW_NONE) {
                b.writeLong(0);
                return;
            }
            b.writeLong(call.id);
            b.writeUtf(call.chat.id, 48);
            b.writeBoolean(call.chat.group);
            b.writeByte(v);
            b.writeByte(call.mode);
            b.writeLong(call.answeredAt);
            b.writeUtf(call.caller, 16);
            b.writeVarInt(call.parts.size());
            for (Map.Entry<String, Integer> e : call.parts.entrySet()) {
                b.writeUtf(e.getKey(), 16);
                b.writeByte(e.getValue());
            }
        });
    }

    /** Pour les commandes : combien d'appels sont en cours. */
    static int active() {
        return CALLS.size();
    }

    static List<String> describe() {
        List<String> out = new ArrayList<>();
        for (Call c : CALLS.values()) out.add(c.chat.id + " (" + c.parts.size() + ")");
        return out;
    }
}
