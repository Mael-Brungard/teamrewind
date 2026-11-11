package fr.teamrewind.phone;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import fr.teamrewind.TeamRewind;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pont vers Simple Voice Chat : chaque appel est un canal vocal cache, du type choisi (ferme / normal / ouvert).
 * Cette classe n'est chargee que par Simple Voice Chat lui-meme (annotation) ; sans lui, elle n'existe pas pour le jeu.
 */
@ForgeVoicechatPlugin
public class SvcPlugin implements VoicechatPlugin, VoiceBackend {
    private VoicechatServerApi api;
    private final Map<Long, Group> groups = new HashMap<>();
    private final Map<Long, Set<UUID>> members = new HashMap<>();

    @Override
    public String getPluginId() {
        return TeamRewind.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi voicechat) {
        if (voicechat instanceof VoicechatServerApi server) {
            this.api = server;
            PhoneVoice.set(this);
            TeamRewind.LOGGER.info("[Team Rewind] Simple Voice Chat detecte : les appels du telephone auront de la voix.");
        }
    }

    private Group build(String label, int mode) {
        Group.Type type = switch (mode) {
            case PhoneProto.MODE_CLOSED -> Group.Type.ISOLATED;
            case PhoneProto.MODE_OPEN -> Group.Type.OPEN;
            default -> Group.Type.NORMAL;
        };
        Group.Builder b = api.groupBuilder().setPersistent(false).setName(label).setType(type);
        try { // groupes caches : absents de la liste, personne ne peut les rejoindre a la main (selon la version de l'API)
            Method hidden = Group.Builder.class.getMethod("setHidden", boolean.class);
            hidden.invoke(b, true);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // version plus ancienne : le groupe reste visible, sans mot de passe
        }
        return b.build();
    }

    @Override
    public synchronized boolean join(UUID player, long callId, int mode, String label) {
        if (api == null) return false;
        VoicechatConnection con = api.getConnectionOf(player);
        if (con == null || !con.isConnected()) return false;
        Group g = groups.get(callId);
        if (g == null) {
            g = build(label, mode);
            groups.put(callId, g);
        }
        con.setGroup(g);
        members.computeIfAbsent(callId, k -> new HashSet<>()).add(player);
        return true;
    }

    @Override
    public synchronized void leave(UUID player, long callId) {
        Set<UUID> set = members.get(callId);
        if (set != null) set.remove(player);
        if (api == null) return;
        Group g = groups.get(callId);
        VoicechatConnection con = api.getConnectionOf(player);
        if (con == null || g == null) return;
        Group current = con.getGroup();
        if (current != null && current.getId().equals(g.getId())) con.setGroup(null);
    }

    @Override
    public synchronized void changeMode(long callId, int mode, String label) {
        if (api == null) return;
        Group old = groups.get(callId);
        if (old == null) return;
        Group fresh = build(label, mode);
        groups.put(callId, fresh);
        for (UUID id : members.getOrDefault(callId, Set.of())) {
            VoicechatConnection con = api.getConnectionOf(id);
            if (con != null && con.isConnected()) con.setGroup(fresh);
        }
        api.removeGroup(old.getId());
    }

    @Override
    public synchronized void end(long callId) {
        Group g = groups.remove(callId);
        Set<UUID> set = members.remove(callId);
        if (api == null || g == null) return;
        if (set != null) {
            for (UUID id : set) {
                VoicechatConnection con = api.getConnectionOf(id);
                if (con == null) continue;
                Group current = con.getGroup();
                if (current != null && current.getId().equals(g.getId())) con.setGroup(null);
            }
        }
        api.removeGroup(g.getId());
    }

    @Override
    public boolean connected(UUID player) {
        if (api == null) return false;
        VoicechatConnection con = api.getConnectionOf(player);
        return con != null && con.isConnected();
    }
}
