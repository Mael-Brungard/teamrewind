package fr.teamrewind.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.phone.PhoneData.Account;
import fr.teamrewind.phone.PhoneData.Chat;
import fr.teamrewind.phone.PhoneData.Msg;
import fr.teamrewind.phone.PhoneData.Photo;
import fr.teamrewind.phone.PhoneData.Voice;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Le stockage du telephone : {@code teamrewind/phone/phone.json} (comptes, conversations, index des medias) et les fichiers
 * {@code photos/<id>.png} / {@code voices/<id>.pcm}. Tout vit a cote du monde, pas dedans : un reset ne touche a rien.
 */
public final class PhoneStore {
    static final int MAX_MSGS_PER_CHAT = 400;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final Path root;
    private final Map<String, Account> byUuid = new LinkedHashMap<>();
    private final Map<String, Account> byNumber = new HashMap<>();
    private final Map<String, Chat> chats = new LinkedHashMap<>();
    private final Map<Long, Photo> photos = new LinkedHashMap<>();
    private final Map<Long, Voice> voices = new LinkedHashMap<>();
    private long nextId = 1;
    private boolean dirty;

    public PhoneStore(Path serverDir) {
        this.root = serverDir.resolve("teamrewind").resolve("phone");
    }

    public static Path rootOf(Path serverDir) {
        return serverDir.resolve("teamrewind").resolve("phone");
    }

    // ------------------------------------------------------------------ fichier

    public void load() {
        byUuid.clear();
        byNumber.clear();
        chats.clear();
        photos.clear();
        voices.clear();
        Path file = root.resolve("phone.json");
        if (!Files.isRegularFile(file)) return;
        try {
            PhoneData.Root r = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), PhoneData.Root.class);
            if (r == null) return;
            nextId = Math.max(1, r.nextId);
            for (Account a : r.accounts) {
                if (a == null || a.uuid == null || a.number == null || a.number.isEmpty()) continue;
                if (a.contacts == null) a.contacts = new ArrayList<>();
                if (a.unread == null) a.unread = new HashMap<>();
                if (a.pin == null) a.pin = "";
                byUuid.put(a.uuid, a);
                byNumber.put(a.number, a);
            }
            for (Chat c : r.chats) {
                if (c == null || c.id == null || c.id.isEmpty()) continue;
                if (c.members == null) c.members = new ArrayList<>();
                if (c.admins == null) c.admins = new ArrayList<>();
                if (c.msgs == null) c.msgs = new ArrayList<>();
                chats.put(c.id, c);
            }
            for (Photo p : r.photos) if (p != null) photos.put(p.id, p);
            for (Voice v : r.voices) if (v != null) voices.put(v.id, v);
            for (Chat c : chats.values()) for (Msg m : c.msgs) nextId = Math.max(nextId, m.id + 1);
            for (long id : photos.keySet()) nextId = Math.max(nextId, id + 1);
            for (long id : voices.keySet()) nextId = Math.max(nextId, id + 1);
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] phone.json illisible ({}), copie conservee en .broken : {}", file, ex.toString());
            try {
                Files.move(file, root.resolve("phone.broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // tant pis
            }
        }
    }

    public void markDirty() {
        dirty = true;
    }

    public void saveIfDirty() {
        if (dirty) save();
    }

    public void save() {
        dirty = false;
        PhoneData.Root r = new PhoneData.Root();
        r.nextId = nextId;
        r.accounts = new ArrayList<>(byUuid.values());
        r.chats = new ArrayList<>(chats.values());
        r.photos = new ArrayList<>(photos.values());
        r.voices = new ArrayList<>(voices.values());
        try {
            Files.createDirectories(root);
            Path tmp = root.resolve("phone.json.tmp");
            Files.writeString(tmp, GSON.toJson(r), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, root.resolve("phone.json"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                Files.move(tmp, root.resolve("phone.json"), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Impossible d'ecrire phone.json : {}", ex.toString());
            dirty = true;
        }
    }

    /** Efface tout (reset complet du telephone). */
    public static void wipeFiles(Path serverDir) {
        Path dir = rootOf(serverDir);
        if (!Files.isDirectory(dir)) return;
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // on continue
                }
            });
        } catch (IOException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : effacement incomplet : {}", ex.toString());
        }
    }

    // ------------------------------------------------------------------ comptes

    @Nullable
    public Account account(UUID uuid) {
        return byUuid.get(uuid.toString());
    }

    @Nullable
    public Account byNumber(String number) {
        return number == null ? null : byNumber.get(number);
    }

    @Nullable
    public Account byName(String name) {
        for (Account a : byUuid.values()) if (a.name.equalsIgnoreCase(name)) return a;
        return null;
    }

    public List<Account> accounts() {
        return new ArrayList<>(byUuid.values());
    }

    /** Le compte du joueur, cree au besoin avec un numero qui ne changera plus jamais. */
    public Account ensure(UUID uuid, String name) {
        Account a = byUuid.get(uuid.toString());
        if (a == null) {
            a = new Account();
            a.uuid = uuid.toString();
            a.name = name;
            a.number = allocNumber(uuid);
            a.created = System.currentTimeMillis();
            byUuid.put(a.uuid, a);
            byNumber.put(a.number, a);
            dirty = true;
        } else if (!a.name.equals(name)) {
            a.name = name;
            dirty = true;
        }
        return a;
    }

    private String allocNumber(UUID uuid) {
        Random rnd = new Random(uuid.getMostSignificantBits() * 31 + uuid.getLeastSignificantBits());
        for (int i = 0; i < 10_000; i++) {
            String n = Integer.toString(1_000_000 + rnd.nextInt(9_000_000));
            if (!byNumber.containsKey(n)) return n;
        }
        long x = 1_000_000L;
        while (byNumber.containsKey(Long.toString(x))) x++;
        return Long.toString(x);
    }

    /** Ne garde que les chiffres ("555-0123" -> "5550123"). */
    public static String digits(String s) {
        StringBuilder b = new StringBuilder();
        if (s != null) for (int i = 0; i < s.length() && b.length() < 12; i++) if (Character.isDigit(s.charAt(i))) b.append(s.charAt(i));
        return b.toString();
    }

    public void deleteAccount(Account a) {
        byUuid.remove(a.uuid);
        byNumber.remove(a.number);
        for (Chat c : new ArrayList<>(chats.values())) {
            c.members.remove(a.number);
            c.admins.remove(a.number);
            if (c.members.isEmpty() || (!c.group && c.members.size() < 2)) removeChat(c);
        }
        for (Account other : byUuid.values()) other.contacts.removeIf(k -> k.number.equals(a.number));
        for (Photo p : new ArrayList<>(photos.values())) if (p.owner.equals(a.number)) removePhoto(p);
        dirty = true;
    }

    // ------------------------------------------------------------------ conversations

    public long newId() {
        dirty = true;
        return nextId++;
    }

    public static String dmId(String a, String b) {
        return a.compareTo(b) <= 0 ? "dm:" + a + ":" + b : "dm:" + b + ":" + a;
    }

    @Nullable
    public Chat chat(String id) {
        return chats.get(id);
    }

    public Chat dm(String a, String b) {
        String id = dmId(a, b);
        Chat c = chats.get(id);
        if (c == null) {
            c = new Chat();
            c.id = id;
            c.group = false;
            c.created = System.currentTimeMillis();
            c.lastTime = c.created;
            c.members.add(a.compareTo(b) <= 0 ? a : b);
            c.members.add(a.compareTo(b) <= 0 ? b : a);
            chats.put(id, c);
            dirty = true;
        }
        return c;
    }

    public Chat newGroup(String creator, String name, List<String> members) {
        Chat c = new Chat();
        c.id = "g:" + newId();
        c.group = true;
        c.name = name;
        c.creator = creator;
        c.created = System.currentTimeMillis();
        c.lastTime = c.created;
        c.members.addAll(members);
        c.admins.add(creator);
        chats.put(c.id, c);
        dirty = true;
        return c;
    }

    public void removeChat(Chat c) {
        chats.remove(c.id);
        for (Msg m : c.msgs) releaseMedia(m);
        for (Account a : byUuid.values()) a.unread.remove(c.id);
        dirty = true;
    }

    public List<Chat> chatsOf(String number) {
        List<Chat> out = new ArrayList<>();
        for (Chat c : chats.values()) if (c.members.contains(number)) out.add(c);
        out.sort(Comparator.comparingLong((Chat c) -> c.lastTime).reversed());
        return out;
    }

    public List<Chat> allChats() {
        return new ArrayList<>(chats.values());
    }

    public void addMessage(Chat c, Msg m) {
        c.msgs.add(m);
        c.lastTime = m.time;
        while (c.msgs.size() > MAX_MSGS_PER_CHAT) releaseMedia(c.msgs.remove(0));
        dirty = true;
    }

    /** Un message disparait : son media est supprime s'il n'est plus utilise nulle part. */
    private void releaseMedia(Msg m) {
        if (m.kind == PhoneData.KIND_IMAGE) {
            Photo p = photos.get(m.ref);
            if (p != null && !p.gallery && !stillUsed(m.ref, PhoneData.KIND_IMAGE, m)) removePhoto(p);
        } else if (m.kind == PhoneData.KIND_VOICE) {
            Voice v = voices.get(m.ref);
            if (v != null && !stillUsed(m.ref, PhoneData.KIND_VOICE, m)) removeVoice(v);
        }
    }

    private boolean stillUsed(long ref, int kind, Msg except) {
        for (Chat c : chats.values()) {
            for (Msg m : c.msgs) {
                if (m != except && m.kind == kind && m.ref == ref) return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ medias

    @Nullable
    public Photo photo(long id) {
        return photos.get(id);
    }

    @Nullable
    public Voice voice(long id) {
        return voices.get(id);
    }

    public List<Photo> galleryOf(String number) {
        List<Photo> out = new ArrayList<>();
        for (Photo p : photos.values()) if (p.gallery && p.owner.equals(number)) out.add(p);
        out.sort(Comparator.comparingLong((Photo p) -> p.time).reversed());
        return out;
    }

    public Photo addPhoto(String owner, byte[] png, int w, int h) throws IOException {
        Photo p = new Photo();
        p.id = newId();
        p.owner = owner;
        p.time = System.currentTimeMillis();
        p.w = w;
        p.h = h;
        p.bytes = png.length;
        Path dir = root.resolve("photos");
        Files.createDirectories(dir);
        Files.write(dir.resolve(p.id + ".png"), png);
        photos.put(p.id, p);
        dirty = true;
        return p;
    }

    @Nullable
    public byte[] readPhoto(long id) {
        try {
            Path f = root.resolve("photos").resolve(id + ".png");
            return Files.isRegularFile(f) ? Files.readAllBytes(f) : null;
        } catch (IOException ex) {
            return null;
        }
    }

    /** Retire la photo de la galerie ; le fichier part avec, sauf si une conversation l'affiche encore. */
    public void deleteFromGallery(Photo p) {
        p.gallery = false;
        p.fav = false;
        if (!isSent(p.id)) removePhoto(p);
        dirty = true;
    }

    public boolean isSent(long photoId) {
        for (Chat c : chats.values()) for (Msg m : c.msgs) if (m.kind == PhoneData.KIND_IMAGE && m.ref == photoId) return true;
        return false;
    }

    private void removePhoto(Photo p) {
        photos.remove(p.id);
        try {
            Files.deleteIfExists(root.resolve("photos").resolve(p.id + ".png"));
        } catch (IOException ignored) {
            // rien de plus a faire
        }
        dirty = true;
    }

    public Voice addVoice(String owner, byte[] pcm) throws IOException {
        Voice v = new Voice();
        v.id = newId();
        v.owner = owner;
        v.time = System.currentTimeMillis();
        v.bytes = pcm.length;
        Path dir = root.resolve("voices");
        Files.createDirectories(dir);
        Files.write(dir.resolve(v.id + ".pcm"), pcm);
        voices.put(v.id, v);
        dirty = true;
        return v;
    }

    @Nullable
    public byte[] readVoice(long id) {
        try {
            Path f = root.resolve("voices").resolve(id + ".pcm");
            return Files.isRegularFile(f) ? Files.readAllBytes(f) : null;
        } catch (IOException ex) {
            return null;
        }
    }

    private void removeVoice(Voice v) {
        voices.remove(v.id);
        try {
            Files.deleteIfExists(root.resolve("voices").resolve(v.id + ".pcm"));
        } catch (IOException ignored) {
            // rien de plus a faire
        }
        dirty = true;
    }

    /** Photo ou vocal visible par ce compte : le sien, ou envoye dans une de ses conversations. */
    public boolean canSee(Account a, int kind, long ref) {
        if (kind == PhoneData.KIND_IMAGE) {
            Photo p = photos.get(ref);
            if (p != null && p.owner.equals(a.number)) return true;
        } else {
            Voice v = voices.get(ref);
            if (v != null && v.owner.equals(a.number)) return true;
        }
        for (Chat c : chats.values()) {
            if (!c.members.contains(a.number)) continue;
            for (Msg m : c.msgs) if (m.kind == kind && m.ref == ref) return true;
        }
        return false;
    }

    /** Les numeros cites par les conversations et contacts d'un compte (pour afficher leur nom). */
    public Set<String> referenced(Account a) {
        Set<String> out = new HashSet<>();
        for (PhoneData.Contact k : a.contacts) out.add(k.number);
        for (Chat c : chatsOf(a.number)) {
            out.addAll(c.members);
            if (!c.msgs.isEmpty()) out.add(c.msgs.get(c.msgs.size() - 1).from);
        }
        out.add(a.number);
        return out;
    }
}
